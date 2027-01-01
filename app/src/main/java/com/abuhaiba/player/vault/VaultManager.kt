package com.abuhaiba.player.vault

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.VaultItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

object VaultManager {

    private const val KEY_ALIAS = "abu_haiba_player_vault_aes_key"
    private const val ENC_SUFFIX = ".ahvenc"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERS = 120_000
    private val videoExts = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "ts")

    fun vaultDir(context: Context): File =
        File(context.filesDir, "private_vault").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    fun hashPin(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val derived = pbkdf2(pin, salt, PBKDF2_ITERS)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "pbkdf2\$$PBKDF2_ITERS\$$saltB64\$$hashB64"
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return if (storedHash.startsWith("pbkdf2\$")) {
            val parts = storedHash.split('$')
            if (parts.size != 4) return false
            val iters = parts[1].toIntOrNull() ?: return false
            val salt = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
            val expected = runCatching { Base64.decode(parts[3], Base64.NO_WRAP) }.getOrNull() ?: return false
            val actual = pbkdf2(pin, salt, iters)
            MessageDigest.isEqual(actual, expected)
        } else {
            // Backward compatibility with legacy SHA-256 PIN hashes
            val legacy = MessageDigest.getInstance("SHA-256")
                .digest("abuhaiba_player_vault:$pin".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            MessageDigest.isEqual(
                legacy.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun pbkdf2(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encryptStreamToFile(input: InputStream, dest: File) {
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            tmp.outputStream().use { rawOut ->
                rawOut.write(iv)
                CipherOutputStream(rawOut, cipher).use { encOut ->
                    input.copyTo(encOut)
                }
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
    }

    private fun decryptFileToStream(src: File, output: OutputStream) {
        src.inputStream().use { rawIn ->
            val iv = ByteArray(GCM_IV_LEN)
            DataInputStream(rawIn).readFully(iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            CipherInputStream(rawIn, cipher).use { decIn ->
                decIn.copyTo(output)
            }
        }
    }

    private fun logicalFileName(storedName: String): String =
        if (storedName.endsWith(ENC_SUFFIX)) storedName.removeSuffix(ENC_SUFFIX) else storedName

    suspend fun listItems(context: Context): List<VaultItem> = withContext(Dispatchers.IO) {
        vaultDir(context).listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") && !it.name.endsWith(".tmp") }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val cleanName = logicalFileName(file.name)
                val ext = cleanName.substringAfterLast('.', "").lowercase()
                VaultItem(
                    fileName = cleanName,
                    displayName = cleanName.substringBeforeLast('.', cleanName),
                    path = file.absolutePath,
                    isVideo = ext in videoExts,
                    sizeBytes = file.length(),
                    addedAt = file.lastModified()
                )
            }
    }

    suspend fun hideUri(context: Context, uri: Uri, displayName: String, isVideo: Boolean): Result<VaultItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val originalExt = displayName.substringAfterLast('.', "").lowercase()
                    .takeIf { it.isNotBlank() && it.length <= 5 && it.all { ch -> ch.isLetterOrDigit() } }
                val ext = originalExt ?: if (isVideo) "mp4" else "mp3"
                val safe = FormatUtils.sanitizeFileName(displayName.substringBeforeLast('.'))
                val logicalName = "${safe}_${UUID.randomUUID().toString().take(8)}.$ext"
                val encryptedDest = File(vaultDir(context), "$logicalName$ENC_SUFFIX")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    encryptStreamToFile(input, encryptedDest)
                } ?: throw IllegalStateException("تعذر قراءة الملف")
                VaultItem(
                    fileName = logicalName,
                    displayName = logicalName.substringBeforeLast('.', logicalName),
                    path = encryptedDest.absolutePath,
                    isVideo = isVideo,
                    sizeBytes = encryptedDest.length(),
                    addedAt = encryptedDest.lastModified()
                )
            }
        }

    suspend fun restoreItem(context: Context, item: VaultItem): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(item.path)
                if (!src.exists()) throw IllegalStateException("الملف غير موجود في الخزنة")
                val destDir = File(
                    Environment.getExternalStoragePublicDirectory(
                        if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
                    ),
                    "AbuHaibaPlayer"
                ).apply { mkdirs() }
                val dest = File(destDir, logicalFileName(item.fileName))
                val tmp = File(destDir, ".${dest.name}.tmp")
                try {
                    if (src.name.endsWith(ENC_SUFFIX)) {
                        tmp.outputStream().use { out -> decryptFileToStream(src, out) }
                    } else {
                        src.copyTo(tmp, overwrite = true)
                    }
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                } catch (t: Throwable) {
                    tmp.delete()
                    throw t
                }
                src.delete()
                MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), null, null)
                dest
            }
        }

    suspend fun deleteItem(item: VaultItem): Boolean = withContext(Dispatchers.IO) {
        File(item.path).delete()
    }
}
