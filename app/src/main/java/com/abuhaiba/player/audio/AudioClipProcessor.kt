package com.abuhaiba.player.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

data class AudioExportResult(
    val fileName: String,
    val uri: Uri?,
    val filePath: String?
)

object AudioClipProcessor {

    suspend fun exportClip(
        context: Context,
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        speed: Float,
        pitch: Float,
        reverbEnabled: Boolean,
        outputBaseName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<AudioExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(0.05f)
            val decoded = decodeSegmentToPcm(context, sourceUri, startMs, endMs) { p ->
                onProgress(0.05f + p * 0.45f)
            }
            onProgress(0.52f)

            var samples = decoded.pcm
            val sampleRate = decoded.sampleRate
            val channels = decoded.channels

            if (abs(speed - 1.0f) > 0.01f || abs(pitch - 1.0f) > 0.01f) {
                samples = applySpeedAndPitch(samples, sampleRate, channels, speed, pitch)
            }
            onProgress(0.68f)

            if (reverbEnabled) {
                samples = applySchroederReverb(samples, sampleRate, channels)
            }
            onProgress(0.76f)

            val safeName = outputBaseName
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .trim()
                .ifBlank { "AbuHaiba_Clip_${System.currentTimeMillis()}" }
            val fileName = "$safeName.m4a"

            val tempOut = File(context.cacheDir, "export_${System.currentTimeMillis()}.m4a")
            try {
                encodePcmToM4a(samples, sampleRate, channels, tempOut) { p ->
                    onProgress(0.76f + p * 0.20f)
                }
                val saved = saveToPublicMusic(context, tempOut, fileName)
                onProgress(1.0f)
                saved
            } finally {
                runCatching { tempOut.delete() }
            }
        }
    }

    private data class DecodedPcm(
        val pcm: ShortArray,
        val sampleRate: Int,
        val channels: Int
    )

    private fun decodeSegmentToPcm(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        onProgress: (Float) -> Unit
    ): DecodedPcm {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)

        var trackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIdx = i
                format = f
                break
            }
        }
        require(trackIdx >= 0 && format != null) { "لم يتم العثور على مسار صوتي في الملف" }

        extractor.selectTrack(trackIdx)
        val mime = format.getString(MediaFormat.KEY_MIME)!!
        val startUs = (startMs.coerceAtLeast(0L)) * 1000L
        val totalDurUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
        } else 0L
        val endUs = if (endMs > startMs) endMs * 1000L else totalDurUs.coerceAtLeast(startUs + 1_000_000L)

        if (startUs > 0L) {
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        }

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmBytes = ByteArrayOutputStream(256 * 1024)
        val info = MediaCodec.BufferInfo()
        var outSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var outChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var inputDone = false
        var outputDone = false

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        val pts = extractor.sampleTime
                        if (sampleSize < 0 || (endUs > 0 && pts > endUs)) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            outSampleRate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            outChannels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        if (info.size > 0 && info.presentationTimeUs >= startUs - 20_000L &&
                            (endUs <= 0L || info.presentationTimeUs <= endUs + 20_000L)
                        ) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            pcmBytes.write(chunk)
                            if (endUs > startUs) {
                                val frac = ((info.presentationTimeUs - startUs).toFloat() / (endUs - startUs)).coerceIn(0f, 1f)
                                onProgress(frac)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }

        val raw = pcmBytes.toByteArray()
        val shortCount = raw.size / 2
        val shorts = ShortArray(shortCount)
        ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        return DecodedPcm(shorts, outSampleRate, outChannels.coerceIn(1, 2))
    }

    private fun applySpeedAndPitch(
        input: ShortArray,
        sampleRate: Int,
        channels: Int,
        speed: Float,
        pitch: Float
    ): ShortArray {
        val frames = input.size / channels
        if (frames < 64) return input

        // Step 1: Time-stretch by (speed / pitch) using WSOLA-style overlap-add so pitch stays clean
        val timeRatio = (speed / pitch).coerceIn(0.4f, 2.5f)
        val stretched = if (abs(timeRatio - 1.0f) > 0.02f) {
            timeStretchOverlapAdd(input, sampleRate, channels, timeRatio)
        } else {
            input
        }

        // Step 2: Resample by `pitch` (changes pitch & speed together by `pitch`, resulting in net speed = speed, net pitch = pitch)
        if (abs(pitch - 1.0f) <= 0.01f) return stretched
        val sFrames = stretched.size / channels
        val outFrames = (sFrames / pitch).roundToInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * channels)
        for (i in 0 until outFrames) {
            val srcPos = i * pitch.toDouble()
            val idx0 = srcPos.toInt().coerceIn(0, sFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, sFrames - 1)
            val frac = (srcPos - idx0).toFloat()
            for (ch in 0 until channels) {
                val s0 = stretched[idx0 * channels + ch].toFloat()
                val s1 = stretched[idx1 * channels + ch].toFloat()
                out[i * channels + ch] = (s0 + (s1 - s0) * frac).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun timeStretchOverlapAdd(
        input: ShortArray,
        sampleRate: Int,
        channels: Int,
        speedRatio: Float
    ): ShortArray {
        val inFrames = input.size / channels
        val winFrames = (sampleRate * 0.040).toInt().coerceIn(256, 4096) // 40ms window
        val hopOut = winFrames / 2
        val hopIn = (hopOut * speedRatio).roundToInt().coerceAtLeast(1)

        val estOutFrames = ((inFrames.toFloat() / speedRatio).roundToInt() + winFrames).coerceAtLeast(winFrames)
        val accum = FloatArray(estOutFrames * channels)
        val norm = FloatArray(estOutFrames)

        // Hann window
        val hann = FloatArray(winFrames) { i ->
            (0.5 * (1.0 - cos(2.0 * Math.PI * i / (winFrames - 1)))).toFloat()
        }

        var inPos = 0
        var outPos = 0
        while (inPos + winFrames <= inFrames && outPos + winFrames <= estOutFrames) {
            for (i in 0 until winFrames) {
                val w = hann[i]
                norm[outPos + i] += w
                for (ch in 0 until channels) {
                    accum[(outPos + i) * channels + ch] += input[(inPos + i) * channels + ch] * w
                }
            }
            inPos += hopIn
            outPos += hopOut
        }

        val actualFrames = outPos.coerceAtLeast(1)
        val out = ShortArray(actualFrames * channels)
        for (i in 0 until actualFrames) {
            val n = norm[i].coerceAtLeast(0.001f)
            for (ch in 0 until channels) {
                out[i * channels + ch] = (accum[i * channels + ch] / n).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return out
    }

    private fun applySchroederReverb(
        input: ShortArray,
        sampleRate: Int,
        channels: Int
    ): ShortArray {
        val frames = input.size / channels
        // Tail of 1.2s for lush slowed+reverb fade
        val tailFrames = (sampleRate * 1.2f).toInt()
        val totalFrames = frames + tailFrames
        val out = ShortArray(totalFrames * channels)

        val scale = sampleRate / 44100f
        val combDelays = intArrayOf(
            (1557 * scale).toInt().coerceAtLeast(64),
            (1617 * scale).toInt().coerceAtLeast(64),
            (1491 * scale).toInt().coerceAtLeast(64),
            (1422 * scale).toInt().coerceAtLeast(64)
        )
        val combFeedback = 0.80f
        val allPassDelays = intArrayOf(
            (225 * scale).toInt().coerceAtLeast(32),
            (556 * scale).toInt().coerceAtLeast(32)
        )

        for (ch in 0 until channels) {
            val combBufs = Array(combDelays.size) { FloatArray(combDelays[it] + ch * 23) }
            val combIdx = IntArray(combDelays.size)
            val apBufs = Array(allPassDelays.size) { FloatArray(allPassDelays[it] + ch * 11) }
            val apIdx = IntArray(allPassDelays.size)

            for (i in 0 until totalFrames) {
                val dry = if (i < frames) input[i * channels + ch] / 32768f else 0f
                var wet = 0f
                for (c in combDelays.indices) {
                    val buf = combBufs[c]
                    val idx = combIdx[c]
                    val delayed = buf[idx]
                    buf[idx] = dry + delayed * combFeedback
                    combIdx[c] = (idx + 1) % buf.size
                    wet += delayed
                }
                wet *= 0.25f

                for (a in allPassDelays.indices) {
                    val buf = apBufs[a]
                    val idx = apIdx[a]
                    val bufOut = buf[idx]
                    val inputVal = wet
                    buf[idx] = inputVal + bufOut * 0.5f
                    wet = bufOut - inputVal * 0.5f
                    apIdx[a] = (idx + 1) % buf.size
                }

                val mixed = (dry * 0.72f + wet * 0.38f).coerceIn(-0.98f, 0.98f)
                out[i * channels + ch] = (mixed * 32767f).roundToInt().toShort()
            }
        }
        return out
    }

    private fun encodePcmToM4a(
        pcm: ShortArray,
        sampleRate: Int,
        channels: Int,
        outFile: File,
        onProgress: (Float) -> Unit
    ) {
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val encoder = MediaCodec.createEncoderByType(mime)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false

        val totalSamples = pcm.size
        var sampleOffset = 0
        var inputDone = false
        var outputDone = false
        val info = MediaCodec.BufferInfo()
        val byteBuf = ByteArray(totalSamples * 2)
        ByteBuffer.wrap(byteBuf).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)
        val totalBytes = byteBuf.size
        var byteOffset = 0

        try {
            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = encoder.getInputBuffer(inIdx)!!
                        buf.clear()
                        if (byteOffset >= totalBytes) {
                            encoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val chunkLen = min(buf.remaining(), totalBytes - byteOffset)
                            buf.put(byteBuf, byteOffset, chunkLen)
                            val frameOffset = sampleOffset / channels
                            val ptsUs = (frameOffset * 1_000_000L) / sampleRate
                            encoder.queueInputBuffer(inIdx, 0, chunkLen, ptsUs, 0)
                            byteOffset += chunkLen
                            sampleOffset += chunkLen / 2
                            onProgress(byteOffset.toFloat() / totalBytes.coerceAtLeast(1))
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        muxerTrack = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && muxerStarted) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(muxerTrack, outBuf, info)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun saveToPublicMusic(context: Context, tempFile: File, fileName: String): AudioExportResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AbuHaibaPlayer")
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("تعذر إنشاء ملف الصوت في المجلد العام")
            resolver.openOutputStream(uri)?.use { out ->
                tempFile.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return AudioExportResult(fileName = fileName, uri = uri, filePath = null)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "AbuHaibaPlayer")
            dir.mkdirs()
            val dest = File(dir, fileName)
            tempFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("audio/mp4"), null)
            return AudioExportResult(fileName = fileName, uri = Uri.fromFile(dest), filePath = dest.absolutePath)
        }
    }
}
