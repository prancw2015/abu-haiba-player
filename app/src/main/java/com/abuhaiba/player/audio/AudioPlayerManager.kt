package com.abuhaiba.player.audio

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.media.audiofx.Visualizer
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.abuhaiba.player.data.AudioTrackItem
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.data.LrcLine
import com.abuhaiba.player.data.RepeatModeOption
import com.abuhaiba.player.data.TrackLoop
import com.abuhaiba.player.widget.PlayerWidgetProvider
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class AudioUiState(
    val currentTrack: AudioTrackItem? = null,
    val queue: List<AudioTrackItem> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val reverbEnabled: Boolean = false,
    val reverbPreset: Int = PresetReverb.PRESET_LARGEHALL.toInt(),
    val activeLoop: TrackLoop? = null,
    val tempLoopStartMs: Long? = null,
    val visualizerLevels: List<Float> = List(28) { 0.08f },
    val spectrumBands16: List<Float> = List(16) { 0.06f },
    val estimatedBpm: Int = 0,
    val beatPulse: Float = 0f,
    val isRealFftActive: Boolean = false,
    val lyrics: List<LrcLine> = emptyList(),
    val sleepTimerRemainingSec: Long = 0L,
    val sleepAtEndOfTrack: Boolean = false,
    val audioBoostPercent: Int = 100,
    val equalizer: EqualizerState = EqualizerState()
)

class AudioPlayerManager(
    context: Context,
    initialEq: EqualizerState,
    private val onPersistEq: (EqualizerState) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    @Suppress("DEPRECATION")
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var audioVisualizer: Visualizer? = null
    private var fftBuffer = ByteArray(512)

    // Beat / BPM detection state
    private var bassEnergyAvg = 0.15f
    private var lastBeatMs = 0L
    private val beatIntervals = ArrayDeque<Long>(16)
    private var currentBeatPulse = 0f

    private val _state = MutableStateFlow(AudioUiState(equalizer = initialEq))
    val state: StateFlow<AudioUiState> = _state.asStateFlow()

    init {
        connectController()
    }

    private fun connectController() {
        val token = SessionToken(appContext, ComponentName(appContext, AudioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    mc.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _state.update { it.copy(isPlaying = isPlaying) }
                            if (isPlaying) startTicker()
                            PlayerWidgetProvider.refreshAll(appContext)
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            if (_state.value.sleepAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                                mc.pause()
                                _state.update { it.copy(sleepAtEndOfTrack = false, isPlaying = false) }
                                PlayerWidgetProvider.refreshAll(appContext)
                                return
                            }
                            val idx = mc.currentMediaItemIndex
                            val track = _state.value.queue.getOrNull(idx)
                            if (track != null) {
                                _state.update {
                                    it.copy(
                                        currentTrack = track,
                                        positionMs = 0L,
                                        durationMs = mc.duration.coerceAtLeast(track.durationMs),
                                        activeLoop = null,
                                        tempLoopStartMs = null,
                                        lyrics = LrcParser.findSidecarLyrics(track.path)
                                    )
                                }
                                PlayerWidgetProvider.refreshAll(appContext)
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY) {
                                _state.update {
                                    it.copy(durationMs = mc.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L))
                                }
                            }
                        }
                    })
                    attachAudioEffects()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun attachAudioEffects() {
        runCatching {
            equalizer = Equalizer(0, 0).apply { enabled = _state.value.equalizer.enabled }
            bassBoost = BassBoost(0, 0).apply { enabled = _state.value.equalizer.enabled }
            @Suppress("DEPRECATION")
            virtualizer = Virtualizer(0, 0).apply { enabled = _state.value.equalizer.enabled }
            presetReverb = PresetReverb(0, 0).apply {
                preset = _state.value.reverbPreset.toShort()
                enabled = _state.value.reverbEnabled
            }
            loudnessEnhancer = LoudnessEnhancer(0).apply {
                val boostGain = when (_state.value.audioBoostPercent) {
                    150 -> 400
                    200 -> 900
                    else -> 0
                }
                val eqGain = if (_state.value.equalizer.enabled) _state.value.equalizer.loudnessGainMb else 0
                val totalGain = maxOf(boostGain, eqGain)
                setTargetGain(totalGain)
                enabled = totalGain > 0
            }
            applyEqualizer(_state.value.equalizer)
        }
        reattachVisualizer()
    }

    fun reattachVisualizer() {
        runCatching { audioVisualizer?.release() }
        audioVisualizer = null
        val ok = runCatching {
            val range = Visualizer.getCaptureSizeRange()
            val desired = 512.coerceIn(range[0], range[1])
            fftBuffer = ByteArray(desired)
            audioVisualizer = Visualizer(0).apply {
                captureSize = desired
                enabled = true
            }
            true
        }.getOrDefault(false)
        _state.update { it.copy(isRealFftActive = ok) }
    }

    fun playTrack(track: AudioTrackItem, queue: List<AudioTrackItem> = listOf(track)) {
        val mc = controller ?: return
        val effectiveQueue = if (queue.isEmpty()) listOf(track) else queue
        val startIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val mediaItems = effectiveQueue.map { item ->
            val metadata = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.artist)
                .setAlbumTitle(item.album)
                .apply {
                    if (!item.albumArtUri.isNullOrBlank()) {
                        setArtworkUri(Uri.parse(item.albumArtUri))
                    }
                }
                .build()
            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(Uri.parse(item.uriString))
                .setMediaMetadata(metadata)
                .build()
        }

        _state.update {
            it.copy(
                currentTrack = track,
                queue = effectiveQueue,
                positionMs = 0L,
                durationMs = track.durationMs,
                activeLoop = null,
                tempLoopStartMs = null,
                lyrics = LrcParser.findSidecarLyrics(track.path)
            )
        }

        mc.setMediaItems(mediaItems, startIndex, 0L)
        mc.setPlaybackParameters(PlaybackParameters(_state.value.playbackSpeed, _state.value.playbackPitch))
        mc.prepare()
        mc.play()
        startTicker()
        PlayerWidgetProvider.refreshAll(appContext)
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
        PlayerWidgetProvider.refreshAll(appContext)
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0L)
        controller?.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun playNext() {
        controller?.seekToNextMediaItem()
    }

    fun playPrevious() {
        controller?.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        controller?.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.OFF
        }
        controller?.repeatMode = when (next) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun setPlaybackSpeed(speed: Float) {
        setSpeedAndPitch(speed, _state.value.playbackPitch)
    }

    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        val p = pitch.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackParameters(PlaybackParameters(s, p))
        _state.update { it.copy(playbackSpeed = s, playbackPitch = p) }
    }

    fun setReverb(enabled: Boolean, preset: Int = _state.value.reverbPreset) {
        runCatching {
            presetReverb?.preset = preset.toShort()
            presetReverb?.enabled = enabled
        }
        _state.update { it.copy(reverbEnabled = enabled, reverbPreset = preset) }
    }

    fun toggleSlowedReverbPreset() {
        val isCurrentlySlowed = _state.value.playbackSpeed < 0.95f && _state.value.reverbEnabled
        if (isCurrentlySlowed) {
            setSpeedAndPitch(1.0f, 1.0f)
            setReverb(false)
        } else {
            setSpeedAndPitch(0.85f, 0.88f)
            setReverb(true, PresetReverb.PRESET_LARGEHALL.toInt())
        }
    }

    fun markLoopStart(ms: Long? = null) {
        val pos = ms ?: _state.value.positionMs
        _state.update { it.copy(tempLoopStartMs = pos) }
    }

    fun setActiveLoop(loop: TrackLoop?) {
        _state.update { it.copy(activeLoop = loop, tempLoopStartMs = null) }
        if (loop != null) {
            val pos = _state.value.positionMs
            if (pos < loop.startMs || pos >= loop.endMs) {
                seekTo(loop.startMs)
            }
        }
    }

    fun setCustomLyrics(lrcContent: String) {
        _state.update { it.copy(lyrics = LrcParser.parse(lrcContent)) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        runCatching { controller?.volume = 1f }
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0L, sleepAtEndOfTrack = false) }
            return
        }
        _state.update { it.copy(sleepTimerRemainingSec = minutes * 60L, sleepAtEndOfTrack = false) }
        sleepJob = scope.launch {
            var remaining = minutes * 60L
            val fadeStartSec = 10L
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                if (remaining in 1L..fadeStartSec) {
                    val vol = (remaining.toFloat() / fadeStartSec.toFloat()).coerceIn(0.05f, 1f)
                    runCatching { controller?.volume = vol }
                }
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            controller?.pause()
            runCatching { controller?.volume = 1f }
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingSec = 0L) }
            PlayerWidgetProvider.refreshAll(appContext)
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepJob?.cancel()
        runCatching { controller?.volume = 1f }
        _state.update { it.copy(sleepTimerRemainingSec = 0L, sleepAtEndOfTrack = true) }
    }

    fun applyEqualizer(eq: EqualizerState) {
        _state.update { it.copy(equalizer = eq) }
        onPersistEq(eq)
        runCatching {
            equalizer?.let { fx ->
                fx.enabled = eq.enabled
                val bands = fx.numberOfBands.toInt()
                val minLevel = fx.bandLevelRange[0].toInt()
                val maxLevel = fx.bandLevelRange[1].toInt()
                for (i in 0 until minOf(bands, eq.bandLevels.size)) {
                    fx.setBandLevel(i.toShort(), eq.bandLevels[i].coerceIn(minLevel, maxLevel).toShort())
                }
            }
            bassBoost?.let { bb ->
                bb.enabled = eq.enabled && eq.bassBoostStrength > 0
                bb.setStrength(eq.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
            virtualizer?.let { vz ->
                vz.enabled = eq.enabled && eq.virtualizerStrength > 0
                vz.setStrength(eq.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
            loudnessEnhancer?.let { le ->
                le.enabled = eq.enabled && eq.loudnessGainMb > 0
                le.setTargetGain(eq.loudnessGainMb.coerceIn(0, 2000))
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        controller?.stop()
        beatIntervals.clear()
        currentBeatPulse = 0f
        _state.update {
            it.copy(
                currentTrack = null,
                isPlaying = false,
                positionMs = 0L,
                activeLoop = null,
                tempLoopStartMs = null,
                visualizerLevels = List(28) { 0.08f },
                spectrumBands16 = List(16) { 0.06f },
                estimatedBpm = 0,
                beatPulse = 0f
            )
        }
        PlayerWidgetProvider.refreshAll(appContext)
    }

    fun cycleAudioBoost() {
        val next = when (_state.value.audioBoostPercent) {
            100 -> 150
            150 -> 200
            else -> 100
        }
        val gainMb = when (next) {
            150 -> 400
            200 -> 900
            else -> 0
        }
        _state.update { it.copy(audioBoostPercent = next) }
        runCatching {
            if (loudnessEnhancer == null) {
                loudnessEnhancer = LoudnessEnhancer(0)
            }
            loudnessEnhancer?.setTargetGain(gainMb)
            loudnessEnhancer?.enabled = gainMb > 0
        }
    }

    fun release() {
        tickerJob?.cancel()
        sleepJob?.cancel()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { audioVisualizer?.release() }
        controller?.release()
        controller = null
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tick = 0
            while (controller?.isPlaying == true) {
                val pos = (controller?.currentPosition ?: 0L).coerceAtLeast(0L)
                val dur = controller?.duration ?: 0L

                val loop = _state.value.activeLoop
                if (loop != null && loop.endMs > loop.startMs && pos >= loop.endMs) {
                    controller?.seekTo(loop.startMs)
                }

                val frame = sampleAudioAnalysis(pos, tick++)
                _state.update {
                    it.copy(
                        positionMs = pos,
                        durationMs = if (dur > 0L) dur else it.durationMs,
                        visualizerLevels = frame.levels28,
                        spectrumBands16 = frame.bands16,
                        estimatedBpm = frame.bpm,
                        beatPulse = frame.beatPulse,
                        isRealFftActive = frame.isReal
                    )
                }
                delay(65L)
            }
            currentBeatPulse = 0f
            _state.update {
                it.copy(
                    visualizerLevels = List(28) { 0.08f },
                    spectrumBands16 = List(16) { 0.06f },
                    beatPulse = 0f
                )
            }
        }
    }

    private data class AudioAnalysisFrame(
        val levels28: List<Float>,
        val bands16: List<Float>,
        val bpm: Int,
        val beatPulse: Float,
        val isReal: Boolean
    )

    private fun sampleAudioAnalysis(posMs: Long, tick: Int): AudioAnalysisFrame {
        val realBands16 = runCatching {
            val vz = audioVisualizer ?: return@runCatching null
            if (!vz.enabled) vz.enabled = true
            if (vz.getFft(fftBuffer) == Visualizer.SUCCESS) {
                val totalBins = (fftBuffer.size / 2).coerceAtLeast(32)
                val out16 = ArrayList<Float>(16)
                for (band in 0 until 16) {
                    val startFrac = (band / 16.0).pow(1.65)
                    val endFrac = ((band + 1) / 16.0).pow(1.65)
                    val bStart = (1 + (startFrac * (totalBins - 2)).toInt()).coerceIn(1, totalBins - 1)
                    val bEnd = (1 + (endFrac * (totalBins - 2)).toInt()).coerceIn(bStart, totalBins - 1)
                    var sum = 0f
                    var count = 0
                    for (b in bStart..bEnd) {
                        val idx = b * 2
                        if (idx + 1 < fftBuffer.size) {
                            val r = fftBuffer[idx].toInt()
                            val im = fftBuffer[idx + 1].toInt()
                            val mag = hypot(r.toDouble(), im.toDouble()).toFloat()
                            sum += mag
                            count++
                        }
                    }
                    val avgMag = if (count > 0) sum / count else 0f
                    // Logarithmic perceptual scaling
                    val dbNorm = (log10(1f + avgMag * 1.4f) / log10(120f)).coerceIn(0.05f, 1.0f)
                    out16.add(dbNorm)
                }
                if (out16.any { it > 0.09f }) out16 else null
            } else null
        }.getOrNull()

        val bands16 = realBands16 ?: run {
            // Musical harmonic synthesis fallback when RECORD_AUDIO is not granted
            val t = (posMs / 1000.0) * _state.value.playbackSpeed
            List(16) { i ->
                val phase = t * (2.2 + (i % 6) * 0.65) + i * 0.48 + tick * 0.04
                val bassWeight = if (i < 4) 1.15f else if (i < 10) 0.92f else 0.72f
                val pulse = 0.52f + 0.48f * sin(t * 4.3).toFloat()
                (abs(sin(phase)).toFloat() * bassWeight * (0.45f + 0.55f * pulse)).coerceIn(0.08f, 0.98f)
            }
        }

        // Map 16 bands smoothly to 28 bars for AudioVisualizerView
        val levels28 = List(28) { i ->
            val pos = (i / 27f) * 15f
            val lo = pos.toInt().coerceIn(0, 15)
            val hi = (lo + 1).coerceIn(0, 15)
            val frac = pos - lo
            (bands16[lo] * (1f - frac) + bands16[hi] * frac).coerceIn(0.08f, 1.0f)
        }

        // Real-time Bass Energy Flux Beat & BPM detector (bands 0..2 = 32Hz..125Hz)
        val bassNow = (bands16[0] * 0.45f + bands16[1] * 0.35f + bands16[2] * 0.20f)
        val nowMs = System.currentTimeMillis()
        currentBeatPulse = (currentBeatPulse * 0.72f).coerceAtLeast(0f)

        if (bassNow > bassEnergyAvg * 1.24f && bassNow > 0.28f && (nowMs - lastBeatMs) > 270L) {
            currentBeatPulse = 1.0f
            if (lastBeatMs > 0L) {
                val interval = nowMs - lastBeatMs
                if (interval in 300L..1200L) {
                    if (beatIntervals.size >= 12) beatIntervals.removeFirst()
                    beatIntervals.addLast(interval)
                }
            }
            lastBeatMs = nowMs
        }
        bassEnergyAvg = bassEnergyAvg * 0.88f + bassNow * 0.12f

        val bpm = if (beatIntervals.size >= 3) {
            val sorted = beatIntervals.sorted()
            val medianMs = sorted[sorted.size / 2].toFloat()
            ((60_000f / medianMs) * _state.value.playbackSpeed).roundToInt().coerceIn(60, 195)
        } else if (realBands16 == null) {
            (116 * _state.value.playbackSpeed).roundToInt().coerceIn(60, 195)
        } else {
            _state.value.estimatedBpm
        }

        return AudioAnalysisFrame(
            levels28 = levels28,
            bands16 = bands16,
            bpm = bpm,
            beatPulse = currentBeatPulse,
            isReal = realBands16 != null
        )
    }

    companion object {
        val EQ_PRESETS: List<Pair<String, List<Int>>> = listOf(
            "عادي" to listOf(0, 0, 0, 0, 0),
            "باس قوي" to listOf(800, 550, 0, 200, 450),
            "باس عميق" to listOf(1050, 750, 100, 150, 300),
            "مهرجانات" to listOf(900, 600, -150, 450, 750),
            "طرب شرقي" to listOf(450, 250, 400, 550, 350),
            "شعبي / خليجي" to listOf(650, 350, 300, 500, 450),
            "قرآن وتلاوة" to listOf(150, 250, 550, 500, 200),
            "بودكاست / كلام" to listOf(-300, 100, 650, 600, 200),
            "سينمائي" to listOf(700, 400, 150, 350, 600),
            "ليلي هادئ" to listOf(200, 150, 250, 100, -200),
            "روك" to listOf(550, 250, -150, 350, 600),
            "بوب" to listOf(-150, 350, 550, 350, -150),
            "هيب هوب" to listOf(750, 450, 50, 250, 400),
            "تراب / راب" to listOf(950, 550, -100, 300, 550),
            "إلكترونيك" to listOf(650, 350, -200, 450, 700),
            "جاز" to listOf(400, 250, -200, 300, 450),
            "كلاسيك" to listOf(450, 250, 0, 250, 450),
            "سماعات" to listOf(350, 150, 200, 450, 550)
        )

        val REVERB_PRESETS: List<Pair<Int, String>> = listOf(
            PresetReverb.PRESET_SMALLROOM.toInt() to "غرفة صغيرة",
            PresetReverb.PRESET_MEDIUMROOM.toInt() to "غرفة متوسطة",
            PresetReverb.PRESET_MEDIUMHALL.toInt() to "قاعة متوسطة",
            PresetReverb.PRESET_LARGEHALL.toInt() to "قاعة كبيرة",
            PresetReverb.PRESET_PLATE.toInt() to "صدى ناعم"
        )
    }
}
