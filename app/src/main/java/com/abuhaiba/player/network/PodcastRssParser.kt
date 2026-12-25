package com.abuhaiba.player.network

import android.util.Xml
import com.abuhaiba.player.data.PodcastEpisode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.util.UUID
import java.util.concurrent.TimeUnit

object PodcastRssParser {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun fetchEpisodes(feedUrl: String): Result<Pair<String, List<PodcastEpisode>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(feedUrl.trim()).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("خطأ HTTP ${resp.code}")
                    val body = resp.body?.byteStream() ?: throw IllegalStateException("الخلاصة فارغة")
                    val parser = Xml.newPullParser()
                    parser.setInput(body, "UTF-8")

                    var event = parser.eventType
                    var feedTitle = "بودكاست"
                    var feedImage: String? = null
                    var inItem = false
                    var tag = ""
                    var itemTitle = ""
                    var itemAudio = ""
                    var itemDate = ""
                    val episodes = mutableListOf<PodcastEpisode>()

                    while (event != XmlPullParser.END_DOCUMENT && episodes.size < 60) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                tag = parser.name
                                if (tag == "item") {
                                    inItem = true
                                    itemTitle = ""
                                    itemAudio = ""
                                    itemDate = ""
                                } else if (inItem && tag == "enclosure") {
                                    val u = parser.getAttributeValue(null, "url").orEmpty()
                                    if (u.startsWith("http")) itemAudio = u
                                } else if (!inItem && (tag == "itunes:image" || tag == "image")) {
                                    val href = parser.getAttributeValue(null, "href")
                                    if (!href.isNullOrBlank()) feedImage = href
                                }
                            }
                            XmlPullParser.TEXT -> {
                                val t = parser.text.orEmpty().trim()
                                if (t.isNotEmpty()) {
                                    if (inItem) {
                                        when (tag) {
                                            "title" -> if (itemTitle.isEmpty()) itemTitle = t
                                            "pubDate" -> if (itemDate.isEmpty()) itemDate = t.take(16)
                                        }
                                    } else {
                                        if (tag == "title" && feedTitle == "بودكاست") feedTitle = t
                                    }
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name == "item" && inItem) {
                                    if (itemAudio.isNotBlank()) {
                                        episodes.add(
                                            PodcastEpisode(
                                                id = UUID.randomUUID().toString(),
                                                feedTitle = feedTitle,
                                                title = itemTitle.ifBlank { "حلقة ${episodes.size + 1}" },
                                                audioUrl = itemAudio,
                                                pubDate = itemDate,
                                                imageUrl = feedImage
                                            )
                                        )
                                    }
                                    inItem = false
                                }
                                tag = ""
                            }
                        }
                        event = parser.next()
                    }
                    feedTitle to episodes
                }
            }
        }
}
