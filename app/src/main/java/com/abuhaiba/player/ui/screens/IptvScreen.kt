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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.abuhaiba.player.data.EpgProgramme
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.IptvChannel
import com.abuhaiba.player.data.IptvPlaylistSource
import com.abuhaiba.player.iptv.EpgParser
import com.abuhaiba.player.ui.components.EmptyStateCard
import com.abuhaiba.player.ui.theme.CyanPrimary

@Composable
fun IptvScreen(
    sources: List<IptvPlaylistSource>,
    channels: List<IptvChannel>,
    favorites: Set<String>,
    epgProgrammes: List<EpgProgramme>,
    isLoading: Boolean,
    onAddM3uUrl: (String, String, String) -> Unit,
    onImportLocalM3u: (String, Uri) -> Unit,
    onAddXtream: (String, String, String, String, String) -> Unit,
    onRefreshSource: (IptvPlaylistSource) -> Unit,
    onDeleteSource: (String) -> Unit,
    onPlayChannel: (IptvChannel, List<IptvChannel>) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("الكل") }
    var onlyFavs by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showManageDialog by remember { mutableStateOf(false) }

    val m3uPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportLocalM3u("ملف M3U محلي", uri)
    }

    val groups = remember(channels) {
        listOf("الكل") + channels.map { it.group }.distinct().take(30)
    }

    val filtered = remember(channels, search, selectedGroup, onlyFavs, favorites) {
        channels.filter { ch ->
            val matchGroup = selectedGroup == "الكل" || ch.group == selectedGroup
            val matchFav = !onlyFavs || ch.id in favorites
            val matchSearch = search.isBlank() || ch.name.contains(search, true) || ch.group.contains(search, true)
            matchGroup && matchFav && matchSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("IPTV والبث المباشر", style = MaterialTheme.typography.headlineMedium)
                Text("${channels.size} قناة من ${sources.size} قائمة • EPG", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row {
                if (sources.isNotEmpty()) {
                    TextButton(onClick = { showManageDialog = true }) { Text("القوائم") }
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة قائمة", tint = CyanPrimary)
                }
            }
        }

        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("جاري تحميل القنوات ودليل البرامج...", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (channels.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.LiveTv,
                title = "لا توجد قوائم IPTV بعد",
                subtitle = "أضف قائمة M3U/M3U8 من رابط أو ملف محلي، أو سجّل حساب Xtream Codes مع دعم دليل البرامج الإلكتروني (EPG).",
                action = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(onClick = { showAddDialog = true }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة رابط M3U أو Xtream")
                        }
                        OutlinedButton(onClick = { m3uPicker.launch(arrayOf("*/*")) }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.FolderOpen, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("استيراد ملف M3U من الجهاز")
                        }
                    }
                }
            )
            return@Column
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("ابحث عن قناة أو فيلم...") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = onlyFavs,
                onClick = { onlyFavs = !onlyFavs },
                label = { Text("المفضلة") },
                leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(15.dp)) }
            )
            groups.forEach { g ->
                FilterChip(selected = selectedGroup == g, onClick = { selectedGroup = g }, label = { Text(g) })
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
            items(filtered.take(250), key = { it.id }) { ch ->
                val isFav = ch.id in favorites
                val nowProg = remember(epgProgrammes, ch.tvgId) {
                    EpgParser.currentProgrammeFor(epgProgrammes, ch.tvgId)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onPlayChannel(ch, filtered) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!ch.logoUrl.isNullOrBlank()) {
                                AsyncImage(model = ch.logoUrl, contentDescription = ch.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
                            } else {
                                Icon(Icons.Rounded.LiveTv, null, tint = CyanPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                ch.group + if (ch.isVod) " • فيلم/VOD" else " • مباشر",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPrimary
                            )
                            nowProg?.let { prog ->
                                Text(
                                    "الآن: ${prog.title} (${FormatUtils.formatTime(prog.startMs)}-${FormatUtils.formatTime(prog.endMs)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onToggleFavorite(ch.id) }) {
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

    if (showAddDialog) {
        var isXtream by remember { mutableStateOf(false) }
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var epgUrl by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة قائمة IPTV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isXtream, onClick = { isXtream = false }, label = { Text("M3U / M3U8") })
                        FilterChip(selected = isXtream, onClick = { isXtream = true }, label = { Text("Xtream Codes") })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("اسم القائمة") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(if (isXtream) "Server URL (http://host:port)" else "رابط M3U / M3U8") }, singleLine = true)
                    if (isXtream) {
                        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true)
                        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Password") }, singleLine = true)
                    }
                    OutlinedTextField(value = epgUrl, onValueChange = { epgUrl = it }, label = { Text("رابط دليل EPG (XMLTV) - اختياري") }, singleLine = true)
                    TextButton(onClick = { m3uPicker.launch(arrayOf("*/*")); showAddDialog = false }) {
                        Text("أو استيراد ملف M3U من الجهاز")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (isXtream) onAddXtream(name, url, user, pass, epgUrl)
                    else onAddM3uUrl(name, url, epgUrl)
                    showAddDialog = false
                }) { Text("إضافة") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showManageDialog) {
        AlertDialog(
            onDismissRequest = { showManageDialog = false },
            title = { Text("إدارة قوائم IPTV") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sources.forEach { src ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(src.name, fontWeight = FontWeight.Bold)
                                Text("${src.type.labelAr} • ${src.channelCount} قناة", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onRefreshSource(src) }) { Icon(Icons.Rounded.Refresh, null, tint = CyanPrimary) }
                            IconButton(onClick = { onDeleteSource(src.id) }) { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManageDialog = false }) { Text("إغلاق") } }
        )
    }
}
