package com.kigtts.next.media

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.ServiceWorkerClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.Profile
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.concurrent.ConcurrentHashMap

/** Genuine browser storage is scoped to the page owner, including its worker fetches. */
@SuppressLint("RequiresFeature")
internal class StorageWebView(context: Context, key: String) : WebView(context) {
    private val profile: Profile? = if (managedWorkerProfiles()) {
        val name = WebBrowsingData.profileName(context, key)
        WebViewCompat.setProfile(this, name)
        WebViewCompat.getProfile(this)
    } else null
    val workers: Boolean get() = profile != null
    private val cookies = profile?.cookieManager ?: CookieManager.getInstance()
    val cookieJar: WebCookieJar = ProfileWebCookies(cookies)
    private var detachWorker: (() -> Unit)? = null

    init {
        denyUnownedWorkerNetwork()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(this, false)
        settings.domStorageEnabled = true
        WebBrowsingData.track(this)
    }

    fun bindWorker(loader: WebResourceLoader) {
        val owner = profile ?: return
        val route = WorkerRoutes.attach(owner, loader)
        detachWorker = route
    }

    fun trackOrigin(url: String) {
        if (profile == null) WebBrowsingData.rememberLegacyOrigin(context, url)
    }

    fun flushCookies() = cookies.flush()

    override fun destroy() {
        detachWorker?.invoke()
        detachWorker = null
        WebBrowsingData.untrack(this)
        super.destroy()
    }
}

internal fun managedWorkerProfiles() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) &&
    workerInterceptionSupported()

private fun workerInterceptionSupported() = WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE) &&
    WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)

private var defaultWorkerGuardInstalled = false

@SuppressLint("RequiresFeature")
private fun denyUnownedWorkerNetwork() {
    if (defaultWorkerGuardInstalled || !workerInterceptionSupported()) return
    ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(object : ServiceWorkerClientCompat() {
        override fun shouldInterceptRequest(request: WebResourceRequest) = unavailableWebResource()
    })
    defaultWorkerGuardInstalled = true
}

@SuppressLint("RequiresFeature")
private object WorkerRoutes {
    private val routes = ConcurrentHashMap<String, List<WebResourceLoader>>()

    fun attach(profile: Profile, loader: WebResourceLoader): () -> Unit {
        val name = profile.name
        val alreadyBound = routes.containsKey(name)
        routes.compute(name) { _, previous -> previous.orEmpty() + loader }
        if (!alreadyBound) profile.serviceWorkerController.setServiceWorkerClient(object : ServiceWorkerClient() {
            override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse =
                routes[name]?.lastOrNull()?.loadWorker(request.url.toString(), request.method) ?: unavailableWebResource()
        })
        return { routes.computeIfPresent(name) { _, current -> (current - loader).takeIf { it.isNotEmpty() } } }
    }
}
