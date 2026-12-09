package com.kigtts.next.media

import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

object WebContentPolicy {
    const val ORIGIN = "https://appassets.androidplatform.net"
    private val localHost = Regex("(?:p-[a-f0-9]{32}\\.)?appassets\\.androidplatform\\.net")
    fun projectOrigin(key: String) = "https://p-${webStorageId(key)}.appassets.androidplatform.net"
    fun origin(url: String): String? = runCatching { URI(url).let {
        require(it.scheme == "https" && it.host != null && it.userInfo == null)
        "https://${it.host.lowercase(Locale.ROOT)}" + if (it.port in setOf(-1, 443)) "" else ":${it.port}"
    } }.getOrNull()
    fun internal(url: String) = runCatching { URI(url).let {
        it.scheme == "https" && it.host?.lowercase(Locale.ROOT)?.matches(localHost) == true && it.port in setOf(-1, 443) && it.userInfo == null
    } }.getOrDefault(false)
    fun canNavigate(url: String, localOrigin: String?, network: Boolean): Boolean =
        if (internal(url)) localOrigin != null && origin(url) == localOrigin && URI(url).path.orEmpty().startsWith("/content/")
        else network && https(url)
    fun https(url: String) = runCatching { URI(url).let { it.scheme == "https" && it.host != null && it.userInfo == null } }.getOrDefault(false)
    fun file(root: File, path: String): File? = runCatching {
        require(path.isNotEmpty() && !path.contains('\\') && !path.contains(':') && !path.startsWith('/'))
        require(path.split('/').none { it == ".." || it == "." })
        File(root, path).canonicalFile.takeIf { it.toPath().startsWith(root.canonicalFile.toPath()) && it.isFile }
    }.getOrNull()
    fun action(entry: MediaEntry, data: String, origin: String, mainFrame: Boolean, expectedOrigin: String = ORIGIN): Pair<String, Map<String, String>>? = runCatching {
        require(mainFrame && origin == expectedOrigin && internal(origin) && entry.kind == MediaKind.HTML && entry.pluginId != null && data.length <= 64 * 1024)
        val json = JSONObject(data); val action = json.getString("action"); require(action in entry.actions)
        val input = json.optJSONObject("inputs") ?: JSONObject(); require(input.length() <= 32)
        action to input.keys().asSequence().associateWith { key -> require(key.length <= 128); input.get(key).also { require(it is String && it.length <= 4096) }.toString() }
    }.getOrNull()
}

internal fun webStorageId(key: String): String = MessageDigest.getInstance("SHA-256")
    .digest(key.toByteArray(Charsets.UTF_8)).take(16).joinToString("") { "%02x".format(it) }
