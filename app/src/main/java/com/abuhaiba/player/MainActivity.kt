package com.abuhaiba.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.produceState
import com.abuhaiba.player.data.ThemeMode
import com.abuhaiba.player.ui.components.CustomNavBar
import com.abuhaiba.player.ui.components.FloatingPlaybackWindow
import com.abuhaiba.player.ui.components.MiniAudioPlayerBar
import com.abuhaiba.player.ui.components.NavTabItem
import com.abuhaiba.player.ui.screens.AudioScreen
import com.abuhaiba.player.ui.screens.HubScreen
import com.abuhaiba.player.ui.screens.IptvScreen
import com.abuhaiba.player.ui.screens.NowPlayingDialog
import com.abuhaiba.player.ui.screens.SettingsScreen
import com.abuhaiba.player.ui.screens.SoundPanelDialog
import com.abuhaiba.player.ui.screens.VideoPlayerScreen
import com.abuhaiba.player.ui.screens.VideosScreen
import com.abuhaiba.player.ui.theme.AbuHaibaPlayerTheme
import com.abuhaiba.player.ui.theme.DynamicColorExtractor
import com.abuhaiba.player.ui.theme.ExtractedArtColors
import com.abuhaiba.player.viewmodel.PlayerViewModel

private enum class PlayerTab(val labelAr: String, val icon: ImageVector) {
    VIDEOS("الفيديو", Icons.Rounded.VideoLibrary),
    AUDIO("الصوتيات", Icons.Rounded.MusicNote),
    IPTV("IPTV", Icons.Rounded.LiveTv),
    HUB("الشبكة", Icons.Rounded.Hub),
    SETTINGS("الإعدادات", Icons.Rounded.Settings)
}

class MainActivity : FragmentActivity() {

    private val viewModel: PlayerViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocalMedia()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestMediaPermissions()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val audioState by viewModel.audioState.collectAsStateWithLifecycle()
            val artUri = audioState.currentTrack?.albumArtUri
            val dynamicColors by produceState<ExtractedArtColors?>(
                initialValue = null,
                key1 = artUri,
                key2 = settings.dynamicColorEnabled
            ) {
                value = if (settings.dynamicColorEnabled && !artUri.isNullOrBlank()) {
                    DynamicColorExtractor.extractFromUri(this@MainActivity, artUri)
                } else null
            }

            AbuHaibaPlayerTheme(
                themeMode = settings.themeMode,
                dynamicColors = dynamicColors
            ) {
                AbuHaibaPlayerRoot(
                    viewModel = viewModel,
                    onEnterPip = { enterVideoPip() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        val action = intent.action
        if (action == Intent.ACTION_VIEW) {
            val str = data.toString()
            if (str.lowercase().endsWith(".m3u")) {
                viewModel.importLocalM3u("قائمة خارجية", data)
            } else {
                viewModel.playDirectUrl(str, data.lastPathSegment ?: "ميديا خارجية")
            }
        }
    }

    private fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    private fun requestMediaPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            viewModel.refreshLocalMedia()
        }
    }
}

@Composable
private fun AbuHaibaPlayerRoot(
    viewModel: PlayerViewModel,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(PlayerTab.VIDEOS) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showFloatingWindow by rememberSaveable { mutableStateOf(false) }
    var showSoundPanel by rememberSaveable { mutableStateOf(false) }
    var selectedArtistFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var showFolderManager by rememberSaveable { mutableStateOf(false) }
    var folderManagerInitialTab by rememberSaveable { mutableStateOf(0) }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val audioTracks by viewModel.audioTracks.collectAsStateWithLifecycle()
    val resumeEntries by viewModel.resumeEntries.collectAsStateWithLifecycle()
    val videoFavs by viewModel.videoFavorites.collectAsStateWithLifecycle()
    val audioFavs by viewModel.audioFavorites.collectAsStateWithLifecycle()
    val hiddenAudioIds by viewModel.hiddenAudioIds.collectAsStateWithLifecycle()
    val hiddenVideoIds by viewModel.hiddenVideoIds.collectAsStateWithLifecycle()
    val hiddenAudioFolders by viewModel.hiddenAudioFolders.collectAsStateWithLifecycle()
    val hiddenVideoFolders by viewModel.hiddenVideoFolders.collectAsStateWithLifecycle()
    val trackBookmarks by viewModel.trackBookmarks.collectAsStateWithLifecycle()
    val trackLoops by viewModel.trackLoops.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()
    val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
    val iptvFavs by viewModel.iptvFavorites.collectAsStateWithLifecycle()
    val iptvSources by viewModel.iptvSources.collectAsStateWithLifecycle()
    val iptvChannels by viewModel.iptvChannels.collectAsStateWithLifecycle()
    val epg by viewModel.epgProgrammes.collectAsStateWithLifecycle()
    val isLoadingIptv by viewModel.isLoadingIptv.collectAsStateWithLifecycle()
    val playlists by viewModel.audioPlaylists.collectAsStateWithLifecycle()
    val radio by viewModel.radioStations.collectAsStateWithLifecycle()
    val podcastFeeds by viewModel.podcastFeeds.collectAsStateWithLifecycle()
    val podcastEpisodes by viewModel.podcastEpisodes.collectAsStateWithLifecycle()
    val servers by viewModel.networkServers.collectAsStateWithLifecycle()
    val networkFiles by viewModel.networkFiles.collectAsStateWithLifecycle()
    val recentStreams by viewModel.recentStreams.collectAsStateWithLifecycle()
    val dlnaDevices by viewModel.dlnaDevices.collectAsStateWithLifecycle()
    val isScanningDlna by viewModel.isScanningDlna.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    var dismissUpdateDialog by rememberSaveable { mutableStateOf(false) }

    val hasAppUpdate = updateState is com.abuhaiba.player.updater.UpdateCheckState.Available ||
        updateState is com.abuhaiba.player.updater.UpdateCheckState.Downloading

    LaunchedEffect(Unit) {
        viewModel.toast.collect { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
    }

    // Fullscreen Video Player takes over cleanly
    activePlayback?.let { req ->
        VideoPlayerScreen(
            request = req,
            defaultSpeed = settings.defaultPlaybackSpeed,
            subtitleFontSizeSp = settings.subtitleFontSizeSp,
            dlnaDevices = dlnaDevices,
            onScanDlna = viewModel::scanDlnaDevices,
            onCastDlna = viewModel::castToDlna,
            onEnterPip = onEnterPip,
            onSaveProgress = { pos, dur ->
                viewModel.saveWatchProgress(req.key, req.title, req.uriString, pos, dur, req.isLive, req.userAgent, req.referer)
            },
            onSwitchQueue = viewModel::switchToQueueIndex,
            onClose = viewModel::closeVideoPlayer
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                MiniAudioPlayerBar(
                    state = audioState,
                    hideAlbumArt = settings.hideAlbumArt,
                    onOpenNowPlaying = { showNowPlaying = true },
                    onOpenFloatingWindow = { showFloatingWindow = true },
                    onOpenSoundPanel = { showSoundPanel = true },
                    onTogglePlayPause = viewModel.audioPlayer::togglePlayPause,
                    onNext = viewModel.audioPlayer::playNext,
                    onPrevious = viewModel.audioPlayer::playPrevious,
                    onClose = viewModel.audioPlayer::stop
                )
                CustomNavBar(
                    style = settings.navBarStyle,
                    tabs = PlayerTab.entries.map { tab ->
                        NavTabItem(
                            key = tab.name,
                            label = tab.labelAr,
                            icon = tab.icon,
                            showBadge = tab == PlayerTab.SETTINGS && hasAppUpdate
                        )
                    },
                    selectedKey = currentTab.name,
                    onSelect = { key -> currentTab = PlayerTab.valueOf(key) }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (currentTab) {
                PlayerTab.VIDEOS -> VideosScreen(
                    videos = videos,
                    resumeEntries = resumeEntries,
                    favorites = videoFavs,
                    hiddenFolders = hiddenVideoFolders,
                    themeMode = settings.themeMode,
                    onToggleTheme = {
                        val next = when (settings.themeMode) {
                            ThemeMode.DARK -> ThemeMode.AMOLED
                            ThemeMode.AMOLED -> ThemeMode.LIGHT
                            else -> ThemeMode.DARK
                        }
                        viewModel.setThemeMode(next)
                    },
                    onRefresh = viewModel::refreshLocalMedia,
                    onPlayVideo = viewModel::playVideo,
                    onPlayResume = viewModel::playResumeEntry,
                    onPlayDirectUrl = { u, t, ua, ref -> viewModel.playDirectUrl(u, t, ua, ref) },
                    onToggleFavorite = viewModel::toggleVideoFavorite,
                    hiddenVideoIds = hiddenVideoIds,
                    onToggleHideVideo = viewModel::toggleHiddenVideo,
                    hasHiddenPin = !settings.hiddenAudioPinHash.isNullOrBlank(),
                    biometricEnabled = settings.vaultBiometricEnabled,
                    onSetHiddenPin = viewModel::setHiddenAudioPin,
                    onVerifyHiddenPin = viewModel::verifyHiddenAudioPin,
                    onOpenFolderManager = {
                        folderManagerInitialTab = 1
                        showFolderManager = true
                    }
                )

                PlayerTab.AUDIO -> AudioScreen(
                    tracks = audioTracks,
                    playlists = playlists,
                    favorites = audioFavs,
                    hiddenIds = hiddenAudioIds,
                    hiddenFolders = hiddenAudioFolders,
                    hideAlbumArt = settings.hideAlbumArt,
                    selectedArtistFilter = selectedArtistFilter,
                    onClearArtistFilter = { selectedArtistFilter = null },
                    radioStations = radio,
                    podcastFeeds = podcastFeeds,
                    podcastEpisodes = podcastEpisodes,
                    onPlayTrack = viewModel::playAudio,
                    onPlayRadio = viewModel::playRadio,
                    onPlayPodcast = viewModel::playPodcastEpisode,
                    onToggleFavorite = viewModel::toggleAudioFavorite,
                    onToggleHideTrack = viewModel::toggleHiddenAudio,
                    onToggleHideFolder = viewModel::toggleHiddenAudioFolder,
                    onToggleHideAlbumArt = viewModel::toggleHideAlbumArt,
                    onOpenSoundPanel = { showSoundPanel = true },
                    onCreatePlaylist = viewModel::createAudioPlaylist,
                    onDeletePlaylist = viewModel::deleteAudioPlaylist,
                    onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                    onAddRadio = viewModel::addRadioStation,
                    onDeleteRadio = viewModel::deleteRadioStation,
                    onAddPodcastFeed = viewModel::addPodcastFeed,
                    onOpenPodcastFeed = viewModel::openPodcastFeed,
                    onOpenFolderManager = {
                        folderManagerInitialTab = 0
                        showFolderManager = true
                    },
                    hasHiddenPin = !settings.hiddenAudioPinHash.isNullOrBlank(),
                    biometricEnabled = settings.vaultBiometricEnabled,
                    onSetHiddenPin = viewModel::setHiddenAudioPin,
                    onVerifyHiddenPin = viewModel::verifyHiddenAudioPin
                )

                PlayerTab.IPTV -> IptvScreen(
                    sources = iptvSources,
                    channels = iptvChannels,
                    favorites = iptvFavs,
                    epgProgrammes = epg,
                    isLoading = isLoadingIptv,
                    onAddM3uUrl = viewModel::addM3uUrlPlaylist,
                    onImportLocalM3u = viewModel::importLocalM3u,
                    onAddXtream = viewModel::addXtreamAccount,
                    onRefreshSource = viewModel::refreshIptvSource,
                    onDeleteSource = viewModel::deleteIptvSource,
                    onPlayChannel = viewModel::playIptvChannel,
                    onToggleFavorite = viewModel::toggleIptvFavorite
                )

                PlayerTab.HUB -> HubScreen(
                    recentStreams = recentStreams,
                    servers = servers,
                    networkFiles = networkFiles,
                    dlnaDevices = dlnaDevices,
                    isScanningDlna = isScanningDlna,
                    hasVaultPin = !settings.vaultPinHash.isNullOrBlank(),
                    isVaultUnlocked = isVaultUnlocked,
                    biometricEnabled = settings.vaultBiometricEnabled,
                    vaultItems = vaultItems,
                    onPlayStream = { u, t, ua, ref -> viewModel.playDirectUrl(u, t, ua, ref) },
                    onAddServer = viewModel::addNetworkServer,
                    onDeleteServer = viewModel::deleteNetworkServer,
                    onBrowseServer = viewModel::browseNetworkServer,
                    onScanDlna = viewModel::scanDlnaDevices,
                    onCastDlna = viewModel::castToDlna,
                    onStopDlna = viewModel::stopDlna,
                    onSetVaultPin = viewModel::setVaultPin,
                    onVerifyVaultPin = viewModel::unlockVault,
                    onBiometricUnlocked = viewModel::unlockVaultBiometric,
                    onLockVault = viewModel::lockVault,
                    onHideUriInVault = viewModel::hideUriInVault,
                    onPlayVaultItem = viewModel::playVaultVideo,
                    onRestoreVaultItem = viewModel::restoreVaultItem,
                    onDeleteVaultItem = viewModel::deleteVaultItem
                )

                PlayerTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    updateState = updateState,
                    backupStatus = backupStatus,
                    onCheckAppUpdate = {
                        dismissUpdateDialog = false
                        viewModel.checkForAppUpdate(manual = true)
                    },
                    onStartAppUpdate = viewModel::startAppUpdate,
                    onCancelAppUpdate = viewModel::cancelAppUpdate,
                    onThemeChanged = viewModel::setThemeMode,
                    onUpdateSettings = viewModel::updateSettings,
                    onUpdateWidgetConfig = viewModel::updateWidgetConfig,
                    onGoogleAccountPicked = viewModel::setGoogleAccountEmail,
                    onBuildCatalogText = viewModel::buildAudioCatalogText,
                    onBackupAudioToTree = viewModel::backupAudioToDriveTree,
                    onRestoreAudioFromTree = viewModel::restoreAudioFromDriveTree,
                    onClearWatchHistory = viewModel::clearWatchHistory,
                    onOpenFolderManager = {
                        folderManagerInitialTab = 0
                        showFolderManager = true
                    }
                )
            }
        }
    }

    val availableUpdate = updateState as? com.abuhaiba.player.updater.UpdateCheckState.Available
    if (availableUpdate != null && !dismissUpdateDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { dismissUpdateDialog = true },
            title = { Text("يتوفر تحديث جديد (${availableUpdate.info.versionName})") },
            text = { Text(availableUpdate.info.releaseNotes.take(300)) },
            confirmButton = {
                androidx.compose.material3.Button(onClick = {
                    dismissUpdateDialog = true
                    currentTab = PlayerTab.SETTINGS
                    viewModel.startAppUpdate(availableUpdate.info)
                }) { Text("تحديث الآن") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { dismissUpdateDialog = true }) { Text("لاحقاً") }
            }
        )
    }

    if (showNowPlaying) {
        NowPlayingDialog(
            state = audioState,
            settings = settings,
            bookmarks = trackBookmarks,
            loops = trackLoops,
            exportProgress = exportProgress,
            onDismiss = { showNowPlaying = false },
            onTogglePlayPause = viewModel.audioPlayer::togglePlayPause,
            onSeek = viewModel.audioPlayer::seekTo,
            onNext = viewModel.audioPlayer::playNext,
            onPrev = viewModel.audioPlayer::playPrevious,
            onToggleShuffle = viewModel.audioPlayer::toggleShuffle,
            onCycleRepeat = viewModel.audioPlayer::cycleRepeatMode,
            onSetSpeedAndPitch = viewModel.audioPlayer::setSpeedAndPitch,
            onSetReverb = { enabled -> viewModel.audioPlayer.setReverb(enabled) },
            onToggleSlowedReverb = viewModel.audioPlayer::toggleSlowedReverbPreset,
            onApplyEq = viewModel::applyEqualizer,
            onSetSleepTimerMinutes = viewModel.audioPlayer::setSleepTimerMinutes,
            onSetSleepEndOfTrack = viewModel.audioPlayer::setSleepAtEndOfTrack,
            onCycleAudioBoost = viewModel.audioPlayer::cycleAudioBoost,
            onPickLrc = viewModel::loadLyricsFromUri,
            onSaveBookmark = viewModel::saveBookmark,
            onDeleteBookmark = viewModel::deleteBookmark,
            onMarkLoopStart = viewModel.audioPlayer::markLoopStart,
            onSaveLoop = viewModel::saveLoop,
            onActivateLoop = viewModel.audioPlayer::setActiveLoop,
            onDeleteLoop = viewModel::deleteLoop,
            onExportClip = { sMs, eMs, spd, pt, rev, name ->
                audioState.currentTrack?.let { tr ->
                    viewModel.exportAudioClip(tr, sMs, eMs, spd, pt, rev, name)
                }
            },
            onChangePlayerStyle = viewModel::setPlayerStyle,
            onChangeVisualizerStyle = viewModel::setVisualizerStyle,
            onToggleHideAlbumArt = viewModel::toggleHideAlbumArt,
            onSelectArtist = { artist ->
                selectedArtistFilter = artist
                currentTab = PlayerTab.AUDIO
            },
            onOpenSoundPanel = { showSoundPanel = true },
            onOpenFloatingWindow = { showFloatingWindow = true }
        )
    }

    if (showFloatingWindow && audioState.currentTrack != null) {
        FloatingPlaybackWindow(
            state = audioState,
            hideAlbumArt = settings.hideAlbumArt,
            onDismiss = { showFloatingWindow = false },
            onExpandFull = {
                showFloatingWindow = false
                showNowPlaying = true
            },
            onOpenSoundPanel = { showSoundPanel = true },
            onTogglePlayPause = viewModel.audioPlayer::togglePlayPause,
            onSeek = viewModel.audioPlayer::seekTo,
            onNext = viewModel.audioPlayer::playNext,
            onPrev = viewModel.audioPlayer::playPrevious,
            onToggleShuffle = viewModel.audioPlayer::toggleShuffle,
            onCycleRepeat = viewModel.audioPlayer::cycleRepeatMode
        )
    }

    if (showSoundPanel) {
        SoundPanelDialog(
            state = audioState,
            onDismiss = { showSoundPanel = false },
            onApplyEq = viewModel::applyEqualizer,
            onSetSpeedAndPitch = viewModel.audioPlayer::setSpeedAndPitch,
            onSetReverb = { enabled, preset -> viewModel.audioPlayer.setReverb(enabled, preset) },
            onToggleSlowedReverb = viewModel.audioPlayer::toggleSlowedReverbPreset,
            onReattachVisualizer = viewModel.audioPlayer::reattachVisualizer
        )
    }

    if (showFolderManager) {
        val hasPin = !settings.hiddenAudioPinHash.isNullOrBlank()
        var folderUnlocked by rememberSaveable(showFolderManager) { mutableStateOf(!hasPin) }
        if (!folderUnlocked) {
            var pinText by remember { mutableStateOf("") }
            var pinErr by remember { mutableStateOf(false) }
            val activity = context as? FragmentActivity
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showFolderManager = false },
                title = { Text("حماية المجلدات والفيديوهات المخفية 🔒") },
                text = {
                    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        Text("أدخل الرقم السري لفتح إدارة المجلدات المخفية:")
                        androidx.compose.material3.OutlinedTextField(
                            value = pinText,
                            onValueChange = { pinText = it.filter { c -> c.isDigit() }.take(8); pinErr = false },
                            label = { Text("الرقم السري (PIN)") },
                            singleLine = true,
                            isError = pinErr,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                            )
                        )
                        if (pinErr) {
                            Text("الرقم السري غير صحيح", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(onClick = {
                        if (viewModel.verifyHiddenAudioPin(pinText)) {
                            folderUnlocked = true
                        } else {
                            pinErr = true
                        }
                    }) { Text("فتح") }
                },
                dismissButton = {
                    androidx.compose.foundation.layout.Row {
                        if (settings.vaultBiometricEnabled && activity != null) {
                            androidx.compose.material3.TextButton(onClick = {
                                val executor = ContextCompat.getMainExecutor(activity)
                                val prompt = androidx.biometric.BiometricPrompt(
                                    activity,
                                    executor,
                                    object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                                        override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                                            folderUnlocked = true
                                        }
                                    }
                                )
                                val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                                    .setTitle("فتح المجلدات المخفية")
                                    .setSubtitle("استخدم بصمة الإصبع للوصول")
                                    .setNegativeButtonText("إلغاء")
                                    .build()
                                prompt.authenticate(info)
                            }) { Text("البصمة") }
                        }
                        androidx.compose.material3.TextButton(onClick = { showFolderManager = false }) { Text("إلغاء") }
                    }
                }
            )
        } else {
            com.abuhaiba.player.ui.components.FolderFilterDialog(
                initialTab = folderManagerInitialTab,
                audioTracks = audioTracks,
                videos = videos,
                hiddenAudioFolders = hiddenAudioFolders,
                hiddenVideoFolders = hiddenVideoFolders,
                onToggleAudioFolder = viewModel::toggleHiddenAudioFolder,
                onToggleVideoFolder = viewModel::toggleHiddenVideoFolder,
                onHideCallRecordings = viewModel::hideCallRecordingFolders,
                onDismiss = { showFolderManager = false }
            )
        }
    }
}
