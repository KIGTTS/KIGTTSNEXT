package com.kigtts.next.media

import android.content.Context
import android.webkit.WebView
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

/** On older WebViews the legacy storage API omits Cache Storage and worker registrations. */
internal suspend fun clearLegacyWebCaches(context: Context, origins: Set<String>) {
    val web = WebView(context)
    try {
        web.clearCache(true)
        web.settings.javaScriptEnabled = true
        web.settings.blockNetworkLoads = true
        web.settings.allowFileAccess = false
        web.settings.allowContentAccess = false
        for ((index, origin) in origins.withIndex()) {
            if (WebContentPolicy.origin(origin) != origin) continue
            web.loadDataWithBaseURL(origin, """<!doctype html><script>
                (async function () {
                    try {
                        if (window.caches) {
                            const names = await caches.keys();
                            await Promise.all(names.map(function (name) { return caches.delete(name); }));
                        }
                        if (navigator.serviceWorker) {
                            const registrations = await navigator.serviceWorker.getRegistrations();
                            await Promise.all(registrations.map(function (entry) { return entry.unregister(); }));
                        }
                        window.kigttsClearResult = $index;
                    } catch (_) {
                        window.kigttsClearResult = -1;
                    }
                })();
                </script>""".trimIndent(), "text/html", "UTF-8", null)
            withTimeout(10_000) {
                while (true) {
                    val status = suspendCancellableCoroutine { continuation ->
                        web.evaluateJavascript("window.kigttsClearResult") { if (continuation.isActive) continuation.resume(it) }
                    }
                    if (status == index.toString()) break
                    check(status != "-1") { "Could not clear legacy origin storage" }
                    delay(25)
                }
            }
        }
    } finally { web.destroy() }
}
