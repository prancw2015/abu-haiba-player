package com.abuhaiba.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.widget.RemoteViews
import com.abuhaiba.player.AbuHaibaPlayerApp
import com.abuhaiba.player.MainActivity
import com.abuhaiba.player.R
import com.abuhaiba.player.data.WidgetColorTheme
import com.abuhaiba.player.data.WidgetShape

class PlayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? AbuHaibaPlayerApp ?: return
        when (intent.action) {
            ACTION_PLAY_PAUSE -> app.audioPlayer.togglePlayPause()
            ACTION_NEXT -> app.audioPlayer.playNext()
            ACTION_PREV -> app.audioPlayer.playPrevious()
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.abuhaiba.player.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.abuhaiba.player.widget.NEXT"
        const val ACTION_PREV = "com.abuhaiba.player.widget.PREV"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, PlayerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val app = context.applicationContext as? AbuHaibaPlayerApp ?: return
            val state = app.audioPlayer.state.value
            val settings = app.repository.settings.value
            val wc = settings.widgetConfig

            val views = RemoteViews(context.packageName, R.layout.widget_player)
            val track = state.currentTrack
            views.setTextViewText(R.id.widget_title, track?.title ?: "ABU HAIBA PLAYER")
            views.setTextViewText(R.id.widget_artist, track?.artist ?: "اضغط لفتح المشغل")

            val isLight = wc.colorTheme == WidgetColorTheme.LIGHT
            val textColor = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
            val subColor = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")
            views.setTextColor(R.id.widget_title, textColor)
            views.setTextColor(R.id.widget_artist, subColor)

            val rawBg = wc.customBgColor?.toInt() ?: wc.colorTheme.bgColorHex.toInt()
            val accent = wc.customAccentColor?.toInt() ?: wc.colorTheme.accentColorHex.toInt()
            val alpha = ((wc.transparencyPercent.coerceIn(15, 100) / 100f) * 255).toInt()
            val bgWithAlpha = Color.argb(alpha, Color.red(rawBg), Color.green(rawBg), Color.blue(rawBg))

            val bgBitmap = renderWidgetBackground(wc.shape, bgWithAlpha, accent)
            views.setImageViewBitmap(R.id.widget_bg, bgBitmap)

            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )

            // Album art (respects privacy mode!)
            if (settings.hideAlbumArt || !wc.showAlbumArt || track?.albumArtUri.isNullOrBlank()) {
                views.setImageViewResource(R.id.widget_art, android.R.drawable.ic_lock_silent_mode_off)
            } else {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(Uri.parse(track!!.albumArtUri))?.use {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }.getOrNull()
                if (bmp != null) {
                    views.setImageViewBitmap(R.id.widget_art, bmp)
                } else {
                    views.setImageViewResource(R.id.widget_art, android.R.drawable.ic_media_play)
                }
            }

            // Click actions
            val openIntent = Intent(context, MainActivity::class.java)
            val openPi = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(context, ACTION_PREV, 3))

            mgr.updateAppWidget(widgetId, views)
        }

        private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, PlayerWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun renderWidgetBackground(shape: WidgetShape, bgColor: Int, accentColor: Int): Bitmap {
            val w = 480
            val h = 160
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val radius = when (shape) {
                WidgetShape.RECTANGLE -> 8f
                WidgetShape.ROUNDED -> 34f
                WidgetShape.PILL -> 80f
                WidgetShape.GLASS -> 38f
            }
            val rect = RectF(2f, 2f, w - 2f, h - 2f)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(rect, radius, radius, fillPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (shape == WidgetShape.GLASS) Color.argb(110, 255, 255, 255) else Color.argb(140, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
            return bmp
        }
    }
}
