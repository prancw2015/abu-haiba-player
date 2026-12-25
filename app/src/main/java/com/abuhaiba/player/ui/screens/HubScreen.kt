package com.abuhaiba.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.abuhaiba.player.data.DlnaDevice
import com.abuhaiba.player.data.FormatUtils
import com.abuhaiba.player.data.NetworkFileEntry
import com.abuhaiba.player.data.NetworkProtocol
import com.abuhaiba.player.data.NetworkServer
import com.abuhaiba.player.data.VaultItem
import com.abuhaiba.player.ui.components.EmptyStateCard
import com.abuhaiba.player.ui.theme.CyanPrimary

private enum class HubTab(val labelAr: String) {
    STREAM("رابط مباشر"),
    NETWORK("ملفات الشبكة"),
    DLNA("بث للشاشة"),
    VAULT("الخزنة السرية")
}

@Composable
fun HubScreen(
    recentStreams: List<String>,
    servers: List<NetworkServer>,
    networkFiles: List<NetworkFileEntry>,
    dlnaDevices: List<DlnaDevice>,
    isScanningDlna: Boolean,
    hasVaultPin: Boolean,
    isVaultUnlocked: Boolean,
    biometricEnabled: Boolean,
    vaultItems: List<VaultItem>,
    onPlayStream: (String, String, String?, String?) -> Unit,
    onAddServer: (String, NetworkProtocol, String, String, String) -> Unit,
    onDeleteServer: (String) -> Unit,
    onBrowseServer: (NetworkServer, String) -> Unit,
    onScanDlna: () -> Unit,
    onCastDlna: (DlnaDevice, String, String) -> Unit,
    onStopDlna: (DlnaDevice) -> Unit,
    onSetVaultPin: (String) -> Unit,
    onVerifyVaultPin: (String) -> Boolean,
    onBiometricUnlocked: () -> Unit,
    onLockVault: () -> Unit,
    onHideUriInVault: (Uri, String, Boolean) -> Unit,
    onPlayVaultItem: (VaultItem) -> Unit,
    onRestoreVaultItem: (VaultItem) -> Unit,
    onDeleteVaultItem: (VaultItem) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(HubTab.STREAM) }
    var streamUrl by remember { mutableStateOf("") }
    var streamUa by remember { mutableStateOf("") }
    var showAddServer by remember { mutableStateOf(false) }
    var activeServer by remember { mutableStateOf<NetworkServer?>(null) }

    val vaultPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isVideo = !mime.startsWith("audio/")
            onHideUriInVault(uri, uri.lastPathSegment ?: "media", isVideo)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("الشبكة والبث والخزنة", style = MaterialTheme.typography.headlineMedium)
            Text("روابط مباشرة • WebDAV • DLNA Cast • خزنة PIN/بصمة", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HubTab.entries.forEach { t ->
                FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t.labelAr) })
            }
        }

        when (tab) {
            HubTab.STREAM -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("تشغيل أي رابط ميديا أونلاين", style = MaterialTheme.typography.titleMedium)
                                OutlinedTextField(
                                    value = streamUrl,
                                    onValueChange = { streamUrl = it },
                                    label = { Text("MP4 / MKV / M3U8 / MPD / RTSP / MP3") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = streamUa,
                                    onValueChange = { streamUa = it },
                                    label = { Text("User-Agent مخصص (اختياري)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onPlayStream(streamUrl, "", streamUa.ifBlank { null }, null) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تشغيل البث الآن")
                                }
                            }
                        }
                    }
                    if (recentStreams.isNotEmpty()) {
                        item { Text("آخر الروابط", style = MaterialTheme.typography.titleMedium) }
                        items(recentStreams, key = { it }) { u ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onPlayStream(u, "", null, null) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Link, null, tint = CyanPrimary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(u, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            HubTab.NETWORK -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    item {
                        Button(onClick = { showAddServer = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة خادم (WebDAV / HTTP / SMB / FTP)")
                        }
                    }
                    if (servers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Cloud,
                                title = "لا توجد خوادم شبكة محفوظة",
                                subtitle = "أضف خادم WebDAV أو HTTP Index لتصفح وبث الأفلام والملفات مباشرة من الكمبيوتر أو الـ NAS."
                            )
                        }
                    } else {
                        items(servers, key = { it.id }) { srv ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { activeServer = srv; onBrowseServer(srv, srv.url) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Cloud, null, tint = CyanPrimary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(srv.name, fontWeight = FontWeight.Bold)
                                        Text("${srv.protocol.label} • ${srv.url}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDeleteServer(srv.id) }) { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    if (networkFiles.isNotEmpty() && activeServer != null) {
                        item { Text("ملفات ${activeServer?.name}", style = MaterialTheme.typography.titleMedium) }
                        items(networkFiles, key = { it.url }) { entry ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val srv = activeServer ?: return@clickable
                                    if (entry.isDirectory) onBrowseServer(srv, entry.url)
                                    else onPlayStream(entry.url, entry.name, null, null)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.PlayArrow, null, tint = CyanPrimary)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                        if (!entry.isDirectory && entry.sizeBytes > 0) {
                                            Text(FormatUtils.formatBytes(entry.sizeBytes), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HubTab.DLNA -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    item {
                        Button(onClick = onScanDlna, enabled = !isScanningDlna, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            if (isScanningDlna) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري البحث عن الشاشات...")
                            } else {
                                Icon(Icons.Rounded.Cast, null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("البحث عن الشاشات الذكية (DLNA / UPnP)")
                            }
                        }
                    }
                    if (dlnaDevices.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.Tv,
                                title = "لم يتم اكتشاف شاشات بعد",
                                subtitle = "تأكد أن هاتفك والشاشة الذكية متصلان بنفس شبكة Wi-Fi ثم اضغط زر البحث."
                            )
                        }
                    } else {
                        items(dlnaDevices, key = { it.usn }) { dev ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Tv, null, tint = CyanPrimary, modifier = Modifier.size(30.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.name, fontWeight = FontWeight.Bold)
                                        Text("متاح للبث", style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                                    }
                                    if (streamUrl.isNotBlank()) {
                                        IconButton(onClick = { onCastDlna(dev, streamUrl, "بث مباشر") }) {
                                            Icon(Icons.Rounded.Cast, null, tint = CyanPrimary)
                                        }
                                    }
                                    IconButton(onClick = { onStopDlna(dev) }) {
                                        Icon(Icons.Rounded.Stop, null, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HubTab.VAULT -> {
                if (!hasVaultPin || !isVaultUnlocked) {
                    VaultPinPad(
                        isSetup = !hasVaultPin,
                        canBio = hasVaultPin && biometricEnabled && canBio(context),
                        onComplete = { pin ->
                            if (!hasVaultPin) { onSetVaultPin(pin); true }
                            else onVerifyVaultPin(pin)
                        },
                        onBio = { (context as? FragmentActivity)?.let { act -> showBio(act, onBiometricUnlocked) } }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vaultPicker.launch(arrayOf("video/*", "audio/*")) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Rounded.Add, null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("إخفاء ملف")
                                }
                                OutlinedButton(onClick = onLockVault, shape = RoundedCornerShape(12.dp)) {
                                    Icon(Icons.Rounded.Lock, null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("قفل")
                                }
                            }
                        }
                        if (vaultItems.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Lock,
                                    title = "الخزنة السرية فارغة",
                                    subtitle = "أضف فيديوهات أو صوتيات خاصة هنا لإخفائها تماماً عن المعرض العام."
                                )
                            }
                        } else {
                            items(vaultItems, key = { it.path }) { item ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable { onPlayVaultItem(item) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = CyanPrimary)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                            Text(FormatUtils.formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall)
                                        }
                                        IconButton(onClick = { onRestoreVaultItem(item) }) { Icon(Icons.Rounded.RestoreFromTrash, null, tint = CyanPrimary) }
                                        IconButton(onClick = { onDeleteVaultItem(item) }) { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddServer) {
        var name by remember { mutableStateOf("") }
        var protocol by remember { mutableStateOf(NetworkProtocol.WEBDAV) }
        var url by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddServer = false },
            title = { Text("إضافة خادم شبكة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NetworkProtocol.entries.forEach { p ->
                            FilterChip(selected = protocol == p, onClick = { protocol = p }, label = { Text(p.label) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL (http://192.168.1.x/...)") }, singleLine = true)
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("المستخدم (اختياري)") }, singleLine = true)
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("كلمة المرور (اختياري)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onAddServer(name, protocol, url, user, pass); showAddServer = false }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAddServer = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun VaultPinPad(
    isSetup: Boolean,
    canBio: Boolean,
    onComplete: (String) -> Boolean,
    onBio: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Lock, null, tint = CyanPrimary, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(if (isSetup) "تعيين رمز PIN (4 أرقام)" else "أدخل رمز PIN لفتح الخزنة", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(if (i < pin.length) CyanPrimary else MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.height(22.dp))
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(if (canBio) "BIO" else "", "0", "DEL")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                row.forEach { k ->
                    if (k.isEmpty()) Spacer(modifier = Modifier.size(64.dp))
                    else Surface(
                        modifier = Modifier.size(64.dp).clip(CircleShape).clickable {
                            err = ""
                            when (k) {
                                "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                "BIO" -> onBio()
                                else -> if (pin.length < 4) {
                                    pin += k
                                    if (pin.length == 4 && !onComplete(pin)) {
                                        err = "رمز PIN غير صحيح"
                                        pin = ""
                                    }
                                }
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when (k) {
                                "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, null)
                                "BIO" -> Icon(Icons.Rounded.Fingerprint, null, tint = CyanPrimary, modifier = Modifier.size(28.dp))
                                else -> Text(k, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun canBio(context: android.content.Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

private fun showBio(activity: FragmentActivity, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        }
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("فتح الخزنة السرية")
            .setSubtitle("استخدم البصمة")
            .setNegativeButtonText("PIN")
            .build()
    )
}
