package com.abuhaiba.player.audio

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.abuhaiba.player.data.AudioTrackItem
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.data.LrcLine
import com.abuhaiba.player.data.RepeatModeOption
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

data class AudioUiState(
    val currentTrack: AudioTrackItem? = null,
    val queue: List<AudioTrackItem> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val lyrics: List<LrcLine> = emptyList(),
    val sleepTimerRemainingSec: Long = 0L,
    val sleepAtEndOfTrack: Boolean = false,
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
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            if (_state.value.sleepAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                                mc.pause()
                                _state.update { it.copy(sleepAtEndOfTrack = false, isPlaying = false) }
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
                                        lyrics = LrcParser.findSidecarLyrics(track.path)
                                    )
                                }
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
            // Session 0 attaches to the device media mix reliably across MediaController boundaries
            equalizer = Equalizer(0, 0).apply { enabled = _state.value.equalizer.enabled }
            bassBoost = BassBoost(0, 0).apply { enabled = _state.value.equalizer.enabled }
            @Suppress("DEPRECATION")
            virtualizer = Virtualizer(0, 0).apply { enabled = _state.value.equalizer.enabled }
            applyEqualizer(_state.value.equalizer)
        }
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
                lyrics = LrcParser.findSidecarLyrics(track.path)
            )
        }

        mc.setMediaItems(mediaItems, startIndex, 0L)
        mc.prepare()
        mc.play()
        startTicker()
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = ms) }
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
        controller?.setPlaybackSpeed(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun setCustomLyrics(lrcContent: String) {
        _state.update { it.copy(lyrics = LrcParser.parse(lrcContent)) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0L, sleepAtEndOfTrack = false) }
            return
        }
        _state.update { it.copy(sleepTimerRemainingSec = minutes * 60L, sleepAtEndOfTrack = false) }
        sleepJob = scope.launch {
            var remaining = minutes * 60L
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            controller?.pause()
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingSec = 0L) }
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepJob?.cancel()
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
        }
    }

    fun stop() {
        tickerJob?.cancel()
        controller?.stop()
        _state.update { it.copy(currentTrack = null, isPlaying = false, positionMs = 0L) }
    }

    fun release() {
        tickerJob?.cancel()
        sleepJob?.cancel()
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        controller?.release()
        controller = null
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (controller?.isPlaying == true) {
                val pos = controller?.currentPosition ?: 0L
                val dur = controller?.duration ?: 0L
                _state.update {
                    it.copy(
                        positionMs = pos.coerceAtLeast(0L),
                        durationMs = if (dur > 0L) dur else it.durationMs
                    )
                }
                delay(400L)
            }
        }
    }

    companion object {
        val EQ_PRESETS: List<Pair<String, List<Int>>> = listOf(
            "عادي" to listOf(0, 0, 0, 0, 0),
            "باس قوي" to listOf(700, 500, 0, 200, 400),
            "روك" to listOf(500, 200, -100, 300, 500),
            "بوب" to listOf(-100, 300, 500, 300, -100),
            "كلاسيك" to listOf(400, 200, 0, 200, 400),
            "صوت واضح" to listOf(-200, 100, 500, 500, 200)
        )
    }
}
