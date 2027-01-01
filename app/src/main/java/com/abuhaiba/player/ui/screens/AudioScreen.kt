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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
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

import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.OutlinedButton
import com.abuhaiba.player.data.ArtistUtils

private enum class AudioTab(val labelAr: String) {
    TRACKS("الصوتيات"),
    ARTISTS("الفنانين"),
    PLAYLISTS("القوائم"),
    FAVS("المفضلة"),
    HIDDEN("المخفية"),
    RADIO("راديو وبودكاست")
}

@Composable
fun AudioScreen(
    tracks: List<AudioTrackItem>,
    playlists: List<AudioPlaylist>,
    favorites: Set<String>,
    hiddenIds: Set<String>,
    hiddenFolders: Set<String>,
    hideAlbumArt: Boolean,
    selectedArtistFilter: String?,
    onClearArtistFilter: () -> Unit,
    radioStations: List<RadioStation>,
    podcastFeeds: List<PodcastFeed>,
    podcastEpisodes: List<PodcastEpisode>,
    onPlayTrack: (AudioTrackItem, List<AudioTrackItem>) -> Unit,
    onPlayRadio: (RadioStation) -> Unit,
    onPlayPodcast: (PodcastEpisode) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHideTrack: (String) -> Unit,
    onToggleHideFolder: (String) -> Unit,
    onToggleHideAlbumArt: () -> Unit,
    onOpenSoundPanel: () -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, String) -> Unit,
    onAddRadio: (String, String, String) -> Unit,
    onDeleteRadio: (String) -> Unit,
    onAddPodcastFeed: (String) -> Unit,
    onOpenPodcastFeed: (PodcastFeed) -> Unit,
    onOpenFolderManager: () -> Unit = {},
    hasHiddenPin: Boolean = false,
    biometricEnabled: Boolean = true,
    onSetHiddenPin: (String?) -> Unit = {},
    onVerifyHiddenPin: (String) -> Boolean = { true }
) {
    var tab by remember { mutableStateOf(AudioTab.TRACKS) }
    var isHiddenUnlocked by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var unlockPinInput by remember { mutableStateOf("") }
    var unlockPinError by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeArtist by remember(selectedArtistFilter) { mutableStateOf(selectedArtistFilter) }
    var artistChooser by remember { mutableStateOf<List<String>?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var trackForPlaylist by remember { mutableStateOf<AudioTrackItem?>(null) }
    var showAddRadio by remember { mutableStateOf(false) }
    var radioName by remember { mutableStateOf("") }
    var radioUrl by remember { mutableStateOf("") }
    var showAddPodcast by remember { mutableStateOf(false) }
    var podcastUrl by remember { mutableStateOf("") }

    val visibleTracks = remember(tracks, hiddenIds, hiddenFolders) {
        tracks.filter { it.id !in hiddenIds && it.folderName !in hiddenFolders }
    }
    val hiddenTracks = remember(tracks, hiddenIds, hiddenFolders) {
        tracks.filter { it.id in hiddenIds || it.folderName in hiddenFolders }
    }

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
                Text(
                    "${visibleTracks.size} مقطع • ${hiddenTracks.size} مخفي • Equalizer & LRC",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenSoundPanel) {
                    Icon(Icons.Rounded.Equalizer, contentDescription = "لوحة الصوت", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onOpenFolderManager) {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = "إدارة المجلدات",
                        tint = if (hiddenFolders.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleHideAlbumArt) {
                    Icon(
                        if (hideAlbumArt) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "إخفاء صورة الأغنية",
                        tint = if (hideAlbumArt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (tab == AudioTab.PLAYLISTS) {
                    IconButton(onClick = { showCreatePlaylist = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "قائمة جديدة", tint = MaterialTheme.colorScheme.primary)
                    }
                } else if (tab == AudioTab.RADIO) {
                    IconButton(onClick = { showAddRadio = true }) {
                        Icon(Icons.Rounded.Radio, contentDescription = "إضافة راديو", tint = MaterialTheme.colorScheme.primary)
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
                FilterChip(
                    selected = tab == t,
                    onClick = {
                        if (t != AudioTab.HIDDEN) isHiddenUnlocked = false
                        tab = t
                    },
                    label = { Text(if (t == AudioTab.HIDDEN && hasHiddenPin) "🔒 ${t.labelAr}" else t.labelAr) }
                )
            }
        }

        if (tab == AudioTab.TRACKS || tab == AudioTab.FAVS) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم، الفنان، الألبوم، أو المجلد...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (activeArtist != null) {
            FilterChip(
                selected = true,
                onClick = { activeArtist = null; onClearArtistFilter() },
                leadingIcon = { Icon(Icons.Rounded.Person, null, modifier = Modifier.size(16.dp)) },
                label = { Text("الفنان: $activeArtist (اضغط لإلغاء الفلتر)") }
            )
        }

        when (tab) {
            AudioTab.TRACKS, AudioTab.FAVS -> {
                val baseList = if (tab == AudioTab.FAVS) visibleTracks.filter { it.id in favorites } else visibleTracks
                val artistFiltered = if (activeArtist != null) {
                    baseList.filter { tr -> ArtistUtils.splitArtists(tr.artist).any { it.equals(activeArtist, ignoreCase = true) } }
                } else baseList
                val q = searchQuery.trim()
                val list = remember(artistFiltered, q) {
                    if (q.isEmpty()) artistFiltered
                    else artistFiltered.filter { tr ->
                        tr.title.contains(q, ignoreCase = true) ||
                            tr.artist.contains(q, ignoreCase = true) ||
                            tr.album.contains(q, ignoreCase = true) ||
                            tr.folderName.contains(q, ignoreCase = true)
                    }
                }

                if (list.isEmpty()) {
                    EmptyStateCard(
                        icon = if (q.isNotEmpty()) Icons.Rounded.Search else Icons.Rounded.MusicNote,
                        title = if (q.isNotEmpty()) "لا توجد نتائج لـ «$q»" else "لا توجد مقاطع صوتية",
                        subtitle = if (q.isNotEmpty()) "جرّب كلمة بحث أخرى أو امسح البحث." else "تأكد من منح إذن الوصول للصوتيات أو ألغِ فلتر الفنان الحالي."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
                        items(list, key = { it.id }) { item ->
                            val isFav = item.id in favorites
                            AudioTrackRow(
                                item = item,
                                isFav = isFav,
                                isHidden = false,
                                hideAlbumArt = hideAlbumArt,
                                onPlay = { onPlayTrack(item, list) },
                                onArtistClick = {
                                    val parts = ArtistUtils.splitArtists(item.artist)
                                    if (parts.size > 1) artistChooser = parts
                                    else activeArtist = parts.first()
                                },
                                onAddToPlaylist = { trackForPlaylist = item },
                                onToggleFavorite = { onToggleFavorite(item.id) },
                                onToggleHidden = { onToggleHideTrack(item.id) }
                            )
                        }
                    }
                }
            }

            AudioTab.ARTISTS -> {
                val artistMap = remember(visibleTracks) {
                    val map = linkedMapOf<String, MutableList<AudioTrackItem>>()
                    visibleTracks.forEach { tr ->
                        ArtistUtils.splitArtists(tr.artist).forEach { artistName ->
                            map.getOrPut(artistName) { mutableListOf() }.add(tr)
                        }
                    }
                    map.entries.sortedByDescending { it.value.size }
                }
                if (artistMap.isEmpty()) {
                    EmptyStateCard(icon = Icons.Rounded.Person, title = "لا يوجد فنانون", subtitle = "ستظهر قائمة الفنانين المقسمين تلقائياً هنا.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
                        items(artistMap, key = { it.key }) { (artistName, artistTracks) ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    activeArtist = artistName
                                    tab = AudioTab.TRACKS
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artistName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${artistTracks.size} مقطع", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onPlayTrack(artistTracks.first(), artistTracks) }) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AudioTab.HIDDEN -> {
                val context = androidx.compose.ui.platform.LocalContext.current
                if (hasHiddenPin && !isHiddenUnlocked) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text("الصوتيات المخفية محمية برقم سري", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = unlockPinInput,
                                onValueChange = { unlockPinInput = it.filter { c -> c.isDigit() }.take(8); unlockPinError = false },
                                label = { Text("أدخل الرقم السري (PIN)") },
                                singleLine = true,
                                isError = unlockPinError,
                                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (unlockPinError) {
                                Text("الرقم السري غير صحيح", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (onVerifyHiddenPin(unlockPinInput)) {
                                            isHiddenUnlocked = true
                                            unlockPinInput = ""
                                            unlockPinError = false
                                        } else {
                                            unlockPinError = true
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("فتح") }
                                val activity = context as? androidx.fragment.app.FragmentActivity
                                if (biometricEnabled && activity != null) {
                                    OutlinedButton(
                                        onClick = {
                                            val executor = androidx.core.content.ContextCompat.getMainExecutor(activity)
                                            val prompt = androidx.biometric.BiometricPrompt(
                                                activity,
                                                executor,
                                                object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                                                    override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                                                        isHiddenUnlocked = true
                                                        unlockPinInput = ""
                                                        unlockPinError = false
                                                    }
                                                }
                                            )
                                            val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                                                .setTitle("فتح الصوتيات المخفية")
                                                .setSubtitle("استخدم بصمة الإصبع للوصول")
                                                .setNegativeButtonText("إلغاء")
                                                .build()
                                            prompt.authenticate(info)
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("البصمة")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (hasHiddenPin) "🔒 محمية برقم سري" else "🔓 بدون رقم سري",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (hasHiddenPin) {
                                        TextButton(onClick = { isHiddenUnlocked = false }) { Text("قفل الآن") }
                                        TextButton(onClick = { onSetHiddenPin(null) }) { Text("إلغاء القفل", color = MaterialTheme.colorScheme.error) }
                                    } else {
                                        TextButton(onClick = { newPinInput = ""; showSetPinDialog = true }) { Text("تعيين رقم سري") }
                                    }
                                }
                            }
                        }
                        if (hiddenTracks.isEmpty() && hiddenFolders.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.VisibilityOff,
                                title = "لا توجد ملفات مخفية",
                                subtitle = "اضغط على أيقونة العين بجانب أي أغنية لإخفائها عن القائمة الرئيسية."
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 110.dp)) {
                                if (hiddenFolders.isNotEmpty()) {
                                    item { Text("مجلدات مخفية", style = MaterialTheme.typography.titleSmall) }
                                    items(hiddenFolders.toList(), key = { "hf_$it" }) { folder ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(folder, fontWeight = FontWeight.Bold)
                                                TextButton(onClick = { onToggleHideFolder(folder) }) { Text("إظهار") }
                                            }
                                        }
                                    }
                                }
                                items(hiddenTracks, key = { it.id }) { item ->
                                    AudioTrackRow(
                                        item = item,
                                        isFav = item.id in favorites,
                                        isHidden = true,
                                        hideAlbumArt = hideAlbumArt,
                                        onPlay = { onPlayTrack(item, hiddenTracks) },
                                        onArtistClick = {},
                                        onAddToPlaylist = { trackForPlaylist = item },
                                        onToggleFavorite = { onToggleFavorite(item.id) },
                                        onToggleHidden = { onToggleHideTrack(item.id) }
                                    )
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

    artistChooser?.let { artists ->
        AlertDialog(
            onDismissRequest = { artistChooser = null },
            title = { Text("اختر الفنان") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    artists.forEach { artistName ->
                        OutlinedButton(
                            onClick = {
                                activeArtist = artistName
                                tab = AudioTab.TRACKS
                                artistChooser = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Person, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(artistName)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { artistChooser = null }) { Text("إلغاء") } }
        )
    }

    if (showSetPinDialog) {
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text("تأمين الصوتيات المخفية برقم سري") },
            text = {
                OutlinedTextField(
                    value = newPinInput,
                    onValueChange = { newPinInput = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("رقم سري (4 إلى 8 أرقام)") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                Button(
                    enabled = newPinInput.length >= 4,
                    onClick = {
                        onSetHiddenPin(newPinInput)
                        isHiddenUnlocked = true
                        showSetPinDialog = false
                    }
                ) { Text("حفظ القفل") }
            },
            dismissButton = { TextButton(onClick = { showSetPinDialog = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun AudioTrackRow(
    item: AudioTrackItem,
    isFav: Boolean,
    isHidden: Boolean,
    hideAlbumArt: Boolean,
    onPlay: () -> Unit,
    onArtistClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onPlay() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!hideAlbumArt && !item.albumArtUri.isNullOrBlank()) {
                    AsyncImage(model = item.albumArtUri, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(
                        if (hideAlbumArt) Icons.Rounded.VisibilityOff else Icons.Rounded.MusicNote,
                        null,
                        tint = accent
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${item.artist} • ${FormatUtils.formatDuration(item.durationMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onArtistClick() }
                )
            }
            IconButton(onClick = onToggleHidden) {
                Icon(
                    if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = if (isHidden) "إظهار" else "إخفاء",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onAddToPlaylist) {
                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "إضافة لقائمة")
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "مفضلة",
                    tint = if (isFav) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
