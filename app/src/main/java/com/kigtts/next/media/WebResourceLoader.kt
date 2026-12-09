package com.kigtts.next.media

import android.webkit.WebResourceResponse
import android.webkit.MimeTypeMap
import java.io.*
import java.net.HttpURLConnection
import java.net.URL
import java.net.URI
import java.security.MessageDigest
import androidx.core.net.toUri

/** WebView never fetches resources outside this loader. Network copies belong to the content owner. */
class WebResourceLoader(private val directory: File, private val local: File?, private val network: Boolean,
    private val cookies: WebCookieJar = WebCookies,
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    pageOrigin: String? = null, private val bundledResource: (String) -> WebResourceResponse? = { null },
    private val authorizeNetwork: (String) -> Boolean = { true }, private val networkGranted: () -> Boolean = { network },
    private val localOrigin: String = WebContentPolicy.ORIGIN, private val workers: Boolean = false) {
    @Volatile private var siteHost: String? = pageOrigin?.let { URI(it).host }
    fun load(url: String, method: String, mainFrame: Boolean = false): WebResourceResponse = load(url, method, mainFrame, false)

    internal fun loadWorker(url: String, method: String): WebResourceResponse = load(url, method, false, true)

    private fun load(url: String, method: String, mainFrame: Boolean, worker: Boolean): WebResourceResponse {
        if (WebBrowsingData.clearing) return unavailableWebResource()
        val cacheRevision = WebBrowsingData.cacheRevision
        val origin = WebContentPolicy.origin(url)
        if (origin == localOrigin || !worker && origin == WebContentPolicy.ORIGIN)
            bundledResource(url)?.let { return it }
        if (mainFrame) siteHost = runCatching { URI(url).host }.getOrNull()
        val path = url.toUri().path.orEmpty()
        if (origin == localOrigin && path.startsWith("/content/")) {
            if (method != "GET") return unavailableWebResource()
            val file = local?.let { WebContentPolicy.file(it, path.removePrefix("/content/")) } ?: return unavailableWebResource()
            val extension = file.extension.lowercase()
            val mime = if (extension in setOf("js", "mjs")) "application/javascript" else
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
            return WebResourceResponse(mime, if (mime.startsWith("text/")) "UTF-8" else null, 200, "OK",
                responsePolicy(network && networkGranted(), workers, worker || !mainFrame && extension in setOf("js", "mjs")), file.inputStream())
        }
        // Favicon probes and unknown bundled paths are local misses, never external network requests.
        if (WebContentPolicy.internal(url)) return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(byteArrayOf()))
        if (!network || method != "GET" || !WebContentPolicy.https(url)) return unavailableWebResource()
        if (worker && !networkGranted() || !worker && !authorizeNetwork(url)) return unavailableWebResource()
        return runCatching {
            var address = url; var connection: HttpURLConnection? = null
            for (attempt in 0..5) {
                val response = connectionFactory(URL(address)); connection = response
                response.apply { instanceFollowRedirects = false; connectTimeout = 15_000; readTimeout = 20_000; useCaches = false }
                val acceptsCookies = mainFrame || siteHost == null || URI(address).host == siteHost
                if (acceptsCookies) cookies.header(address)?.takeIf(String::isNotBlank)?.let { response.setRequestProperty("Cookie", it) }
                val status = response.responseCode
                if (mainFrame) siteHost = URI(address).host
                if (acceptsCookies) cookies.receive(address, response.headerFields.entries.filter { it.key?.equals("Set-Cookie", true) == true }.flatMap { it.value.orEmpty() })
                if (status !in setOf(301, 302, 303, 307, 308)) break
                val redirected = URL(URL(address), connection.getHeaderField("Location")).toString(); connection.disconnect()
                require(WebContentPolicy.https(redirected) && !WebContentPolicy.internal(redirected))
                require(attempt < 5); if (worker) require(networkGranted())
                address = redirected
            }
            val request = requireNotNull(connection)
            try {
                val type = request.contentType.orEmpty(); val mime = type.substringBefore(';').ifBlank { "application/octet-stream" }
                val encoding = type.substringAfter("charset=", "UTF-8").substringBefore(';').trim()
                if (request.responseCode !in 200..299) return@runCatching unavailableWebResource()
                directory.mkdirs()
                val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
                val temporary = File.createTempFile("resource-", ".tmp", directory)
                try {
                    request.inputStream.use { input -> temporary.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024); var total = 0L
                        while (true) { val count = input.read(buffer); if (count < 0) break; total += count; require(total <= 32L * 1024 * 1024); output.write(buffer, 0, count) }
                    } }
                    check(!WebBrowsingData.clearing && WebBrowsingData.cacheRevision == cacheRevision)
                    val destination = File(directory, digest)
                    java.nio.file.Files.move(temporary.toPath(), destination.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    // Bound persistent cache; actual requests are freshly fetched, so stale resources cannot cross sessions.
                    var bytes = directory.listFiles().orEmpty().sumOf { it.length() }
                    directory.listFiles().orEmpty().sortedBy { it.lastModified() }.forEach { if (bytes > 128L * 1024 * 1024 && it != destination) { bytes -= it.length(); it.delete() } }
                    val headers = request.headerFields.entries.filter { it.key != null && it.key.lowercase() in setOf("access-control-allow-origin", "access-control-allow-credentials", "access-control-expose-headers", "content-language") }
                        .associate { it.key!! to it.value.joinToString(", ") } + responsePolicy(network && networkGranted(), workers,
                            worker || !mainFrame && (mime.contains("javascript") || mime.contains("ecmascript")))
                    WebResourceResponse(mime, encoding, 200, "OK", headers, destination.inputStream())
                } finally { temporary.delete() }
            } finally { request.disconnect() }
        }.getOrElse { unavailableWebResource() }
    }
    /** WebView owns non-GET request bodies; permission is checked before allowing its native transport. */
    fun intercept(url: String, method: String, mainFrame: Boolean = false): WebResourceResponse? =
        if (!WebBrowsingData.clearing && method != "GET" && !WebContentPolicy.internal(url) && network && WebContentPolicy.https(url) && authorizeNetwork(url)) null else load(url, method, mainFrame)
}

internal fun unavailableWebResource() = WebResourceResponse("text/plain", "UTF-8", 403, "Unavailable", emptyMap(), ByteArrayInputStream(byteArrayOf()))

private fun responsePolicy(network: Boolean, workers: Boolean, workerScript: Boolean) = mapOf(
    "Content-Security-Policy" to webNetworkCsp(network, workers, workerScript),
    "Permissions-Policy" to "accelerometer=(), gyroscope=(), magnetometer=()")

internal fun webNetworkCsp(allowed: Boolean, workers: Boolean = false, workerScript: Boolean = false): String {
    val connections = if (!allowed) "'self'" else if (workerScript) "https:" else "'self' https: wss:"
    val workerSources = if (workers) "'self' blob:" else "'none'"
    val forms = if (allowed) "'self' https:" else "'self'"
    val scripts = if (workerScript && !allowed) "; script-src 'self'" else ""
    return "connect-src $connections; worker-src $workerSources; object-src 'none'; base-uri 'self'; form-action $forms$scripts"
}
