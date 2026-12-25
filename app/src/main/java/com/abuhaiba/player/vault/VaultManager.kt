package com.abuhaiba.player.vault

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.VaultItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

object VaultManager {

    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "ts")

    fun vaultDir(context: Context): File =
        File(context.filesDir, "private_vault").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("abuhaiba_player_vault:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean =
        !storedHash.isNullOrBlank() && hashPin(pin) == storedHash

    suspend fun listItems(context: Context): List<VaultItem> = withContext(Dispatchers.IO) {
        vaultDir(context).listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                VaultItem(
                    fileName = file.name,
                    displayName = file.nameWithoutExtension,
                    path = file.absolutePath,
                    isVideo = file.extension.lowercase() in videoExts,
                    sizeBytes = file.length(),
                    addedAt = file.lastModified()
                )
            }
    }

    suspend fun hideUri(context: Context, uri: Uri, displayName: String, isVideo: Boolean): Result<VaultItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ext = if (isVideo) "mp4" else "mp3"
                val safe = FormatUtils.sanitizeFileName(displayName.substringBeforeLast('.'))
                val dest = File(vaultDir(context), "${safe}_${System.currentTimeMillis() % 10000}.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("تعذر قراءة الملف")
                VaultItem(dest.name, dest.nameWithoutExtension, dest.absolutePath, isVideo, dest.length(), dest.lastModified())
            }
        }

    suspend fun restoreItem(context: Context, item: VaultItem): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(item.path)
                val destDir = File(
                    Environment.getExternalStoragePublicDirectory(
                        if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
                    ),
                    "AbuHaibaPlayer"
                ).apply { mkdirs() }
                val dest = File(destDir, item.fileName)
                src.copyTo(dest, overwrite = true)
                src.delete()
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
                dest
            }
        }

    suspend fun deleteItem(item: VaultItem): Boolean = withContext(Dispatchers.IO) {
        File(item.path).delete()
    }
}
