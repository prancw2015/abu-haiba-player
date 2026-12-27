package com.abuhaiba.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.ResumeEntry
import com.abuhaiba.player.data.SortOption
import com.abuhaiba.player.data.ThemeMode
import com.abuhaiba.player.data.VideoItem
import com.abuhaiba.player.ui.components.EmptyStateCard
import com.abuhaiba.player.ui.components.PlayerLogoMark
import com.abuhaiba.player.ui.theme.CyanPrimary

@Composable
fun VideosScreen(
    videos: List<VideoItem>,
    resumeEntries: List<ResumeEntry>,
    favorites: Set<String>,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onPlayResume: (ResumeEntry) -> Unit,
    onPlayDirectUrl: (String, String, String?, String?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    hiddenFolders: Set<String> = emptySet(),
    onOpenFolderManager: () -> Unit = {}
) {
    var search by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("الكل") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SortOption.DATE_DESC) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var uaInput by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPlayDirectUrl(uri.toString(), uri.lastPathSegment ?: "فيديو محلي", null, null)
        }
    }

    val visibleVideos = remember(videos, hiddenFolders) {
        videos.filter { it.folderName !in hiddenFolders }
    }

    val folders = remember(visibleVideos) {
        listOf("الكل") + visibleVideos.map { it.folderName }.distinct().sorted()
    }

    val filtered = remember(visibleVideos, search, selectedFolder, onlyFavorites, sortOption, favorites) {
        val base = visibleVideos.filter { v ->
            val matchFolder = selectedFolder == "الكل" || v.folderName == selectedFolder
            val matchFav = !onlyFavorites || v.id in favorites
            val matchSearch = search.isBlank() || v.title.contains(search, true) || v.folderName.contains(search, true)
            matchFolder && matchFav && matchSearch
        }
        when (sortOption) {
            SortOption.DATE_DESC -> base.sortedByDescending { it.dateAddedSec }
            SortOption.NAME_ASC -> base.sortedBy { it.title.lowercase() }
            SortOption.SIZE_DESC -> base.sortedByDescending { it.sizeBytes }
            SortOption.DURATION_DESC -> base.sortedByDescending { it.durationMs }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlayerLogoMark()
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("ABU HAIBA PLAYER", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        val hiddenNote = if (hiddenFolders.isNotEmpty()) " • ${hiddenFolders.size} مجلد مخفي" else ""
                        Text("${visibleVideos.size} فيديو على الجهاز$hiddenNote", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row {
                    IconButton(onClick = onOpenFolderManager) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = "إدارة المجلدات",
                            tint = if (hiddenFolders.isNotEmpty()) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "تحديث")
                    }
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            if (themeMode == ThemeMode.LIGHT) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = "المظهر",
                            tint = CyanPrimary
                        )
                    }
                }
            }
        }

        // Quick Actions (Open File / Open URL)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showUrlDialog = true },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("فتح رابط مباشر")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("video/*", "application/x-mpegURL")) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختيار ملف")
                }
            }
        }

        // Continue Watching Carousel
        if (resumeEntries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("استكمال المشاهدة", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(resumeEntries.take(10), key = { it.key }) { entry ->
                            Surface(
                                modifier = Modifier
                                    .width(200.dp)
                                    .clickable { onPlayResume(entry) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(100.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        AsyncImage(
                                            model = entry.uriString,
                                            contentDescription = entry.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                                        }
                                        LinearProgressIndicator(
                                            progress = { entry.progressFraction },
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(4.dp),
                                            color = CyanPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(entry.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${FormatUtils.formatDuration(entry.positionMs)} / ${FormatUtils.formatDuration(entry.durationMs)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث في الفيديوهات والمجلدات...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Filters & Sort
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text("المفضلة") },
                    leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val next = SortOption.entries[(SortOption.entries.indexOf(sortOption) + 1) % SortOption.entries.size]
                        sortOption = next
                    },
                    label = { Text("ترتيب: ${sortOption.labelAr}") }
                )
                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolder == folder,
                        onClick = { selectedFolder = folder },
                        label = { Text(folder) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "لا توجد فيديوهات معروضة",
                    subtitle = "تأكد من منح إذن الوصول للميديا، أو استخدم \"فتح رابط مباشر\" لتشغيل أي رابط فيديو أو IPTV (M3U8 / MP4 / MKV / RTSP)."
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val isFav = item.id in favorites
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlayVideo(item, filtered) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = item.uriString,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                            ) {
                                Text(
                                    FormatUtils.formatDuration(item.durationMs),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "${item.folderName} • ${FormatUtils.formatBytes(item.sizeBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.height > 0) {
                                Text(
                                    "${item.width}×${item.height}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPrimary
                                )
                            }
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
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            title = { Text("تشغيل رابط فيديو أو بث مباشر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("رابط الفيديو (MP4 / MKV / M3U8 / MPD / RTSP)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = uaInput,
                        onValueChange = { uaInput = it },
                        label = { Text("User-Agent اختياري (لروابط IPTV)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onPlayDirectUrl(urlInput, "", uaInput.ifBlank { null }, null)
                    urlInput = ""
                    showUrlDialog = false
                }) { Text("تشغيل") }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
