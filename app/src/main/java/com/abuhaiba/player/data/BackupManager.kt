package com.abuhaiba.player.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {

    fun buildTrackCatalogText(
        tracks: List<AudioTrackItem>,
        playlists: List<AudioPlaylist>,
        accountEmail: String?
    ): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("🎵 ABU HAIBA PLAYER - قائمة الصوتيات")
        sb.appendLine("التاريخ: ${sdf.format(Date())}")
        if (!accountEmail.isNullOrBlank()) sb.appendLine("حساب جوجل: $accountEmail")
        sb.appendLine("إجمالي المقاطع: ${tracks.size}")
        sb.appendLine("══════════════════════════════")
        tracks.forEachIndexed { idx, t ->
            sb.appendLine("${idx + 1}. ${t.title} — ${t.artist} (${FormatUtils.formatDuration(t.durationMs)})")
        }
        if (playlists.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("📂 قوائم التشغيل:")
            playlists.forEach { pl ->
                sb.appendLine("• ${pl.name} (${pl.trackIds.size} مقطع)")
            }
        }
        return sb.toString()
    }

    suspend fun backupTracksToTreeUri(
        context: Context,
        treeUri: Uri,
        tracks: List<AudioTrackItem>,
        playlists: List<AudioPlaylist>,
        accountEmail: String?,
        onProgress: (done: Int, total: Int) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDir = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("تعذر الوصول للمجلد المختار")
            val folderName = "AbuHaiba_Music_Backup"
            val targetDir = rootDir.findFile(folderName)?.takeIf { it.isDirectory }
                ?: rootDir.createDirectory(folderName)
                ?: rootDir

            // Write catalog text file
            val catalogText = buildTrackCatalogText(tracks, playlists, accountEmail)
            targetDir.findFile("Music_Catalog.txt")?.delete()
            targetDir.createFile("text/plain", "Music_Catalog.txt")?.let { doc ->
                context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                    out.write(catalogText.toByteArray(Charsets.UTF_8))
                }
            }

            var copied = 0
            val total = tracks.size
            tracks.forEachIndexed { index, track ->
                onProgress(index, total)
                val baseName = track.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "track_$index" }
                val ext = track.path.substringAfterLast('.', "mp3").lowercase().take(5).ifBlank { "mp3" }
                val fileName = "$baseName.$ext"
                if (targetDir.findFile(fileName) == null) {
                    val mime = when (ext) {
                        "m4a", "mp4" -> "audio/mp4"
                        "wav" -> "audio/wav"
                        "flac" -> "audio/flac"
                        "ogg", "opus" -> "audio/ogg"
                        else -> "audio/mpeg"
                    }
                    val dest = targetDir.createFile(mime, fileName)
                    if (dest != null) {
                        runCatching {
                            context.contentResolver.openInputStream(Uri.parse(track.uriString))?.use { input ->
                                context.contentResolver.openOutputStream(dest.uri)?.use { output ->
                                    input.copyTo(output)
                                }
                            }
                            copied++
                        }
                    }
                } else {
                    copied++
                }
            }
            onProgress(total, total)
            copied
        }
    }

    suspend fun restoreTracksFromTreeUri(
        context: Context,
        treeUri: Uri,
        onProgress: (done: Int, total: Int) -> Unit
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rootDir = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("تعذر الوصول للمجلد المختار")
            val audioExts = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma")
            val files = rootDir.listFiles().filter { doc ->
                doc.isFile && (doc.name?.substringAfterLast('.', "")?.lowercase() in audioExts)
            }
            var restored = 0
            files.forEachIndexed { idx, doc ->
                onProgress(idx, files.size)
                val name = doc.name ?: "restored_$idx.mp3"
                val mime = doc.type ?: "audio/mpeg"
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val values = ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                            put(MediaStore.Audio.Media.MIME_TYPE, mime)
                            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AbuHaibaRestored")
                            put(MediaStore.Audio.Media.IS_MUSIC, 1)
                            put(MediaStore.Audio.Media.IS_PENDING, 1)
                        }
                        val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            context.contentResolver.openInputStream(doc.uri)?.use { input ->
                                context.contentResolver.openOutputStream(uri)?.use { out ->
                                    input.copyTo(out)
                                }
                            }
                            values.clear()
                            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                            context.contentResolver.update(uri, values, null, null)
                            restored++
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "AbuHaibaRestored")
                        dir.mkdirs()
                        val dest = File(dir, name)
                        context.contentResolver.openInputStream(doc.uri)?.use { input ->
                            dest.outputStream().use { out -> input.copyTo(out) }
                        }
                        MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
                        restored++
                    }
                }
            }
            onProgress(files.size, files.size)
            restored
        }
    }
}
