package com.abuhaiba.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abuhaiba.player.BuildConfig
import com.abuhaiba.player.data.AppSettings
import com.abuhaiba.player.data.ThemeMode
import com.abuhaiba.player.ui.components.PlayerLogoMark
import com.abuhaiba.player.ui.theme.CyanPrimary
import com.abuhaiba.player.updater.AppUpdateInfo
import com.abuhaiba.player.updater.UpdateCheckState
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip

import android.accounts.AccountManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.platform.LocalContext
import com.abuhaiba.player.data.NavBarStyle
import com.abuhaiba.player.data.PlayerScreenStyle
import com.abuhaiba.player.data.VisualizerStyle
import com.abuhaiba.player.data.WidgetColorTheme
import com.abuhaiba.player.data.WidgetConfig
import com.abuhaiba.player.data.WidgetShape

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    updateState: UpdateCheckState,
    backupStatus: String?,
    onCheckAppUpdate: () -> Unit,
    onStartAppUpdate: (AppUpdateInfo) -> Unit,
    onCancelAppUpdate: () -> Unit,
    onThemeChanged: (ThemeMode) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateWidgetConfig: (WidgetConfig) -> Unit,
    onGoogleAccountPicked: (String?) -> Unit,
    onBuildCatalogText: () -> String,
    onBackupAudioToTree: (Uri) -> Unit,
    onRestoreAudioFromTree: (Uri) -> Unit,
    onClearWatchHistory: () -> Unit,
    onOpenFolderManager: () -> Unit = {}
) {
    val context = LocalContext.current
    var ua by remember(settings.defaultUserAgent) { mutableStateOf(settings.defaultUserAgent) }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val email = res.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        if (!email.isNullOrBlank()) onGoogleAccountPicked(email)
    }

    val backupTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onBackupAudioToTree(uri)
        }
    }

    val restoreTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onRestoreAudioFromTree(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("الإعدادات والتخصيص", style = MaterialTheme.typography.headlineMedium) }

        item {
            SectionCard("تحديث التطبيق أونلاين") {
                Text("الإصدار الحالي: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val subtitle = when (updateState) {
                    UpdateCheckState.Idle -> "تحديث مباشر من GitHub داخل التطبيق"
                    UpdateCheckState.Checking -> "جاري التحقق من وجود تحديث جديد..."
                    UpdateCheckState.UpToDate -> "لديك أحدث إصدار متاح ✓"
                    is UpdateCheckState.Available -> "يتوفر الإصدار ${updateState.info.versionName} الآن!"
                    is UpdateCheckState.Downloading -> updateState.detail
                    is UpdateCheckState.Error -> updateState.message
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (updateState) {
                        is UpdateCheckState.Available, UpdateCheckState.UpToDate -> MaterialTheme.colorScheme.primary
                        is UpdateCheckState.Error -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                when (updateState) {
                    is UpdateCheckState.Downloading -> {
                        LinearProgressIndicator(
                            progress = { (updateState.progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(onClick = onCancelAppUpdate, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Text("إلغاء تنزيل التحديث")
                        }
                    }
                    is UpdateCheckState.Available -> {
                        if (updateState.info.releaseNotes.isNotBlank()) {
                            Text(updateState.info.releaseNotes.take(260), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { onStartAppUpdate(updateState.info) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.SystemUpdateAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تحديث الآن (${updateState.info.versionName})")
                        }
                    }
                    else -> {
                        Button(
                            onClick = onCheckAppUpdate,
                            enabled = updateState !is UpdateCheckState.Checking,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (updateState is UpdateCheckState.Checking) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جاري الفحص...")
                            } else {
                                Icon(Icons.Rounded.SystemUpdateAlt, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("التحقق من وجود تحديثات")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard("المجلدات المعروضة (الصوتيات والفيديوهات)") {
                Text(
                    "اختر المجلدات التي تريد إظهارها أو إخفاءها في التطبيق (مثل تسجيلات المكالمات). الإخفاء لا يحذف الملفات من جهازك.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenFolderManager,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Folder, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إدارة المجلدات المعروضة")
                }
            }
        }

        item {
            SectionCard("المظهر البريميم وتفاعل الألوان ✨") {
                ToggleRow(
                    "الوضع البريميم (تفاعل الألوان)",
                    "يتفاعل التطبيق بالكامل مع ألوان غلاف الأغنية المشغلة",
                    settings.dynamicColorEnabled
                ) { c -> onUpdateSettings { it.copy(dynamicColorEnabled = c) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    "وضع الخصوصية (إخفاء صورة الأغنية)",
                    "يخفي صور الألبومات في المشغل والقوائم والويدجت",
                    settings.hideAlbumArt
                ) { c -> onUpdateSettings { it.copy(hideAlbumArt = c) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("الوضع الأساسي:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(selected = settings.themeMode == mode, onClick = { onThemeChanged(mode) }, label = { Text(mode.labelAr) })
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("ستايل شاشة التشغيل (${settings.playerStyle.labelAr}):", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerScreenStyle.entries.forEach { st ->
                        FilterChip(
                            selected = settings.playerStyle == st,
                            onClick = { onUpdateSettings { it.copy(playerStyle = st) } },
                            label = { Text(st.labelAr) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("ستايل شريط التنقل السفلي:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavBarStyle.entries.forEach { nav ->
                        FilterChip(
                            selected = settings.navBarStyle == nav,
                            onClick = { onUpdateSettings { it.copy(navBarStyle = nav) } },
                            label = { Text(nav.labelAr) }
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    "تأثير الفيجولايزر (Visualizer)",
                    "يعرض موجات وتأثيرات حركية مع الصوت",
                    settings.visualizerEnabled
                ) { c -> onUpdateSettings { it.copy(visualizerEnabled = c) } }
                if (settings.visualizerEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VisualizerStyle.entries.forEach { vs ->
                            FilterChip(
                                selected = settings.visualizerStyle == vs,
                                onClick = { onUpdateSettings { it.copy(visualizerStyle = vs) } },
                                label = { Text(vs.labelAr) }
                            )
                        }
                    }
                }
            }
        }

        item {
            val wc = settings.widgetConfig
            SectionCard("تخصيص ويدجت الشاشة الرئيسية") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Widgets, null, tint = MaterialTheme.colorScheme.primary)
                    Text("تحكم في شكل ولون وشفافية الويدجت", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("الشكل:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetShape.entries.forEach { sh ->
                        FilterChip(
                            selected = wc.shape == sh,
                            onClick = { onUpdateWidgetConfig(wc.copy(shape = sh)) },
                            label = { Text(sh.labelAr) }
                        )
                    }
                }
                Text("اللون:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetColorTheme.entries.forEach { ct ->
                        FilterChip(
                            selected = wc.colorTheme == ct,
                            onClick = { onUpdateWidgetConfig(wc.copy(colorTheme = ct)) },
                            label = { Text(ct.labelAr) }
                        )
                    }
                }
                Text("الشفافية: ${wc.transparencyPercent}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = wc.transparencyPercent.toFloat(),
                    onValueChange = { onUpdateWidgetConfig(wc.copy(transparencyPercent = it.toInt())) },
                    valueRange = 20f..100f
                )
                ToggleRow(
                    "إظهار صورة الأغنية في الويدجت",
                    "يُخفى تلقائياً عند تفعيل وضع الخصوصية",
                    wc.showAlbumArt
                ) { onUpdateWidgetConfig(wc.copy(showAlbumArt = it)) }
            }
        }

        item {
            SectionCard("حساب جوجل والنسخ الاحتياطي (Drive & Notes)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                settings.googleAccountEmail ?: "غير متصل بحساب جوجل",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text("لحفظ قائمة أغانيك وملفاتك", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(onClick = {
                        @Suppress("DEPRECATION")
                        val intent = AccountManager.newChooseAccountIntent(
                            null, null, arrayOf("com.google"), false, null, null, null, null
                        )
                        accountPickerLauncher.launch(intent)
                    }) {
                        Text(if (settings.googleAccountEmail == null) "تسجيل دخول" else "تغيير")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val text = onBuildCatalogText()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("AbuHaiba Audio List", text))
                            Toast.makeText(context, "تم نسخ أسامي الأغاني للحافظة للمذكرة", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نسخ للمذكرة")
                    }
                    OutlinedButton(
                        onClick = {
                            val text = onBuildCatalogText()
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "قائمة أغانيك - ABU HAIBA PLAYER")
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(share, "حفظ قائمة الأسماء في..."))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("مشاركة الأسماء")
                    }
                }
                if (backupStatus != null) {
                    Text(backupStatus, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { backupTreeLauncher.launch(null) },
                        enabled = backupStatus == null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("نسخ لـ Drive")
                    }
                    OutlinedButton(
                        onClick = { restoreTreeLauncher.launch(null) },
                        enabled = backupStatus == null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("استعادة")
                    }
                }
            }
        }

        item {
            SectionCard("إعدادات التشغيل والترجمة") {
                Text("السرعة الافتراضية: ${settings.defaultPlaybackSpeed}x", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { s ->
                        FilterChip(
                            selected = settings.defaultPlaybackSpeed == s,
                            onClick = { onUpdateSettings { it.copy(defaultPlaybackSpeed = s) } },
                            label = { Text("${s}x") }
                        )
                    }
                }
                Text("حجم خط الترجمة: ${settings.subtitleFontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.subtitleFontSizeSp,
                    onValueChange = { v -> onUpdateSettings { it.copy(subtitleFontSizeSp = v) } },
                    valueRange = 12f..30f
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    "استكمال المشاهدة تلقائياً",
                    "يعود الفيديو لنفس الثانية التي توقفت عندها",
                    settings.autoResumeWatching
                ) { c -> onUpdateSettings { it.copy(autoResumeWatching = c) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    "فتح الخزنة السرية بالبصمة",
                    "يتيح استخدام بصمة الإصبع مع رمز PIN",
                    settings.vaultBiometricEnabled
                ) { c -> onUpdateSettings { it.copy(vaultBiometricEnabled = c) } }
            }
        }

        item {
            SectionCard("IPTV والبث المباشر") {
                OutlinedTextField(
                    value = ua,
                    onValueChange = { ua = it; onUpdateSettings { s -> s.copy(defaultUserAgent = it) } },
                    label = { Text("User-Agent الافتراضي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            SectionCard("البيانات") {
                OutlinedButton(onClick = onClearWatchHistory, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("مسح سجل استكمال المشاهدة", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PlayerLogoMark()
                    Column {
                        Text("ABU HAIBA PLAYER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("الإصدار ${BuildConfig.VERSION_NAME} • Media3 / ExoPlayer • IPTV • Equalizer", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
