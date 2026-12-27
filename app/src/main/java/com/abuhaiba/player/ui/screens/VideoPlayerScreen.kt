package com.abuhaiba.player.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.TypedValue
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.abuhaiba.player.data.AspectMode
import com.abuhaiba.player.data.DlnaDevice
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.PlaybackRequest
import com.abuhaiba.player.player.ExoPlayerFactory
import com.abuhaiba.player.ui.theme.CyanPrimary
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: PlaybackRequest,
    defaultSpeed: Float,
    subtitleFontSizeSp: Float,
    dlnaDevices: List<DlnaDevice>,
    onScanDlna: () -> Unit,
    onCastDlna: (DlnaDevice, String, String) -> Unit,
    onEnterPip: () -> Unit,
    onSaveProgress: (Long, Long) -> Unit,
    onSwitchQueue: (Int) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val screenWidthPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        LocalConfiguration.current.screenWidthDp.dp.toPx()
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(defaultSpeed) }
    var aspectMode by remember { mutableStateOf(AspectMode.FIT) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var gestureOverlayText by remember { mutableStateOf<String?>(null) }
    var gestureIsVolume by remember { mutableStateOf(false) }
    var gestureIsBrightness by remember { mutableStateOf(false) }
    var currentTracks by remember { mutableStateOf<Tracks?>(null) }
    var externalSubUri by remember { mutableStateOf<Uri?>(null) }

    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var videoNaturalRatio by remember { mutableFloatStateOf(0f) }
    var audioBoostPercent by remember { mutableIntStateOf(100) }
    var loudnessEnhancer by remember(request.key, request.uriString) { mutableStateOf<LoudnessEnhancer?>(null) }

    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.5f
        )
    }

    val exoPlayer = remember(request.key, request.uriString) {
        ExoPlayerFactory.create(context, request.userAgent, request.referer, request.isLive)
    }

    val subPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            externalSubUri = uri
            val curPos = exoPlayer.currentPosition
            val item = ExoPlayerFactory.buildMediaItem(request.uriString, request.title, uri)
            exoPlayer.setMediaItem(item, curPos)
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorText = null
                    val sessionId = exoPlayer.audioSessionId
                    if (sessionId > 0 && loudnessEnhancer == null) {
                        runCatching {
                            loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                                val gainMb = when (audioBoostPercent) {
                                    150 -> 400
                                    200 -> 900
                                    else -> 0
                                }
                                setTargetGain(gainMb)
                                enabled = gainMb > 0
                            }
                        }
                    }
                } else if (state == Player.STATE_ENDED) {
                    isPlaying = false
                    controlsVisible = true
                    positionMs = durationMs
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    runCatching {
                        loudnessEnhancer?.release()
                        loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                            val gainMb = when (audioBoostPercent) {
                                150 -> 400
                                200 -> 900
                                else -> 0
                            }
                            setTargetGain(gainMb)
                            enabled = gainMb > 0
                        }
                    }
                }
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoNaturalRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                isBuffering = false
                errorText = "تعذر تشغيل الميديا: ${error.localizedMessage ?: "رابط غير صالح أو صيغة غير مدعومة"}"
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.setMediaItem(
            ExoPlayerFactory.buildMediaItem(request.uriString, request.title, externalSubUri)
        )
        exoPlayer.playbackParameters = androidx.media3.common.PlaybackParameters(speed)
        if (request.startPositionMs > 0L) {
            exoPlayer.seekTo(request.startPositionMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
        onClose()
    }

    // Progress & periodic resume saving
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            tick++
            if (tick % 10 == 0 && !request.isLive) {
                onSaveProgress(positionMs, durationMs)
            }
            delay(500L)
        }
    }

    // Auto-hide controls & gesture pill
    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(4500L)
            controlsVisible = false
        }
    }
    LaunchedEffect(gestureOverlayText) {
        if (gestureOverlayText != null) {
            delay(900L)
            gestureOverlayText = null
            gestureIsVolume = false
            gestureIsBrightness = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    player = exoPlayer
                    subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, subtitleFontSizeSp)
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.parseColor("#88000000"),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            android.graphics.Color.BLACK,
                            null
                        )
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
                val frame = view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
                when (aspectMode) {
                    AspectMode.FIT -> {
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        if (videoNaturalRatio > 0f) frame?.setAspectRatio(videoNaturalRatio)
                    }
                    AspectMode.FILL -> {
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
                        if (videoNaturalRatio > 0f) frame?.setAspectRatio(videoNaturalRatio)
                    }
                    AspectMode.ZOOM -> {
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        if (videoNaturalRatio > 0f) frame?.setAspectRatio(videoNaturalRatio)
                    }
                    AspectMode.RATIO_16_9 -> {
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        frame?.setAspectRatio(16f / 9f)
                    }
                    AspectMode.RATIO_4_3 -> {
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        frame?.setAspectRatio(4f / 3f)
                    }
                }
                view.requestLayout()
            }
        )

        // Touch Gesture Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            val isLeft = offset.x < screenWidthPx / 2f
                            if (isLeft) {
                                val next = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
                                exoPlayer.seekTo(next)
                                gestureOverlayText = "+10ث"
                            } else {
                                val next = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(next)
                                gestureOverlayText = "-10ث"
                            }
                        }
                    )
                }
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    var dragStartX = 0f
                    var totalDx = 0f
                    detectDragGestures(
                        onDragStart = { start ->
                            dragStartX = start.x
                            totalDx = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y) * 1.4f && !request.isLive) {
                                totalDx += dragAmount.x
                                val deltaSec = (totalDx / 14f).toLong()
                                val target = (exoPlayer.currentPosition + deltaSec * 1000L).coerceIn(0L, durationMs.coerceAtLeast(0L))
                                exoPlayer.seekTo(target)
                                gestureIsVolume = false
                                gestureIsBrightness = false
                                gestureOverlayText = "${if (deltaSec >= 0) "+" else ""}${deltaSec}ث • ${FormatUtils.formatDuration(target)}"
                            } else {
                                val delta = -dragAmount.y / 450f
                                if (dragStartX < screenWidthPx / 2f) {
                                    // Right side in RTL = Brightness or left side = Brightness
                                    val newB = (brightness + delta).coerceIn(0.05f, 1f)
                                    brightness = newB
                                    activity?.window?.attributes = activity?.window?.attributes?.apply {
                                        screenBrightness = newB
                                    } ?: WindowManager.LayoutParams()
                                    gestureIsBrightness = true
                                    gestureIsVolume = false
                                    gestureOverlayText = "السطوع ${(newB * 100).toInt()}%"
                                } else {
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val nextVol = (curVol + if (delta > 0) 1 else -1).coerceIn(0, maxVolume)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                    gestureIsVolume = true
                                    gestureIsBrightness = false
                                    gestureOverlayText = "الصوت ${(nextVol * 100 / maxVolume)}%"
                                }
                            }
                        }
                    )
                }
        )

        if (isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = CyanPrimary
            )
        }

        // Gesture Feedback Pill
        gestureOverlayText?.let { label ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (gestureIsVolume) Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = CyanPrimary)
                    if (gestureIsBrightness) Icon(Icons.Rounded.BrightnessHigh, null, tint = Color(0xFFFBBF24))
                    Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }

        // Error Banner
        errorText?.let { err ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xDD1F2937)
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(err, color = Color(0xFFFDA4AF), fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = onClose) { Text("رجوع", color = Color.White) }
                }
            }
        }

        // Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "فتح القفل", tint = CyanPrimary)
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                            onClose()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                        }
                        Text(
                            text = request.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (request.isLive) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE11D48)) {
                                Text("مباشر", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        IconButton(onClick = {
                            onScanDlna()
                            showCastDialog = true
                        }) {
                            Icon(Icons.Rounded.Cast, contentDescription = "بث على الشاشة", tint = Color.White)
                        }
                        IconButton(onClick = { showAudioDialog = true }) {
                            Icon(Icons.Rounded.Audiotrack, contentDescription = "مسار الصوت", tint = Color.White)
                        }
                        IconButton(onClick = { showSubDialog = true }) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = "الترجمة", tint = Color.White)
                        }
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "صورة داخل صورة", tint = Color.White)
                        }
                    }

                    // Center Transport
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (request.queue.size > 1 && request.queueIndex > 0) {
                            IconButton(onClick = { onSwitchQueue(request.queueIndex - 1) }) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "السابق", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        if (!request.isLive) {
                            IconButton(onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            }) {
                                Icon(Icons.Rounded.FastRewind, contentDescription = "-10ث", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                    } else {
                                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                            exoPlayer.seekTo(0L)
                                        }
                                        exoPlayer.play()
                                    }
                                },
                            color = CyanPrimary.copy(alpha = 0.9f),
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "تشغيل/إيقاف",
                                    tint = Color(0xFF042F2E),
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        if (!request.isLive) {
                            IconButton(onClick = {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                            }) {
                                Icon(Icons.Rounded.FastForward, contentDescription = "+10ث", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        if (request.queue.size > 1 && request.queueIndex < request.queue.lastIndex) {
                            IconButton(onClick = { onSwitchQueue(request.queueIndex + 1) }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "التالي", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    }

                    // Bottom Bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        if (!request.isLive && durationMs > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(FormatUtils.formatDuration(positionMs), color = Color.White, fontSize = 12.sp)
                                Slider(
                                    value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                    onValueChange = { exoPlayer.seekTo(it.toLong()); positionMs = it.toLong() },
                                    valueRange = 0f..durationMs.toFloat(),
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    colors = SliderDefaults.colors(thumbColor = CyanPrimary, activeTrackColor = CyanPrimary)
                                )
                                Text(FormatUtils.formatDuration(durationMs), color = Color.White, fontSize = 12.sp)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "قفل الشاشة", tint = Color.White)
                            }
                            TextButton(onClick = { showSpeedDialog = true }) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("${speed}x", color = Color.White)
                            }
                            TextButton(onClick = {
                                val next = when (audioBoostPercent) {
                                    100 -> 150
                                    150 -> 200
                                    else -> 100
                                }
                                audioBoostPercent = next
                                val gainMb = when (next) {
                                    150 -> 400
                                    200 -> 900
                                    else -> 0
                                }
                                runCatching {
                                    if (loudnessEnhancer == null && exoPlayer.audioSessionId > 0) {
                                        loudnessEnhancer = LoudnessEnhancer(exoPlayer.audioSessionId)
                                    }
                                    loudnessEnhancer?.setTargetGain(gainMb)
                                    loudnessEnhancer?.enabled = gainMb > 0
                                }
                            }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "تعزيز الصوت",
                                    tint = if (audioBoostPercent > 100) CyanPrimary else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "تعزيز ${audioBoostPercent}%",
                                    color = if (audioBoostPercent > 100) CyanPrimary else Color.White
                                )
                            }
                            TextButton(onClick = {
                                val next = AspectMode.entries[(AspectMode.entries.indexOf(aspectMode) + 1) % AspectMode.entries.size]
                                aspectMode = next
                            }) {
                                Icon(Icons.Rounded.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(aspectMode.labelAr, color = Color.White)
                            }
                            IconButton(onClick = {
                                isLandscape = !isLandscape
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                            }) {
                                Icon(Icons.Rounded.ScreenRotation, contentDescription = "تدوير الشاشة", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Speed Dialog
    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("سرعة التشغيل") },
            text = {
                Column {
                    speeds.forEach { s ->
                        TextButton(
                            onClick = {
                                speed = s
                                exoPlayer.setPlaybackSpeed(s)
                                showSpeedDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${s}x${if (s == speed) " ✓" else ""}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("إغلاق") } }
        )
    }

    // Audio Track Dialog
    if (showAudioDialog) {
        val audioGroups = currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO }.orEmpty()
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text("مسارات الصوت") },
            text = {
                if (audioGroups.isEmpty()) {
                    Text("مسار صوت افتراضي واحد")
                } else {
                    Column {
                        audioGroups.forEachIndexed { idx, group ->
                            val lang = group.getTrackFormat(0).language ?: "مسار ${idx + 1}"
                            TextButton(
                                onClick = {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                        .build()
                                    showAudioDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("$lang${if (group.isSelected) " ✓" else ""}")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAudioDialog = false }) { Text("إغلاق") } }
        )
    }

    // Subtitle Dialog + External SRT/VTT/ASS Loader
    if (showSubDialog) {
        val subGroups = currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_TEXT }.orEmpty()
        AlertDialog(
            onDismissRequest = { showSubDialog = false },
            title = { Text("الترجمة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        subPicker.launch(arrayOf("*/*"))
                        showSubDialog = false
                    }) {
                        Text("تحميل ملف ترجمة خارجي (SRT / VTT / ASS)")
                    }
                    TextButton(onClick = {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .build()
                        showSubDialog = false
                    }) {
                        Text("إيقاف الترجمة")
                    }
                    subGroups.forEachIndexed { idx, group ->
                        val lang = group.getTrackFormat(0).language ?: "ترجمة ${idx + 1}"
                        TextButton(onClick = {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                .build()
                            showSubDialog = false
                        }) {
                            Text("$lang${if (group.isSelected) " ✓" else ""}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSubDialog = false }) { Text("إغلاق") } }
        )
    }

    // Cast / DLNA Dialog
    if (showCastDialog) {
        AlertDialog(
            onDismissRequest = { showCastDialog = false },
            title = { Text("البث على الشاشة الذكية (DLNA)") },
            text = {
                if (dlnaDevices.isEmpty()) {
                    Text("جاري البحث عن الشاشات المتصلة بنفس شبكة Wi-Fi...\n(ملاحظة: يعمل البث المباشر DLNA مع روابط HTTP/IPTV)")
                } else {
                    Column {
                        dlnaDevices.forEach { dev ->
                            TextButton(
                                onClick = {
                                    onCastDlna(dev, request.uriString, request.title)
                                    showCastDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(dev.name)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCastDialog = false }) { Text("إغلاق") } }
        )
    }
}
