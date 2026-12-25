package com.abuhaiba.player.iptv

import android.util.Xml
import com.abuhaiba.player.data.EpgProgramme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

object EpgParser {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun fetchAndParse(epgUrl: String): Result<List<EpgProgramme>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(epgUrl.trim()).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("خطأ تحميل EPG: HTTP ${resp.code}")
                    val stream = resp.body?.byteStream()
                        ?: throw IllegalStateException("ملف EPG فارغ")
                    parseXmlTv(stream)
                }
            }
        }

    fun parseXmlTv(input: InputStream): List<EpgProgramme> {
        val now = System.currentTimeMillis()
        val windowEnd = now + 24L * 60L * 60L * 1000L // Keep next 24h programmes
        val results = mutableListOf<EpgProgramme>()

        val parser = Xml.newPullParser()
        parser.setInput(input, "UTF-8")

        var event = parser.eventType
        var channelId = ""
        var startMs = 0L
        var endMs = 0L
        var title = ""
        var desc = ""
        var inProgramme = false
        var currentTag = ""

        while (event != XmlPullParser.END_DOCUMENT && results.size < 4000) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "programme") {
                        inProgramme = true
                        channelId = parser.getAttributeValue(null, "channel").orEmpty()
                        startMs = parseXmlTvDate(parser.getAttributeValue(null, "start"))
                        endMs = parseXmlTvDate(parser.getAttributeValue(null, "stop"))
                        title = ""
                        desc = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inProgramme) {
                        when (currentTag) {
                            "title" -> if (title.isEmpty()) title = parser.text.orEmpty().trim()
                            "desc" -> if (desc.isEmpty()) desc = parser.text.orEmpty().trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "programme" && inProgramme) {
                        if (channelId.isNotBlank() && title.isNotBlank() && endMs >= now && startMs <= windowEnd) {
                            results.add(
                                EpgProgramme(
                                    channelId = channelId,
                                    title = title,
                                    description = desc,
                                    startMs = startMs,
                                    endMs = endMs
                                )
                            )
                        }
                        inProgramme = false
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return results
    }

    private fun parseXmlTvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val clean = raw.trim().take(14)
        return runCatching {
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).parse(clean)?.time ?: 0L
        }.getOrDefault(0L)
    }

    fun currentProgrammeFor(programmes: List<EpgProgramme>, tvgId: String?): EpgProgramme? {
        if (tvgId.isNullOrBlank()) return null
        val now = System.currentTimeMillis()
        return programmes.firstOrNull {
            it.channelId.equals(tvgId, ignoreCase = true) && now in it.startMs..it.endMs
        }
    }
}
