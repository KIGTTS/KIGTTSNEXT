package com.kigtts.next.media

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.webkit.ProfileStore
import androidx.webkit.WebStorageCompat
import androidx.webkit.WebViewFeature
import com.kigtts.plugin.runtime.PluginPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.WeakHashMap
import kotlin.coroutines.resume

@SuppressLint("RequiresFeature")
internal object WebBrowsingData {
    private const val PROFILE_PREFIX = "kigtts-web-"
    private const val PROFILE_GENERATION = "profile-generation"
    private const val LEGACY_ORIGINS = "legacy-origins"
    private val mutex = Mutex()
    private val views = Collections.newSetFromMap(WeakHashMap<StorageWebView, Boolean>())
    private val version = MutableStateFlow(0)
    val revision = version.asStateFlow()
    @Volatile var clearing = false; private set
    @Volatile var cacheRevision = 0; private set
    private var prunedOldProfiles = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("web-browsing-data", Context.MODE_PRIVATE)

    fun profileName(context: Context, key: String): String {
        val prefix = "$PROFILE_PREFIX${prefs(context).getInt(PROFILE_GENERATION, 0)}-"
        if (!prunedOldProfiles) {
            val store = ProfileStore.getInstance()
            store.allProfileNames.filter { it.startsWith(PROFILE_PREFIX) && !it.startsWith(prefix) }
                .forEach { runCatching { store.deleteProfile(it) } }
            prunedOldProfiles = true
        }
        return prefix + webStorageId(key)
    }

    fun track(view: StorageWebView) { views += view }
    fun untrack(view: StorageWebView) { views -= view }

    fun rememberLegacyOrigin(context: Context, url: String) {
        val origin = WebContentPolicy.origin(url) ?: return
        val store = prefs(context)
        val origins = store.getStringSet(LEGACY_ORIGINS, emptySet()).orEmpty()
        if (origin !in origins) store.edit().putStringSet(LEGACY_ORIGINS, origins + origin).apply()
    }

    suspend fun clear(context: Context) = withContext(NonCancellable + Dispatchers.Main.immediate) {
        mutex.withLock {
            clearing = true
            cacheRevision++
            try {
                BrowserSessions.closeAll()
                // Remove page scripts before clearing storage. Mounted Compose pages reopen with a fresh WebView.
                views.toList().forEach { view -> view.stopLoading(); view.loadUrl("about:blank") }
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) clearNative()
                else clearLegacy(context.applicationContext)
                withContext(Dispatchers.IO) { removeWebCaches(context.applicationContext) }
                prefs(context).edit().remove(LEGACY_ORIGINS).apply()
            } finally {
                clearing = false
                version.value++
            }
        }
    }

    private suspend fun clearNative() {
        val stores = listOf(WebStorage.getInstance()) + if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val profiles = ProfileStore.getInstance()
            profiles.allProfileNames.filter { it.startsWith(PROFILE_PREFIX) }.mapNotNull { profiles.getProfile(it)?.webStorage }
        } else emptyList()
        for (storage in stores) withTimeout(15_000) {
            suspendCancellableCoroutine { continuation ->
                WebStorageCompat.deleteBrowsingData(storage) { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
    }

    private suspend fun clearLegacy(context: Context) {
        val settings = prefs(context)
        val cookieStore = CookieManager.getInstance()
        withTimeout(10_000) {
            suspendCancellableCoroutine { continuation ->
                cookieStore.removeAllCookies { if (continuation.isActive) continuation.resume(Unit) }
            }
        }
        // Old WebView clears DOM/IndexedDB here, while Cache Storage has a separate store.
        WebStorage.getInstance().deleteAllData()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val next = settings.getInt(PROFILE_GENERATION, 0) + 1
            check(settings.edit().putInt(PROFILE_GENERATION, next).commit())
        }
        clearLegacyWebCaches(context, settings.getStringSet(LEGACY_ORIGINS, emptySet()).orEmpty())
        withContext(Dispatchers.IO) { cookieStore.flush() }
    }
}

internal fun removeWebCaches(context: Context) {
    val external = (context.getExternalFilesDir(null) ?: context.filesDir).canonicalFile
    val pluginData = PluginPaths(context).data.canonicalFile
    val roots = listOf(File(external, "appdata/Kigtts/media/web-cache")) +
        pluginData.listFiles().orEmpty().filter { it.isDirectory && it.canonicalFile.parentFile == pluginData.canonicalFile }
            .flatMap { plugin -> listOf("web", "browser", "inspection").map { File(plugin, "cache/$it") } }
    for (root in roots) {
        if (!root.exists() || root.canonicalFile != root) continue
        Files.walk(root.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
    }
}
