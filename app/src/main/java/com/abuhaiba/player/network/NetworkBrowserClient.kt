package com.abuhaiba.player.network

import com.abuhaiba.player.data.NetworkFileEntry
import com.abuhaiba.player.data.NetworkProtocol
import com.abuhaiba.player.data.NetworkServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

object NetworkBrowserClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val mediaExts = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "m3u8", "m3u", "ts",
        "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac"
    )

    suspend fun browse(server: NetworkServer, folderUrl: String = server.url): Result<List<NetworkFileEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (server.protocol) {
                    NetworkProtocol.WEBDAV -> browseWebDav(server, folderUrl)
                    NetworkProtocol.HTTP -> browseHttpIndex(server, folderUrl)
                    NetworkProtocol.SMB, NetworkProtocol.FTP -> {
                        throw IllegalStateException("يدعم التصفح المباشر WebDAV وHTTP Index حالياً. لملفات SMB/FTP يمكنك استخدام رابط HTTP مشارك أو بوابة WebDAV.")
                    }
                }
            }
        }

    private fun browseWebDav(server: NetworkServer, folderUrl: String): List<NetworkFileEntry> {
        val body = """
            <?xml version="1.0" encoding="utf-8" ?>
            <d:propfind xmlns:d="DAV:">
              <d:prop><d:getcontentlength/><d:resourcetype/></d:prop>
            </d:propfind>
        """.trimIndent()
        val reqBuilder = Request.Builder()
            .url(folderUrl)
            .header("Depth", "1")
            .method("PROPFIND", body.toRequestBody("application/xml".toMediaType()))
        if (server.username.isNotBlank()) {
            reqBuilder.header("Authorization", Credentials.basic(server.username, server.password))
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 207) {
                throw IllegalStateException("تعذر الاتصال بـ WebDAV (HTTP ${resp.code})")
            }
            val xml = resp.body?.string().orEmpty()
            val blocks = Regex("<[a-zA-Z0-9]*:?response[^>]*>(.*?)</[a-zA-Z0-9]*:?response>", RegexOption.DOT_MATCHES_ALL)
                .findAll(xml)
            val entries = mutableListOf<NetworkFileEntry>()
            val baseNorm = folderUrl.trimEnd('/')
            for (b in blocks) {
                val content = b.groupValues[1]
                val href = Regex("<[a-zA-Z0-9]*:?href[^>]*>(.*?)</[a-zA-Z0-9]*:?href>").find(content)?.groupValues?.get(1)?.trim() ?: continue
                val fullUrl = URL(URL(folderUrl), href).toString()
                if (fullUrl.trimEnd('/') == baseNorm) continue
                val isDir = content.contains("collection", ignoreCase = true)
                val size = Regex("<[a-zA-Z0-9]*:?getcontentlength[^>]*>(\\d+)</").find(content)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val rawName = fullUrl.trimEnd('/').substringAfterLast('/')
                val decoded = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
                if (isDir || decoded.substringAfterLast('.', "").lowercase() in mediaExts) {
                    entries.add(NetworkFileEntry(decoded, fullUrl, isDir, size))
                }
            }
            return entries.sortedWith(compareByDescending<NetworkFileEntry> { it.isDirectory }.thenBy { it.name })
        }
    }

    private fun browseHttpIndex(server: NetworkServer, folderUrl: String): List<NetworkFileEntry> {
        val reqBuilder = Request.Builder().url(folderUrl)
        if (server.username.isNotBlank()) {
            reqBuilder.header("Authorization", Credentials.basic(server.username, server.password))
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("خطأ HTTP ${resp.code}")
            val html = resp.body?.string().orEmpty()
            val links = Regex("""href="([^"]+)"""").findAll(html)
            val entries = mutableListOf<NetworkFileEntry>()
            for (m in links) {
                val href = m.groupValues[1]
                if (href.startsWith("?") || href.startsWith("#") || href == "../" || href == "/") continue
                val fullUrl = runCatching { URL(URL(folderUrl), href).toString() }.getOrNull() ?: continue
                val isDir = href.endsWith("/")
                val rawName = fullUrl.trimEnd('/').substringAfterLast('/')
                val decoded = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
                if (isDir || decoded.substringAfterLast('.', "").lowercase() in mediaExts) {
                    entries.add(NetworkFileEntry(decoded, fullUrl, isDir))
                }
            }
            return entries.distinctBy { it.url }
                .sortedWith(compareByDescending<NetworkFileEntry> { it.isDirectory }.thenBy { it.name })
        }
    }
}
