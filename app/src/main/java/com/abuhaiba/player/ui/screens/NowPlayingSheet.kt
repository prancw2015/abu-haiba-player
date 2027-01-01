package com.abuhaiba.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.abuhaiba.player.audio.AudioPlayerManager
import com.abuhaiba.player.audio.AudioUiState
import com.abuhaiba.player.audio.LrcParser
import com.abuhaiba.player.data.AppSettings
import com.abuhaiba.player.data.ArtistUtils
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.PlayerScreenStyle
import com.abuhaiba.player.data.RepeatModeOption
import com.abuhaiba.player.data.TrackBookmark
import com.abuhaiba.player.data.TrackLoop
import com.abuhaiba.player.data.VisualizerStyle
import com.abuhaiba.player.ui.components.AudioVisualizerView
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NowPlayingDialog(
    state: AudioUiState,
    settings: AppSettings,
    bookmarks: List<TrackBookmark>,
    loops: List<TrackLoop>,
    exportProgress: Float?,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    onCycleAudioBoost: () -> Unit = {},
    onSetReverb: (Boolean) -> Unit,
    onToggleSlowedReverb: () -> Unit,
    onApplyEq: (EqualizerState) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onPickLrc: (Uri) -> Unit,
    onSaveBookmark: (TrackBookmark) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onMarkLoopStart: (Long) -> Unit,
    onSaveLoop: (TrackLoop) -> Unit,
    onActivateLoop: (TrackLoop?) -> Unit,
    onDeleteLoop: (String) -> Unit,
    onExportClip: (startMs: Long, endMs: Long, speed: Float, pitch: Float, reverb: Boolean, name: String) -> Unit,
    onChangePlayerStyle: (PlayerScreenStyle) -> Unit,
    onChangeVisualizerStyle: (VisualizerStyle) -> Unit,
    onToggleHideAlbumArt: () -> Unit,
    onSelectArtist: (String) -> Unit,
    onOpenSoundPanel: () -> Unit = {},
    onOpenFloatingWindow: () -> Unit = {}
) {
    val track = state.currentTrack ?: return
    val trackBookmarks = remember(bookmarks, track.id) { bookmarks.filter { it.trackId == track.id } }
    val trackLoops = remember(loops, track.id) { loops.filter { it.trackId == track.id } }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    var showEq by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(settings.playerStyle == PlayerScreenStyle.LYRICS_FOCUS) }
    var showStylePicker by remember { mutableStateOf(false) }
    var showStudio by remember { mutableStateOf(false) }
    var bookmarkToEdit by remember { mutableStateOf<TrackBookmark?>(null) }
    var bookmarkLabelText by remember { mutableStateOf("") }
    var pendingLoopRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var loopLabelText by remember { mutableStateOf("") }
    var artistChooserList by remember { mutableStateOf<List<String>?>(null) }

    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickLrc(uri)
    }

    val bgGradient = when (settings.playerStyle) {
        PlayerScreenStyle.AURORA -> Brush.verticalGradient(
            listOf(primary.copy(alpha = 0.42f), secondary.copy(alpha = 0.25f), Color(0xFF030712))
        )
        PlayerScreenStyle.CINEMATIC -> Brush.verticalGradient(
            listOf(Color(0xFF0B1120), primary.copy(alpha = 0.22f), Color(0xFF020617))
        )
        PlayerScreenStyle.VINYL -> Brush.verticalGradient(
            listOf(Color(0xFF18181B), Color(0xFF09090B))
        )
        else -> Brush.verticalGradient(
            listOf(primary.copy(alpha = 0.22f), Color(0xFF0F172A), Color(0xFF020617))
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (track.isLiveStream) "بث مباشر" else settings.playerStyle.labelAr,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    val subtitleInfo = buildString {
                        if (state.estimatedBpm > 0) append("${state.estimatedBpm} BPM")
                        if (settings.dynamicColorEnabled) {
                            if (isNotEmpty()) append(" • ")
                            append("ألوان ديناميكية ✨")
                        }
                    }
                    if (subtitleInfo.isNotEmpty()) {
                        Text(subtitleInfo, color = primary, fontSize = 10.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleHideAlbumArt) {
                        Icon(
                            if (settings.hideAlbumArt) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "وضع الخصوصية",
                            tint = if (settings.hideAlbumArt) primary else Color.White.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = { showStylePicker = true }) {
                        Icon(Icons.Rounded.Palette, contentDescription = "ستايل المشغل", tint = Color.White)
                    }
                    IconButton(onClick = { onOpenSoundPanel() }) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = "لوحة الصوت", tint = primary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero area: Lyrics OR Style-specific Artwork
            if (showLyrics) {
                Surface(
                    modifier = Modifier.fillMaxWidth().height(270.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.25f))
                ) {
                    if (state.lyrics.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("لا توجد كلمات متزامنة (.lrc) لهذا المقطع", color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { lrcPicker.launch(arrayOf("*/*")) }) { Text("اختيار ملف LRC") }
                        }
                    } else {
                        val activeIdx = LrcParser.activeLineIndex(state.lyrics, state.positionMs)
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.lyrics.size) { i ->
                                val isCurrent = i == activeIdx
                                Text(
                                    text = state.lyrics[i].text,
                                    color = if (isCurrent) primary else Color.White.copy(alpha = 0.52f),
                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Normal,
                                    style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                PlayerStyleHeroArt(
                    style = settings.playerStyle,
                    albumArtUri = track.albumArtUri,
                    hideArt = settings.hideAlbumArt,
                    isPlaying = state.isPlaying,
                    primary = primary,
                    secondary = secondary
                )
            }

            if (settings.visualizerEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val styles = VisualizerStyle.entries
                            val next = styles[(styles.indexOf(settings.visualizerStyle) + 1) % styles.size]
                            onChangeVisualizerStyle(next)
                        }
                ) {
                    AudioVisualizerView(
                        levels = state.visualizerLevels,
                        style = settings.visualizerStyle,
                        primaryColor = primary,
                        secondaryColor = secondary,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Track Title + Multi-Artist + Star Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val artists = remember(track.artist) { ArtistUtils.splitArtists(track.artist) }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (artists.size > 1) {
                                    artistChooserList = artists
                                } else {
                                    onSelectArtist(artists.first())
                                    onDismiss()
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Person, null, tint = primary, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (artists.size > 1) "${track.artist} (${artists.size} فنانين)" else track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Starred Moment button: tap = quick star, long-press = star with name
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                val bm = TrackBookmark(
                                    id = UUID.randomUUID().toString(),
                                    trackId = track.id,
                                    positionMs = state.positionMs,
                                    label = FormatUtils.formatDuration(state.positionMs)
                                )
                                onSaveBookmark(bm)
                            },
                            onLongClick = {
                                val bm = TrackBookmark(
                                    id = UUID.randomUUID().toString(),
                                    trackId = track.id,
                                    positionMs = state.positionMs,
                                    label = ""
                                )
                                bookmarkLabelText = ""
                                bookmarkToEdit = bm
                            }
                        )
                        .padding(6.dp),
                    color = primary.copy(alpha = 0.16f),
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = if (trackBookmarks.isNotEmpty()) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "نجمة (اضغط مطولاً للتسمية)",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.padding(8.dp).size(24.dp)
                    )
                }
            }

            // Seekbar
            if (!track.isLiveStream && state.durationMs > 0L) {
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat()),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..state.durationMs.toFloat()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(FormatUtils.formatDuration(state.positionMs), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                    Text(FormatUtils.formatDuration(state.durationMs), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                }
            }

            // Saved Starred Moments row (1 tap = jump, long press = rename/delete)
            if (trackBookmarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⭐ اللحظات:", color = Color(0xFFFACC15), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    trackBookmarks.forEach { bm ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onSeek(bm.positionMs) },
                                    onLongClick = {
                                        bookmarkLabelText = bm.label
                                        bookmarkToEdit = bm
                                    }
                                ),
                            color = Color(0xFFFACC15).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "${bm.label.ifBlank { "نجمة" }} (${FormatUtils.formatDuration(bm.positionMs)})",
                                color = Color(0xFFFEF08A),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // A-B Loop Controls & Saved Loops
            if (!track.isLiveStream && state.durationMs > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tempA = state.tempLoopStartMs
                    val activeLoop = state.activeLoop
                    FilterChip(
                        selected = tempA != null,
                        onClick = {
                            if (tempA == null) {
                                onMarkLoopStart(state.positionMs)
                            } else {
                                val start = minOf(tempA, state.positionMs)
                                val end = maxOf(tempA, state.positionMs)
                                if (end - start >= 500L) {
                                    loopLabelText = "مقطع ${trackLoops.size + 1}"
                                    pendingLoopRange = start to end
                                }
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Loop, null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (tempA == null) "تحديد A-B" else "حفظ B (${FormatUtils.formatDuration(tempA)})",
                                fontSize = 11.sp
                            )
                        }
                    )
                    if (activeLoop != null) {
                        FilterChip(
                            selected = true,
                            onClick = { onActivateLoop(null) },
                            label = { Text("إيقاف: ${activeLoop.label}", fontSize = 11.sp) }
                        )
                    }
                    trackLoops.forEach { lp ->
                        val isActive = activeLoop?.id == lp.id
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = { onActivateLoop(if (isActive) null else lp) },
                                    onLongClick = { onDeleteLoop(lp.id) }
                                ),
                            color = if (isActive) primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, if (isActive) primary else Color.White.copy(alpha = 0.22f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "🔁 ${lp.label} (${FormatUtils.formatDuration(lp.startMs)}-${FormatUtils.formatDuration(lp.endMs)})",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Playback controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, null, tint = if (state.shuffleEnabled) primary else Color.White.copy(alpha = 0.6f))
                }
                IconButton(onClick = onPrev) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                Surface(
                    modifier = Modifier.size(66.dp).clip(CircleShape).clickable { onTogglePlayPause() },
                    color = primary,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color(0xFF042F2E), modifier = Modifier.size(38.dp))
                    }
                }
                IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        if (state.repeatMode == RepeatModeOption.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        null,
                        tint = if (state.repeatMode != RepeatModeOption.OFF) primary else Color.White.copy(alpha = 0.6f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom action tools
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(Icons.Rounded.Lyrics, null, tint = if (showLyrics) primary else Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("كلمات", color = Color.White, fontSize = 12.sp)
                }
                TextButton(onClick = { showSleep = true }) {
                    Icon(Icons.Rounded.Timer, null, tint = if (state.sleepTimerRemainingSec > 0 || state.sleepAtEndOfTrack) primary else Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.sleepTimerRemainingSec > 0) "${state.sleepTimerRemainingSec / 60}د" else "نوم", color = Color.White, fontSize = 12.sp)
                }
                TextButton(onClick = onCycleAudioBoost) {
                    val active = state.audioBoostPercent > 100
                    Icon(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "تعزيز الصوت",
                        tint = if (active) primary else Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "تعزيز ${state.audioBoostPercent}%",
                        color = if (active) primary else Color.White,
                        fontSize = 12.sp
                    )
                }
                TextButton(onClick = onToggleSlowedReverb) {
                    val isSlowed = state.playbackSpeed < 0.95f && state.reverbEnabled
                    Icon(Icons.Rounded.AutoAwesome, null, tint = if (isSlowed) primary else Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Slowed+Reverb", color = if (isSlowed) primary else Color.White, fontSize = 12.sp)
                }
                if (!track.isLiveStream) {
                    TextButton(onClick = { showStudio = true }) {
                        Icon(Icons.Rounded.ContentCut, null, tint = secondary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("قص وتعديل", color = Color.White, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = {
                    val styles = VisualizerStyle.entries
                    val next = styles[(styles.indexOf(settings.visualizerStyle) + 1) % styles.size]
                    onChangeVisualizerStyle(next)
                }) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(settings.visualizerStyle.labelAr, color = Color.White, fontSize = 12.sp)
                }
                TextButton(onClick = onOpenSoundPanel) {
                    Icon(Icons.Rounded.Equalizer, null, tint = primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("لوحة الصوت", color = Color.White, fontSize = 12.sp)
                }
                TextButton(onClick = {
                    onDismiss()
                    onOpenFloatingWindow()
                }) {
                    Text("نافذة التشغيل", color = primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Bookmark Rename / Delete Dialog
    bookmarkToEdit?.let { bm ->
        AlertDialog(
            onDismissRequest = { bookmarkToEdit = null },
            title = { Text("تسمية اللحظة المميزة ⭐") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الوقت: ${FormatUtils.formatDuration(bm.positionMs)}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = bookmarkLabelText,
                        onValueChange = { bookmarkLabelText = it },
                        label = { Text("الاسم (مثلاً: الكورس، الصولو)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveBookmark(bm.copy(label = bookmarkLabelText.ifBlank { FormatUtils.formatDuration(bm.positionMs) }))
                    bookmarkToEdit = null
                }) { Text("حفظ") }
            },
            dismissButton = {
                Row {
                    if (trackBookmarks.any { it.id == bm.id }) {
                        TextButton(onClick = { onDeleteBookmark(bm.id); bookmarkToEdit = null }) {
                            Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                            Text("حذف", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { bookmarkToEdit = null }) { Text("إلغاء") }
                }
            }
        )
    }

    // Save Named A-B Loop Dialog
    pendingLoopRange?.let { (sMs, eMs) ->
        AlertDialog(
            onDismissRequest = { pendingLoopRange = null },
            title = { Text("حفظ مقطع للتكرار 🔁") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("من ${FormatUtils.formatDuration(sMs)} إلى ${FormatUtils.formatDuration(eMs)}")
                    OutlinedTextField(
                        value = loopLabelText,
                        onValueChange = { loopLabelText = it },
                        label = { Text("اسم المقطع (لتمييزه عن غيره)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val loop = TrackLoop(
                        id = UUID.randomUUID().toString(),
                        trackId = track.id,
                        startMs = sMs,
                        endMs = eMs,
                        label = loopLabelText.ifBlank { "مقطع" }
                    )
                    onSaveLoop(loop)
                    onActivateLoop(loop)
                    pendingLoopRange = null
                }) { Text("حفظ وتفعيل") }
            },
            dismissButton = { TextButton(onClick = { pendingLoopRange = null }) { Text("إلغاء") } }
        )
    }

    // Cut & Slowed+Reverb Export Studio Dialog
    if (showStudio) {
        val totalDur = state.durationMs.coerceAtLeast(1000L)
        val initialStart = state.activeLoop?.startMs ?: 0L
        val initialEnd = state.activeLoop?.endMs ?: totalDur
        var startMs by remember { mutableLongStateOf(initialStart) }
        var endMs by remember { mutableLongStateOf(initialEnd) }
        var speed by remember { mutableFloatStateOf(state.playbackSpeed) }
        var pitch by remember { mutableFloatStateOf(state.playbackPitch) }
        var reverb by remember { mutableStateOf(state.reverbEnabled) }
        var outName by remember {
            mutableStateOf("${track.title}_edited")
        }

        AlertDialog(
            onDismissRequest = { if (exportProgress == null) showStudio = false },
            title = { Text("استوديو القص و Slowed + Reverb") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            startMs = 0L; endMs = totalDur
                        }) { Text("الأغنية كاملة", fontSize = 11.sp) }
                        state.activeLoop?.let { lp ->
                            OutlinedButton(onClick = {
                                startMs = lp.startMs; endMs = lp.endMs
                            }) { Text("مقطع: ${lp.label}", fontSize = 11.sp) }
                        }
                    }

                    Text("البداية: ${FormatUtils.formatDuration(startMs)} — النهاية: ${FormatUtils.formatDuration(endMs)}", fontSize = 12.sp)
                    Slider(
                        value = startMs.toFloat(),
                        onValueChange = { startMs = it.toLong().coerceAtMost(endMs - 500L) },
                        valueRange = 0f..totalDur.toFloat()
                    )
                    Slider(
                        value = endMs.toFloat(),
                        onValueChange = { endMs = it.toLong().coerceAtLeast(startMs + 500L) },
                        valueRange = 0f..totalDur.toFloat()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = speed in 0.80f..0.90f && reverb,
                            onClick = { speed = 0.85f; pitch = 0.88f; reverb = true; outName = "${track.title}_Slowed_Reverb" },
                            label = { Text("Slowed + Reverb", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = speed > 1.15f && pitch > 1.1f,
                            onClick = { speed = 1.25f; pitch = 1.20f; reverb = false; outName = "${track.title}_Nightcore" },
                            label = { Text("Nightcore", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = speed == 1.0f && pitch == 1.0f && !reverb,
                            onClick = { speed = 1.0f; pitch = 1.0f; reverb = false; outName = "${track.title}_clip" },
                            label = { Text("عادي", fontSize = 11.sp) }
                        )
                    }

                    Text("السرعة (Speed): ${"%.2fx".format(speed)}", fontSize = 12.sp)
                    Slider(value = speed, onValueChange = { speed = (it * 20).roundToInt() / 20f }, valueRange = 0.5f..1.8f)

                    Text("الطبقة / الباتش (Pitch): ${"%.2fx".format(pitch)}", fontSize = 12.sp)
                    Slider(value = pitch, onValueChange = { pitch = (it * 20).roundToInt() / 20f }, valueRange = 0.5f..1.8f)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("إضافة صدى (Reverb)")
                        Switch(checked = reverb, onCheckedChange = { reverb = it })
                    }

                    OutlinedTextField(
                        value = outName,
                        onValueChange = { outName = it },
                        label = { Text("اسم الملف المستقل") },
                        singleLine = true
                    )

                    if (exportProgress != null) {
                        LinearProgressIndicator(progress = { exportProgress }, modifier = Modifier.fillMaxWidth())
                        Text("جاري المعالجة والحفظ: ${(exportProgress * 100).toInt()}%", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = exportProgress == null,
                    onClick = {
                        onExportClip(startMs, endMs, speed, pitch, reverb, outName)
                    }
                ) { Text("قص وحفظ (.m4a)") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onSetSpeedAndPitch(speed, pitch)
                        onSetReverb(reverb)
                    }) { Text("معاينة الآن") }
                    TextButton(enabled = exportProgress == null, onClick = { showStudio = false }) { Text("إغلاق") }
                }
            }
        )
    }

    // Player Style Picker Dialog
    if (showStylePicker) {
        AlertDialog(
            onDismissRequest = { showStylePicker = false },
            title = { Text("ستايل شاشة التشغيل") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerScreenStyle.entries.forEach { st ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onChangePlayerStyle(st)
                                showLyrics = (st == PlayerScreenStyle.LYRICS_FOCUS)
                                showStylePicker = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (settings.playerStyle == st) primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (settings.playerStyle == st) BorderStroke(1.5.dp, primary) else null
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(st.labelAr, fontWeight = FontWeight.Bold)
                                Text(st.descAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStylePicker = false }) { Text("إغلاق") } }
        )
    }

    // Multi-Artist Chooser Dialog
    artistChooserList?.let { artists ->
        AlertDialog(
            onDismissRequest = { artistChooserList = null },
            title = { Text("اختر الفنان") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    artists.forEach { artist ->
                        OutlinedButton(
                            onClick = {
                                artistChooserList = null
                                onSelectArtist(artist)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Person, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(artist)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { artistChooserList = null }) { Text("إلغاء") } }
        )
    }

    if (showEq) {
        var eq by remember { mutableStateOf(state.equalizer) }
        AlertDialog(
            onDismissRequest = { showEq = false },
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("مُعادل الصوت (Equalizer)")
                    Switch(checked = eq.enabled, onCheckedChange = { eq = eq.copy(enabled = it); onApplyEq(eq) })
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AudioPlayerManager.EQ_PRESETS.forEach { (name, levels) ->
                            FilterChip(
                                selected = eq.presetName == name,
                                onClick = { eq = eq.copy(presetName = name, bandLevels = levels, enabled = true); onApplyEq(eq) },
                                label = { Text(name) }
                            )
                        }
                    }
                    val freqLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                    freqLabels.forEachIndexed { idx, label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, modifier = Modifier.width(52.dp), style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = eq.bandLevels.getOrElse(idx) { 0 }.toFloat(),
                                onValueChange = { v ->
                                    val updated = eq.bandLevels.toMutableList()
                                    while (updated.size < 5) updated.add(0)
                                    updated[idx] = v.toInt()
                                    eq = eq.copy(bandLevels = updated, presetName = "مخصص", enabled = true)
                                    onApplyEq(eq)
                                },
                                valueRange = -1500f..1500f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Text("تعزيز الباس (Bass Boost): ${eq.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = eq.bassBoostStrength.toFloat(),
                        onValueChange = { eq = eq.copy(bassBoostStrength = it.toInt(), enabled = true); onApplyEq(eq) },
                        valueRange = 0f..1000f
                    )
                    Text("تأثير ثلاثي الأبعاد (Virtualizer): ${eq.virtualizerStrength / 10}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = eq.virtualizerStrength.toFloat(),
                        onValueChange = { eq = eq.copy(virtualizerStrength = it.toInt(), enabled = true); onApplyEq(eq) },
                        valueRange = 0f..1000f
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showEq = false }) { Text("تم") } }
        )
    }

    if (showSleep) {
        var customMins by remember { mutableIntStateOf(20) }
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text("مؤقت النوم ⏰") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0 to "إيقاف المؤقت", 15 to "بعد 15 دقيقة", 30 to "بعد 30 دقيقة", 45 to "بعد 45 دقيقة", 60 to "بعد 60 دقيقة").forEach { (mins, label) ->
                        TextButton(onClick = { onSetSleepTimerMinutes(mins); showSleep = false }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    }
                    TextButton(onClick = { onSetSleepEndOfTrack(); showSleep = false }, modifier = Modifier.fillMaxWidth()) { Text("عند نهاية المقطع الحالي") }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("مؤقت مخصص: $customMins دقيقة", fontSize = 12.sp)
                    Slider(value = customMins.toFloat(), onValueChange = { customMins = it.toInt().coerceIn(5, 180) }, valueRange = 5f..180f)
                    Button(onClick = { onSetSleepTimerMinutes(customMins); showSleep = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل $customMins دقيقة")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSleep = false }) { Text("إغلاق") } }
        )
    }
}

@Composable
private fun PlayerStyleHeroArt(
    style: PlayerScreenStyle,
    albumArtUri: String?,
    hideArt: Boolean,
    isPlaying: Boolean,
    primary: Color,
    secondary: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )
    val effectiveAngle = if (isPlaying && style == PlayerScreenStyle.VINYL) spinAngle else 0f

    val boxSize = when (style) {
        PlayerScreenStyle.CINEMATIC -> 265.dp
        PlayerScreenStyle.VINYL -> 240.dp
        PlayerScreenStyle.AURORA -> 215.dp
        else -> 235.dp
    }
    val shape = when (style) {
        PlayerScreenStyle.VINYL, PlayerScreenStyle.AURORA -> CircleShape
        PlayerScreenStyle.CINEMATIC -> RoundedCornerShape(32.dp)
        else -> RoundedCornerShape(26.dp)
    }

    Box(
        modifier = Modifier
            .size(boxSize)
            .rotate(effectiveAngle)
            .clip(shape)
            .background(Brush.linearGradient(listOf(primary.copy(alpha = 0.45f), secondary.copy(alpha = 0.45f)))),
        contentAlignment = Alignment.Center
    ) {
        if (hideArt) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.VisibilityOff, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text("وضع الخصوصية", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        } else if (!albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (style == PlayerScreenStyle.VINYL) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF09090B).copy(alpha = 0.9f))
                )
            }
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(86.dp))
        }
    }
}
