package com.kigtts.next.overlay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

/** Listing only reads labels. Icons are loaded lazily for visible rows, off the UI thread. */
internal object OverlayAppCatalog {
    private val lock = Mutex()
    private var cached: List<OverlayShortcut> = emptyList()
    private var packageStamp: List<Pair<String, Long>> = emptyList()
    private data class CachedIcon(val updateTime: Long, val bitmap: Bitmap)
    private val images = LruCache<ComponentName, CachedIcon>(96)
    fun cachedIcon(entry: OverlayShortcut): Bitmap? = entry.component?.let(ComponentName::unflattenFromString)
        ?.let { images.get(it)?.bitmap }

    suspend fun list(context: Context): List<OverlayShortcut> = withContext(Dispatchers.IO) { lock.withLock {
        val pm = context.packageManager
        val results = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.exported && it.activityInfo.enabled && it.activityInfo.applicationInfo.enabled && it.activityInfo.packageName != context.packageName }
        val versions = results.map { it.activityInfo.packageName }.distinct().associateWith { name ->
            runCatching { pm.getPackageInfo(name, 0).lastUpdateTime }.getOrDefault(0L)
        }
        val stamp = results.map { result -> ComponentName(result.activityInfo.packageName, result.activityInfo.name).flattenToString() to versions.getValue(result.activityInfo.packageName) }.sortedBy { it.first }
        if (stamp != packageStamp || cached.isEmpty()) {
            cached = results.map { result ->
                val component = ComponentName(result.activityInfo.packageName, result.activityInfo.name).flattenToString()
                OverlayShortcut("app:$component", result.loadLabel(pm).toString(), "apps", component = component, category = "应用")
            }.distinctBy { it.id }.sortedBy { it.title.lowercase() }
            packageStamp = stamp
        }
        cached
    } }

    suspend fun icon(context: Context, entry: OverlayShortcut): Bitmap? = withContext(Dispatchers.IO) {
        val component = entry.component?.let(ComponentName::unflattenFromString) ?: return@withContext null
        val pm = context.packageManager
        val updateTime = runCatching { pm.getPackageInfo(component.packageName, 0).lastUpdateTime }.getOrNull()
            ?: return@withContext null
        images.get(component)?.takeIf { it.updateTime == updateTime }?.let { return@withContext it.bitmap }
        val identity = "${component.flattenToString()}:$updateTime"
        val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val target = File(context.filesDir, "overlay-icon-cache/$digest.png")
        val bitmap = BitmapFactory.decodeFile(target.path) ?: runCatching {
            val drawable = pm.getActivityIcon(component)
            Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { rendered ->
                drawable.setBounds(0, 0, 96, 96)
                drawable.draw(Canvas(rendered))
                runCatching { saveIcon(target, rendered) }
            }
        }.getOrNull() ?: return@withContext null
        images.put(component, CachedIcon(updateTime, bitmap))
        bitmap
    }

    private fun saveIcon(target: File, bitmap: Bitmap) {
        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "${target.name}.part-${Thread.currentThread().id}")
        try {
            if (temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }) {
                temporary.renameTo(target)
            }
        } finally {
            temporary.delete()
        }
    }
}
