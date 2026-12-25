package com.abuhaiba.player.iptv

import com.abuhaiba.player.data.IptvChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object XtreamClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLiveAndVod(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String
    ): Result<List<IptvChannel>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = serverUrl.trim().trimEnd('/')
            val u = URLEncoder.encode(username.trim(), "UTF-8")
            val p = URLEncoder.encode(password.trim(), "UTF-8")

            val liveCats = fetchCategories("$base/player_api.php?username=$u&password=$p&action=get_live_categories")
            val vodCats = fetchCategories("$base/player_api.php?username=$u&password=$p&action=get_vod_categories")

            val channels = mutableListOf<IptvChannel>()

            // Live Streams
            val liveRaw = getText("$base/player_api.php?username=$u&password=$p&action=get_live_streams")
            if (liveRaw.trim().startsWith("[")) {
                val arr = JSONArray(liveRaw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val streamId = obj.optString("stream_id")
                    if (streamId.isBlank()) continue
                    val catId = obj.optString("category_id")
                    val groupName = liveCats[catId] ?: "بث مباشر"
                    channels.add(
                        IptvChannel(
                            id = "${playlistId}_live_$streamId",
                            playlistId = playlistId,
                            name = obj.optString("name", "قناة $streamId"),
                            streamUrl = "$base/live/$u/$p/$streamId.m3u8",
                            logoUrl = obj.optString("stream_icon").takeIf { it.startsWith("http") },
                            group = groupName,
                            tvgId = obj.optString("epg_channel_id").takeIf { it.isNotBlank() },
                            isVod = false
                        )
                    )
                }
            }

            // VOD Movies (up to 400 recent entries to stay snappy)
            val vodRaw = runCatching {
                getText("$base/player_api.php?username=$u&password=$p&action=get_vod_streams")
            }.getOrDefault("")
            if (vodRaw.trim().startsWith("[")) {
                val arr = JSONArray(vodRaw)
                val limit = minOf(arr.length(), 400)
                for (i in 0 until limit) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val streamId = obj.optString("stream_id")
                    if (streamId.isBlank()) continue
                    val ext = obj.optString("container_extension", "mp4").ifBlank { "mp4" }
                    val catId = obj.optString("category_id")
                    val groupName = "أفلام: ${vodCats[catId] ?: "عام"}"
                    channels.add(
                        IptvChannel(
                            id = "${playlistId}_vod_$streamId",
                            playlistId = playlistId,
                            name = obj.optString("name", "فيلم $streamId"),
                            streamUrl = "$base/movie/$u/$p/$streamId.$ext",
                            logoUrl = obj.optString("stream_icon").takeIf { it.startsWith("http") },
                            group = groupName,
                            isVod = true
                        )
                    )
                }
            }

            if (channels.isEmpty()) {
                throw IllegalStateException("لم يتم العثور على قنوات — تحقق من بيانات الخادم والحساب")
            }
            channels
        }
    }

    private fun fetchCategories(url: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val raw = runCatching { getText(url) }.getOrDefault("")
        if (!raw.trim().startsWith("[")) return map
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                map[obj.optString("category_id")] = obj.optString("category_name")
            }
        }
        return map
    }

    private fun getText(url: String): String {
        val req = Request.Builder().url(url).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }
}
