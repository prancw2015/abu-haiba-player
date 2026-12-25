package com.abuhaiba.player.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object ExoPlayerFactory {

    private fun buildOkHttpClient(userAgent: String?, referer: String?): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                if (!userAgent.isNullOrBlank()) {
                    reqBuilder.header("User-Agent", userAgent)
                }
                if (!referer.isNullOrBlank()) {
                    reqBuilder.header("Referer", referer)
                }
                chain.proceed(reqBuilder.build())
            }
            .build()
    }

    @OptIn(UnstableApi::class)
    fun create(
        context: Context,
        userAgent: String? = null,
        referer: String? = null,
        isLive: Boolean = false
    ): ExoPlayer {
        val okHttp = buildOkHttpClient(userAgent, referer)
        val httpFactory = OkHttpDataSource.Factory(okHttp)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (isLive) 2000 else 5000,
                if (isLive) 15000 else 50000,
                1500,
                2500
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun buildMediaItem(
        uriString: String,
        title: String,
        subtitleUri: Uri? = null,
        subtitleMime: String? = null
    ): MediaItem {
        val builder = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(title)
                    .build()
            )
        if (subtitleUri != null) {
            val mime = subtitleMime ?: androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
                .setMimeType(mime)
                .setLanguage("ar")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }
}
