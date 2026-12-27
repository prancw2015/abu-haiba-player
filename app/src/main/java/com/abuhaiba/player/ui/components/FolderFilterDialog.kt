package com.abuhaiba.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abuhaiba.player.data.AudioTrackItem
import com.abuhaiba.player.data.VideoItem

@Composable
fun FolderFilterDialog(
    initialTab: Int = 0, // 0 = audio, 1 = video
    audioTracks: List<AudioTrackItem>,
    videos: List<VideoItem>,
    hiddenAudioFolders: Set<String>,
    hiddenVideoFolders: Set<String>,
    onToggleAudioFolder: (String) -> Unit,
    onToggleVideoFolder: (String) -> Unit,
    onHideCallRecordings: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    val audioFolderCounts = remember(audioTracks) {
        audioTracks.groupingBy { it.folderName }.eachCount().toList().sortedBy { it.first.lowercase() }
    }
    val videoFolderCounts = remember(videos) {
        videos.groupingBy { it.folderName }.eachCount().toList().sortedBy { it.first.lowercase() }
    }

    val currentList = if (activeTab == 0) audioFolderCounts else videoFolderCounts
    val hiddenSet = if (activeTab == 0) hiddenAudioFolders else hiddenVideoFolders

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("المجلدات المعروضة") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("الصوتيات (${audioFolderCounts.size})") }
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("الفيديوهات (${videoFolderCounts.size})") }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "المجلد المطفأ يختفي من القائمة والبحث فقط دون حذفه من جهازك.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onHideCallRecordings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Rounded.FolderOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إخفاء تسجيلات المكالمات تلقائياً")
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (currentList.isEmpty()) {
                    Text(
                        text = "لا توجد مجلدات مكتشفة حالياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(currentList, key = { "${activeTab}_${it.first}" }) { (folder, count) ->
                            val isVisible = folder !in hiddenSet
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (isVisible) Icons.Rounded.Folder else Icons.Rounded.FolderOff,
                                        contentDescription = null,
                                        tint = if (isVisible) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isVisible) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$count ملف • ${if (isVisible) "ظاهر" else "مخفي"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = isVisible,
                                    onCheckedChange = {
                                        if (activeTab == 0) onToggleAudioFolder(folder)
                                        else onToggleVideoFolder(folder)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("تم")
            }
        }
    )
}
