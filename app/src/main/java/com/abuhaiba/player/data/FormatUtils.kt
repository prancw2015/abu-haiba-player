package com.abuhaiba.player.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object FormatUtils {

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSec = ms / 1000L
        val hours = TimeUnit.SECONDS.toHours(totalSec)
        val minutes = TimeUnit.SECONDS.toMinutes(totalSec) % 60
        val seconds = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatTime(ms: Long): String {
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(ms))
    }

    fun sanitizeFileName(raw: String, maxLen: Int = 80): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_")
            .trim()
            .take(maxLen)
            .ifBlank { "media_${System.currentTimeMillis()}" }
    }
}
