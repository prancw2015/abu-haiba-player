package com.abuhaiba.player.iptv

import com.abuhaiba.player.data.IptvChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

object M3uParser {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val attrRegex = Regex("""([a-zA-Z0-9\-]+)="([^"]*)"""")

    suspend fun fetchAndParseUrl(
        playlistId: String,
        url: String,
        userAgent: String? = null
    ): Result<List<IptvChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .apply { if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent) }
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("خطأ HTTP ${resp.code}")
                val body = resp.body?.string() ?: throw IllegalStateException("الملف فارغ")
                parseContent(playlistId, body)
            }
        }
    }

    fun parseContent(playlistId: String, content: String): List<IptvChannel> {
        val channels = mutableListOf<IptvChannel>()
        val lines = content.lineSequence()

        var pendingName = ""
        var pendingLogo: String? = null
        var pendingGroup = "عام"
        var pendingTvgId: String? = null
        var pendingUserAgent: String? = null
        var pendingReferer: String? = null
        var hasExtInf = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#EXTM3U")) continue

            when {
                line.startsWith("#EXTINF:") -> {
                    hasExtInf = true
                    val commaIdx = line.lastIndexOf(',')
                    val metaPart = if (commaIdx >= 0) line.substring(0, commaIdx) else line
                    pendingName = if (commaIdx >= 0) line.substring(commaIdx + 1).trim() else ""
                    pendingLogo = null
                    pendingGroup = "عام"
                    pendingTvgId = null

                    attrRegex.findAll(metaPart).forEach { match ->
                        val key = match.groupValues[1].lowercase()
                        val value = match.groupValues[2].trim()
                        when (key) {
                            "tvg-logo" -> if (value.startsWith("http")) pendingLogo = value
                            "group-title" -> if (value.isNotEmpty()) pendingGroup = value
                            "tvg-id" -> if (value.isNotEmpty()) pendingTvgId = value
                            "tvg-name" -> if (pendingName.isBlank() && value.isNotEmpty()) pendingName = value
                        }
                    }
                }
                line.startsWith("#EXTVLCOPT:http-user-agent=") -> {
                    pendingUserAgent = line.substringAfter("http-user-agent=").trim()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=") -> {
                    pendingReferer = line.substringAfter("http-referrer=").trim()
                }
                line.startsWith("#") -> Unit
                line.startsWith("http://", true) || line.startsWith("https://", true) ||
                    line.startsWith("rtsp://", true) || line.startsWith("rtmp://", true) -> {
                    val lower = line.lowercase()
                    val isVod = lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".avi")
                    val finalName = pendingName.ifBlank {
                        line.substringAfterLast('/').substringBefore('?').ifBlank { "قناة ${channels.size + 1}" }
                    }
                    channels.add(
                        IptvChannel(
                            id = "${playlistId}_${UUID.randomUUID().toString().take(8)}",
                            playlistId = playlistId,
                            name = finalName,
                            streamUrl = line,
                            logoUrl = pendingLogo,
                            group = pendingGroup,
                            tvgId = pendingTvgId,
                            userAgent = pendingUserAgent,
                            referer = pendingReferer,
                            isVod = isVod
                        )
                    )
                    hasExtInf = false
                    pendingName = ""
                    pendingLogo = null
                    pendingGroup = "عام"
                    pendingTvgId = null
                    pendingUserAgent = null
                    pendingReferer = null
                }
                hasExtInf -> Unit
            }
        }
        return channels
    }
}
