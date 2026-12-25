package com.abuhaiba.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.abuhaiba.player.audio.AudioPlayerManager
import com.abuhaiba.player.audio.AudioUiState
import com.abuhaiba.player.audio.LrcParser
import com.abuhaiba.player.data.AudioPlaylist
import com.abuhaiba.player.data.AudioTrackItem
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.PodcastEpisode
import com.abuhaiba.player.data.PodcastFeed
import com.abuhaiba.player.data.RadioStation
import com.abuhaiba.player.data.RepeatModeOption
import com.abuhaiba.player.ui.components.EmptyStateCard
import com.abuhaiba.player.ui.theme.CyanPrimary
import com.abuhaiba.player.ui.theme.VioletAccent

private enum class AudioTab(val labelAr: String) {
    TRACKS("الصوتيات"),
    PLAYLISTS("القوائم"),
    FAVS("المفضلة"),
    RADIO("راديو وبودكاست")
}

@Composable
fun AudioScreen(
    tracks: List<AudioTrackItem>,
    playlists: List<AudioPlaylist>,
    favorites: Set<String>,
    radioStations: List<RadioStation>,
    podcastFeeds: List<PodcastFeed>,
    podcastEpisodes: List<PodcastEpisode>,
    onPlayTrack: (AudioTrackItem, List<AudioTrackItem>) -> Unit,
    onPlayRadio: (RadioStation) -> Unit,
    onPlayPodcast: (PodcastEpisode) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onAddRadio: (String, String, String) -> Unit,
    onDeleteRadio: (String) -> Unit,
    onAddPodcastFeed: (String) -> Unit,
    onOpenPodcastFeed: (PodcastFeed) -> Unit
) {
    var tab by remember { mutableStateOf(AudioTab.TRACKS) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var trackForPlaylist by remember { mutableStateOf<AudioTrackItem?>(null) }
    var showAddRadio by remember { mutableStateOf(false) }
    var radioName by remember { mutableStateOf("") }
    var radioUrl by remember { mutableStateOf("") }
    var showAddPodcast by remember { mutableStateOf(false) }
    var podcastUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("الصوتيات والموسيقى", style = MaterialTheme.typography.headlineMedium)
                Text("${tracks.size} مقطع • Equalizer • كلمات LRC • راديو", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (tab == AudioTab.PLAYLISTS) {
                IconButton(onClick = { showCreatePlaylist = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "قائمة جديدة", tint = CyanPrimary)
                }
            } else if (tab == AudioTab.RADIO) {
                Row {
                    IconButton(onClick = { showAddRadio = true }) {
                        Icon(Icons.Rounded.Radio, contentDescription = "إضافة راديو", tint = CyanPrimary)
                    }
                    IconButton(onClick = { showAddPodcast = true }) {
                        Icon(Icons.Rounded.Podcasts, contentDescription = "إضافة بودكاست", tint = VioletAccent)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudioTab.entries.forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.labelAr) })
            }
        }

        when (tab) {
            AudioTab.TRACKS, AudioTab.FAVS -> {
                val list = if (tab == AudioTab.FAVS) tracks.filter { it.id in favorites } else tracks
                if (list.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.MusicNote,
                        title = "لا توجد مقاطع صوتية",
                        subtitle = "تأكد من منح إذن الوصول للصوتيات أو أضف محطات راديو من تبويب \"راديو وبودكاست\"."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(list, key = { it.id }) { item ->
                            val isFav = item.id in favorites
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onPlayTrack(item, list) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!item.albumArtUri.isNullOrBlank()) {
                                            AsyncImage(model = item.albumArtUri, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Icon(Icons.Rounded.MusicNote, null, tint = CyanPrimary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.artist} • ${FormatUtils.formatDuration(item.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    IconButton(onClick = { trackForPlaylist = item }) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "إضافة لقائمة")
                                    }
                                    IconButton(onClick = { onToggleFavorite(item.id) }) {
                                        Icon(
                                            if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = "مفضلة",
                                            tint = if (isFav) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AudioTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "لا توجد قوائم تشغيل",
                        subtitle = "أنشئ قوائم مخصصة لأغانيك أو بودكاستك المفضل.",
                        action = {
                            Button(onClick = { showCreatePlaylist = true }) { Text("إنشاء قائمة جديدة") }
                        }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            val plTracks = pl.trackIds.mapNotNull { tid -> tracks.firstOrNull { it.id == tid } }
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    plTracks.firstOrNull()?.let { onPlayTrack(it, plTracks) }
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LibraryMusic, null, tint = CyanPrimary, modifier = Modifier.size(34.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${plTracks.size} مقطع", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (plTracks.isNotEmpty()) {
                                        IconButton(onClick = { onPlayTrack(plTracks.first(), plTracks) }) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = CyanPrimary)
                                        }
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AudioTab.RADIO -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("محطات الراديو المباشر", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddRadio = true }) { Text("+ إضافة محطة") }
                        }
                    }
                    items(radioStations, key = { it.id }) { st ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onPlayRadio(st) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Radio, null, tint = CyanPrimary, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.name, style = MaterialTheme.typography.titleMedium)
                                    Text(st.category, style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                                }
                                IconButton(onClick = { onDeleteRadio(st.id) }) {
                                    Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("خلاصات البودكاست (RSS)", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddPodcast = true }) { Text("+ إضافة RSS") }
                        }
                    }
                    items(podcastFeeds, key = { it.id }) { feed ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPodcastFeed(feed) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Podcasts, null, tint = VioletAccent)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(feed.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (podcastEpisodes.isNotEmpty()) {
                        item { Text("أحدث الحلقات", style = MaterialTheme.typography.labelLarge, color = VioletAccent) }
                        items(podcastEpisodes, key = { it.id }) { ep ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onPlayPodcast(ep) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = VioletAccent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ep.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                        Text(ep.pubDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylist = false },
            title = { Text("إنشاء قائمة تشغيل") },
            text = { OutlinedTextField(value = newPlaylistName, onValueChange = { newPlaylistName = it }, label = { Text("الاسم") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onCreatePlaylist(newPlaylistName); newPlaylistName = ""; showCreatePlaylist = false }) { Text("إنشاء") }
            },
            dismissButton = { TextButton(onClick = { showCreatePlaylist = false }) { Text("إلغاء") } }
        )
    }

    trackForPlaylist?.let { tr ->
        AlertDialog(
            onDismissRequest = { trackForPlaylist = null },
            title = { Text("إضافة \"${tr.title}\" لقائمة") },
            text = {
                if (playlists.isEmpty()) Text("أنشئ قائمة أولاً من تبويب القوائم.")
                else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    playlists.forEach { pl ->
                        TextButton(onClick = { onAddTrackToPlaylist(pl.id, tr.id); trackForPlaylist = null }, modifier = Modifier.fillMaxWidth()) {
                            Text(pl.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { trackForPlaylist = null }) { Text("إغلاق") } }
        )
    }

    if (showAddRadio) {
        AlertDialog(
            onDismissRequest = { showAddRadio = false },
            title = { Text("إضافة محطة راديو") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = radioName, onValueChange = { radioName = it }, label = { Text("اسم المحطة") }, singleLine = true)
                    OutlinedTextField(value = radioUrl, onValueChange = { radioUrl = it }, label = { Text("رابط البث الصوتي") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onAddRadio(radioName, radioUrl, "راديو"); radioName = ""; radioUrl = ""; showAddRadio = false }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddRadio = false }) { Text("إلغاء") } }
        )
    }

    if (showAddPodcast) {
        AlertDialog(
            onDismissRequest = { showAddPodcast = false },
            title = { Text("إضافة بودكاست (RSS)") },
            text = { OutlinedTextField(value = podcastUrl, onValueChange = { podcastUrl = it }, label = { Text("رابط خلاصة RSS") }, singleLine = true) },
            confirmButton = {
                Button(onClick = { onAddPodcastFeed(podcastUrl); podcastUrl = ""; showAddPodcast = false }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddPodcast = false }) { Text("إلغاء") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingDialog(
    state: AudioUiState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onApplyEq: (EqualizerState) -> Unit,
    onSetSleepTimerMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onPickLrc: (Uri) -> Unit
) {
    val track = state.currentTrack ?: return
    var showEq by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }

    val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPickLrc(uri)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF020617))))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, null, tint = Color.White) }
                Text(if (track.isLiveStream) "بث مباشر" else "قيد التشغيل الآن", color = Color.White, fontWeight = FontWeight.Bold)
                IconButton(onClick = { showEq = true }) { Icon(Icons.Rounded.Equalizer, contentDescription = "Equalizer", tint = CyanPrimary) }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (showLyrics) {
                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White.copy(alpha = 0.06f)
                ) {
                    if (state.lyrics.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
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
                                    color = if (isCurrent) CyanPrimary else Color.White.copy(alpha = 0.55f),
                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Normal,
                                    style = if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF164E63), Color(0xFF4C1D95)))),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.albumArtUri.isNullOrBlank()) {
                        AsyncImage(model = track.albumArtUri, contentDescription = track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(96.dp))
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(track.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.7f))

            if (!track.isLiveStream && state.durationMs > 0L) {
                Spacer(modifier = Modifier.height(14.dp))
                Slider(
                    value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.toFloat()),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..state.durationMs.toFloat()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(FormatUtils.formatDuration(state.positionMs), color = Color.White.copy(alpha = 0.75f))
                    Text(FormatUtils.formatDuration(state.durationMs), color = Color.White.copy(alpha = 0.75f))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(Icons.Rounded.Shuffle, null, tint = if (state.shuffleEnabled) CyanPrimary else Color.White.copy(alpha = 0.6f))
                }
                IconButton(onClick = onPrev) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                Surface(
                    modifier = Modifier.size(68.dp).clip(CircleShape).clickable { onTogglePlayPause() },
                    color = CyanPrimary,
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
                        tint = if (state.repeatMode != RepeatModeOption.OFF) CyanPrimary else Color.White.copy(alpha = 0.6f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(Icons.Rounded.Lyrics, null, tint = if (showLyrics) CyanPrimary else Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("كلمات", color = Color.White)
                }
                TextButton(onClick = { showSleep = true }) {
                    Icon(Icons.Rounded.Timer, null, tint = if (state.sleepTimerRemainingSec > 0 || state.sleepAtEndOfTrack) CyanPrimary else Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (state.sleepTimerRemainingSec > 0) "${state.sleepTimerRemainingSec / 60}د" else "مؤقت نوم", color = Color.White)
                }
                TextButton(onClick = {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    val next = speeds[(speeds.indexOf(state.playbackSpeed) + 1) % speeds.size]
                    onSpeedChange(next)
                }) {
                    Text("${state.playbackSpeed}x", color = CyanPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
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
        AlertDialog(
            onDismissRequest = { showSleep = false },
            title = { Text("مؤقت النوم") },
            text = {
                Column {
                    listOf(0 to "إيقاف المؤقت", 15 to "بعد 15 دقيقة", 30 to "بعد 30 دقيقة", 45 to "بعد 45 دقيقة", 60 to "بعد 60 دقيقة").forEach { (mins, label) ->
                        TextButton(onClick = { onSetSleepTimerMinutes(mins); showSleep = false }, modifier = Modifier.fillMaxWidth()) { Text(label) }
                    }
                    TextButton(onClick = { onSetSleepEndOfTrack(); showSleep = false }, modifier = Modifier.fillMaxWidth()) { Text("عند نهاية المقطع الحالي") }
                }
            },
            confirmButton = { TextButton(onClick = { showSleep = false }) { Text("إغلاق") } }
        )
    }
}
