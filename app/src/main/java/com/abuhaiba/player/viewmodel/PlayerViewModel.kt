package com.abuhaiba.player.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abuhaiba.player.AbuHaibaPlayerApp
import com.abuhaiba.player.audio.AudioClipProcessor
import com.abuhaiba.player.audio.AudioUiState
import com.abuhaiba.player.data.AppSettings
import com.abuhaiba.player.data.AudioPlaylist
import com.abuhaiba.player.data.AudioTrackItem
import com.abuhaiba.player.data.BackupManager
import com.abuhaiba.player.data.DeviceMediaScanner
import com.abuhaiba.player.data.DlnaDevice
import com.abuhaiba.player.data.EpgProgramme
import com.abuhaiba.player.data.EqualizerState
import com.abuhaiba.player.data.IptvChannel
import com.abuhaiba.player.data.IptvPlaylistSource
import com.abuhaiba.player.data.IptvSourceType
import com.abuhaiba.player.data.NavBarStyle
import com.abuhaiba.player.data.NetworkFileEntry
import com.abuhaiba.player.data.NetworkProtocol
import com.abuhaiba.player.data.NetworkServer
import com.abuhaiba.player.data.PlaybackQueueItem
import com.abuhaiba.player.data.PlaybackRequest
import com.abuhaiba.player.data.PlayerScreenStyle
import com.abuhaiba.player.data.PodcastEpisode
import com.abuhaiba.player.data.PodcastFeed
import com.abuhaiba.player.data.RadioStation
import com.abuhaiba.player.data.ResumeEntry
import com.abuhaiba.player.data.ThemeMode
import com.abuhaiba.player.data.TrackBookmark
import com.abuhaiba.player.data.TrackLoop
import com.abuhaiba.player.data.VaultItem
import com.abuhaiba.player.data.VideoItem
import com.abuhaiba.player.data.VisualizerStyle
import com.abuhaiba.player.data.WidgetConfig
import com.abuhaiba.player.dlna.DlnaManager
import com.abuhaiba.player.iptv.EpgParser
import com.abuhaiba.player.iptv.M3uParser
import com.abuhaiba.player.iptv.XtreamClient
import com.abuhaiba.player.network.NetworkBrowserClient
import com.abuhaiba.player.BuildConfig
import com.abuhaiba.player.network.PodcastRssParser
import com.abuhaiba.player.updater.AppUpdateInfo
import com.abuhaiba.player.updater.AppUpdater
import com.abuhaiba.player.updater.UpdateCheckState
import com.abuhaiba.player.vault.VaultManager
import com.abuhaiba.player.widget.PlayerWidgetProvider
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AbuHaibaPlayerApp
    private val repository = app.repository
    val audioPlayer = app.audioPlayer

    val settings: StateFlow<AppSettings> = repository.settings
    val resumeEntries: StateFlow<List<ResumeEntry>> = repository.resumeEntries
    val videoFavorites: StateFlow<Set<String>> = repository.videoFavorites
    val audioFavorites: StateFlow<Set<String>> = repository.audioFavorites
    val iptvFavorites: StateFlow<Set<String>> = repository.iptvFavorites
    val iptvSources: StateFlow<List<IptvPlaylistSource>> = repository.iptvSources
    val iptvChannels: StateFlow<List<IptvChannel>> = repository.iptvChannels
    val epgProgrammes: StateFlow<List<EpgProgramme>> = repository.epgProgrammes
    val audioPlaylists: StateFlow<List<AudioPlaylist>> = repository.audioPlaylists
    val radioStations: StateFlow<List<RadioStation>> = repository.radioStations
    val podcastFeeds: StateFlow<List<PodcastFeed>> = repository.podcastFeeds
    val networkServers: StateFlow<List<NetworkServer>> = repository.networkServers
    val recentStreams: StateFlow<List<String>> = repository.recentStreams
    val trackBookmarks: StateFlow<List<TrackBookmark>> = repository.trackBookmarks
    val trackLoops: StateFlow<List<TrackLoop>> = repository.trackLoops
    val hiddenAudioIds: StateFlow<Set<String>> = repository.hiddenAudioIds
    val hiddenVideoIds: StateFlow<Set<String>> = repository.hiddenVideoIds
    val hiddenAudioFolders: StateFlow<Set<String>> = repository.hiddenAudioFolders
    val hiddenVideoFolders: StateFlow<Set<String>> = repository.hiddenVideoFolders
    val audioState: StateFlow<AudioUiState> = audioPlayer.state

    private val _exportProgress = MutableStateFlow<Float?>(null)
    val exportProgress: StateFlow<Float?> = _exportProgress.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    private val _videos = MutableStateFlow<List<VideoItem>>(emptyList())
    val videos: StateFlow<List<VideoItem>> = _videos.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val audioTracks: StateFlow<List<AudioTrackItem>> = _audioTracks.asStateFlow()

    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    private val _isLoadingIptv = MutableStateFlow(false)
    val isLoadingIptv: StateFlow<Boolean> = _isLoadingIptv.asStateFlow()

    private val _podcastEpisodes = MutableStateFlow<List<PodcastEpisode>>(emptyList())
    val podcastEpisodes: StateFlow<List<PodcastEpisode>> = _podcastEpisodes.asStateFlow()

    private val _networkFiles = MutableStateFlow<List<NetworkFileEntry>>(emptyList())
    val networkFiles: StateFlow<List<NetworkFileEntry>> = _networkFiles.asStateFlow()

    private val _dlnaDevices = MutableStateFlow<List<DlnaDevice>>(emptyList())
    val dlnaDevices: StateFlow<List<DlnaDevice>> = _dlnaDevices.asStateFlow()

    private val _isScanningDlna = MutableStateFlow(false)
    val isScanningDlna: StateFlow<Boolean> = _isScanningDlna.asStateFlow()

    private val _vaultItems = MutableStateFlow<List<VaultItem>>(emptyList())
    val vaultItems: StateFlow<List<VaultItem>> = _vaultItems.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    init {
        checkForAppUpdate(manual = false)
    }

    fun refreshLocalMedia() {
        viewModelScope.launch {
            _videos.value = DeviceMediaScanner.scanVideos(app)
            _audioTracks.value = DeviceMediaScanner.scanAudio(app)
        }
    }

    // ---- VIDEO PLAYBACK ----
    fun playVideo(item: VideoItem, allVideos: List<VideoItem>) {
        val resumeMs = if (settings.value.autoResumeWatching) {
            repository.getResumePosition(item.id)
        } else 0L
        val queue = allVideos.map {
            PlaybackQueueItem(it.id, it.title, it.uriString, isLive = false)
        }
        val idx = queue.indexOfFirst { it.key == item.id }.coerceAtLeast(0)
        _activePlayback.value = PlaybackRequest(
            key = item.id,
            title = item.title,
            uriString = item.uriString,
            startPositionMs = resumeMs,
            queue = queue,
            queueIndex = idx
        )
    }

    fun playResumeEntry(entry: ResumeEntry) {
        _activePlayback.value = PlaybackRequest(
            key = entry.key,
            title = entry.title,
            uriString = entry.uriString,
            startPositionMs = entry.positionMs,
            userAgent = entry.userAgent,
            referer = entry.referer,
            isLive = entry.isLive
        )
    }

    fun playDirectUrl(url: String, title: String = "", userAgent: String? = null, referer: String? = null, isLive: Boolean = false) {
        val clean = url.trim()
        if (clean.isEmpty()) {
            toast("أدخل رابط بث صحيح أولاً")
            return
        }
        repository.addRecentStream(clean)
        val displayTitle = title.ifBlank { clean.substringAfterLast('/').substringBefore('?').ifBlank { "بث مباشر" } }
        val lower = clean.lowercase()
        val isAudioOnly = lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".flac") ||
            lower.endsWith(".wav") || lower.endsWith(".ogg") || lower.endsWith(".opus") || lower.endsWith(".aac")
        if (isAudioOnly) {
            audioPlayer.playTrack(
                AudioTrackItem(
                    id = "stream_${clean.hashCode()}",
                    uriString = clean,
                    path = "",
                    title = displayTitle,
                    artist = "بث مباشر",
                    album = "أونلاين",
                    folderName = "بث",
                    durationMs = 0L,
                    sizeBytes = 0L,
                    isLiveStream = isLive
                )
            )
            return
        }
        val resumeMs = if (!isLive && settings.value.autoResumeWatching) {
            repository.getResumePosition("url_${clean.hashCode()}")
        } else 0L
        _activePlayback.value = PlaybackRequest(
            key = "url_${clean.hashCode()}",
            title = displayTitle,
            uriString = clean,
            startPositionMs = resumeMs,
            userAgent = userAgent?.ifBlank { null } ?: settings.value.defaultUserAgent,
            referer = referer?.ifBlank { null },
            isLive = isLive || lower.contains(".m3u8") || lower.startsWith("rtsp://")
        )
    }

    fun playIptvChannel(channel: IptvChannel, siblings: List<IptvChannel>) {
        val queue = siblings.map {
            PlaybackQueueItem(it.id, it.name, it.streamUrl, it.userAgent, it.referer, !it.isVod)
        }
        val idx = queue.indexOfFirst { it.key == channel.id }.coerceAtLeast(0)
        val resumeMs = if (channel.isVod && settings.value.autoResumeWatching) {
            repository.getResumePosition(channel.id)
        } else 0L
        _activePlayback.value = PlaybackRequest(
            key = channel.id,
            title = channel.name,
            uriString = channel.streamUrl,
            startPositionMs = resumeMs,
            userAgent = channel.userAgent ?: settings.value.defaultUserAgent,
            referer = channel.referer,
            isLive = !channel.isVod,
            queue = queue,
            queueIndex = idx
        )
    }

    fun playVaultVideo(item: VaultItem) {
        _activePlayback.value = PlaybackRequest(
            key = "vault_${item.fileName}",
            title = item.displayName,
            uriString = Uri.fromFile(java.io.File(item.path)).toString(),
            isLive = false
        )
    }

    fun closeVideoPlayer() {
        _activePlayback.value = null
    }

    fun switchToQueueIndex(index: Int) {
        val req = _activePlayback.value ?: return
        val next = req.queue.getOrNull(index) ?: return
        _activePlayback.value = req.copy(
            key = next.key,
            title = next.title,
            uriString = next.uriString,
            startPositionMs = if (!next.isLive && settings.value.autoResumeWatching) repository.getResumePosition(next.key) else 0L,
            userAgent = next.userAgent,
            referer = next.referer,
            isLive = next.isLive,
            queueIndex = index
        )
    }

    fun saveWatchProgress(key: String, title: String, uri: String, posMs: Long, durMs: Long, isLive: Boolean, ua: String?, ref: String?) {
        if (isLive || posMs < 3000L) return
        repository.saveResumePosition(ResumeEntry(key, title, uri, posMs, durMs, isLive, ua, ref))
    }

    fun toggleVideoFavorite(id: String) = repository.toggleVideoFavorite(id)
    fun toggleAudioFavorite(id: String) = repository.toggleAudioFavorite(id)
    fun toggleIptvFavorite(id: String) = repository.toggleIptvFavorite(id)
    fun clearWatchHistory() {
        repository.clearWatchHistory()
        toast("تم مسح سجل استكمال المشاهدة")
    }

    // ---- AUDIO ----
    fun playAudio(track: AudioTrackItem, queue: List<AudioTrackItem>) = audioPlayer.playTrack(track, queue)
    fun playRadio(station: RadioStation) {
        audioPlayer.playTrack(
            AudioTrackItem(
                id = "radio_${station.id}",
                uriString = station.streamUrl,
                path = "",
                title = station.name,
                artist = station.category,
                album = "راديو مباشر",
                folderName = "راديو",
                durationMs = 0L,
                sizeBytes = 0L,
                albumArtUri = station.logoUrl,
                isLiveStream = true
            )
        )
    }
    fun playPodcastEpisode(ep: PodcastEpisode) {
        audioPlayer.playTrack(
            AudioTrackItem(
                id = "pod_${ep.id}",
                uriString = ep.audioUrl,
                path = "",
                title = ep.title,
                artist = ep.feedTitle,
                album = ep.pubDate,
                folderName = "بودكاست",
                durationMs = 0L,
                sizeBytes = 0L,
                albumArtUri = ep.imageUrl,
                isLiveStream = false
            )
        )
    }
    fun createAudioPlaylist(name: String) {
        val pl = AudioPlaylist(UUID.randomUUID().toString(), name.trim().ifBlank { "قائمة جديدة" })
        repository.saveAudioPlaylists(listOf(pl) + audioPlaylists.value)
        toast("تم إنشاء القائمة: ${pl.name}")
    }
    fun deleteAudioPlaylist(id: String) = repository.saveAudioPlaylists(audioPlaylists.value.filterNot { it.id == id })
    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        repository.saveAudioPlaylists(
            audioPlaylists.value.map {
                if (it.id == playlistId && trackId !in it.trackIds) it.copy(trackIds = it.trackIds + trackId) else it
            }
        )
        toast("تمت الإضافة للقائمة")
    }
    fun applyEqualizer(eq: EqualizerState) = audioPlayer.applyEqualizer(eq)
    fun loadLyricsFromUri(uri: Uri) {
        runCatching {
            val content = app.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            audioPlayer.setCustomLyrics(content)
            toast("تم تحميل كلمات الأغنية (LRC)")
        }
    }

    // ---- IPTV & EPG ----
    fun addM3uUrlPlaylist(name: String, url: String, epgUrl: String) {
        viewModelScope.launch {
            _isLoadingIptv.value = true
            val id = UUID.randomUUID().toString()
            val res = M3uParser.fetchAndParseUrl(id, url, settings.value.defaultUserAgent)
            _isLoadingIptv.value = false
            res.onSuccess { channels ->
                val src = IptvPlaylistSource(id, name.ifBlank { "قائمة IPTV" }, IptvSourceType.M3U_URL, url = url, epgUrl = epgUrl)
                repository.upsertIptvSource(src, channels)
                toast("تمت إضافة ${channels.size} قناة بنجاح")
                if (epgUrl.isNotBlank()) refreshEpg(epgUrl)
            }.onFailure { err ->
                toast(err.localizedMessage ?: "تعذر تحميل قائمة M3U")
            }
        }
    }

    fun importLocalM3u(name: String, uri: Uri) {
        viewModelScope.launch {
            _isLoadingIptv.value = true
            runCatching {
                val content = app.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val id = UUID.randomUUID().toString()
                val channels = M3uParser.parseContent(id, content)
                if (channels.isEmpty()) throw IllegalStateException("لم يتم العثور على قنوات صالحة داخل الملف")
                val src = IptvPlaylistSource(id, name.ifBlank { "ملف M3U محلي" }, IptvSourceType.M3U_LOCAL)
                repository.upsertIptvSource(src, channels)
                toast("تم استيراد ${channels.size} قناة من الملف المحلي")
            }.onFailure { err ->
                toast(err.localizedMessage ?: "تعذر قراءة ملف M3U")
            }
            _isLoadingIptv.value = false
        }
    }

    fun addXtreamAccount(name: String, serverUrl: String, user: String, pass: String, epgUrl: String) {
        viewModelScope.launch {
            _isLoadingIptv.value = true
            val id = UUID.randomUUID().toString()
            val res = XtreamClient.fetchLiveAndVod(id, serverUrl, user, pass)
            _isLoadingIptv.value = false
            res.onSuccess { channels ->
                val effectiveEpg = epgUrl.ifBlank {
                    "${serverUrl.trimEnd('/')}/xmltv.php?username=$user&password=$pass"
                }
                val src = IptvPlaylistSource(
                    id = id,
                    name = name.ifBlank { "Xtream IPTV" },
                    type = IptvSourceType.XTREAM,
                    serverUrl = serverUrl,
                    username = user,
                    password = pass,
                    epgUrl = effectiveEpg
                )
                repository.upsertIptvSource(src, channels)
                toast("تم جلب ${channels.size} قناة وفيلم بنجاح")
                refreshEpg(effectiveEpg)
            }.onFailure { err ->
                toast(err.localizedMessage ?: "فشل الاتصال بخادم Xtream")
            }
        }
    }

    fun refreshIptvSource(source: IptvPlaylistSource) {
        when (source.type) {
            IptvSourceType.M3U_URL -> addM3uUrlPlaylist(source.name, source.url, source.epgUrl)
            IptvSourceType.XTREAM -> addXtreamAccount(source.name, source.serverUrl, source.username, source.password, source.epgUrl)
            IptvSourceType.M3U_LOCAL -> toast("أعد استيراد الملف المحلي لتحديثه")
        }
    }

    fun deleteIptvSource(id: String) {
        repository.deleteIptvSource(id)
        toast("تم حذف قائمة IPTV")
    }

    fun refreshEpg(url: String) {
        viewModelScope.launch {
            EpgParser.fetchAndParse(url)
                .onSuccess {
                    repository.updateEpgProgrammes(it)
                    toast("تم تحديث دليل البرامج EPG (${it.size} برنامج)")
                }
                .onFailure { toast("تعذر تحميل دليل EPG") }
        }
    }

    // ---- RADIO & PODCASTS ----
    fun addRadioStation(name: String, url: String, category: String) {
        val next = listOf(RadioStation(UUID.randomUUID().toString(), name.trim(), url.trim(), category.ifBlank { "راديو" })) + radioStations.value
        repository.saveRadioStations(next)
        toast("تمت إضافة المحطة")
    }

    fun deleteRadioStation(id: String) = repository.saveRadioStations(radioStations.value.filterNot { it.id == id })

    fun addPodcastFeed(feedUrl: String) {
        viewModelScope.launch {
            PodcastRssParser.fetchEpisodes(feedUrl)
                .onSuccess { (title, episodes) ->
                    val feed = PodcastFeed(UUID.randomUUID().toString(), title, feedUrl.trim(), episodes.firstOrNull()?.imageUrl)
                    repository.savePodcastFeeds(listOf(feed) + podcastFeeds.value)
                    _podcastEpisodes.value = episodes
                    toast("تمت إضافة البودكاست: $title (${episodes.size} حلقة)")
                }
                .onFailure { err -> toast(err.localizedMessage ?: "تعذر قراءة رابط RSS") }
        }
    }

    fun openPodcastFeed(feed: PodcastFeed) {
        viewModelScope.launch {
            PodcastRssParser.fetchEpisodes(feed.feedUrl)
                .onSuccess { (_, eps) -> _podcastEpisodes.value = eps }
                .onFailure { toast("تعذر جلب حلقات البودكاست") }
        }
    }

    // ---- NETWORK BROWSER ----
    fun addNetworkServer(name: String, protocol: NetworkProtocol, url: String, user: String, pass: String) {
        val server = NetworkServer(UUID.randomUUID().toString(), name.ifBlank { protocol.label }, protocol, url.trim(), user, pass)
        repository.saveNetworkServers(listOf(server) + networkServers.value)
        toast("تم حفظ الخادم")
    }

    fun deleteNetworkServer(id: String) = repository.saveNetworkServers(networkServers.value.filterNot { it.id == id })

    fun browseNetworkServer(server: NetworkServer, folderUrl: String = server.url) {
        viewModelScope.launch {
            NetworkBrowserClient.browse(server, folderUrl)
                .onSuccess { _networkFiles.value = it }
                .onFailure { err -> toast(err.localizedMessage ?: "تعذر تصفح الخادم") }
        }
    }

    // ---- DLNA CAST ----
    fun scanDlnaDevices() {
        viewModelScope.launch {
            _isScanningDlna.value = true
            val found = DlnaManager.discoverDevices()
            _dlnaDevices.value = found
            _isScanningDlna.value = false
            toast(if (found.isNotEmpty()) "تم العثور على ${found.size} شاشة ذكية" else "لم يتم العثور على شاشات DLNA على نفس الشبكة")
        }
    }

    fun castToDlna(device: DlnaDevice, url: String, title: String) {
        viewModelScope.launch {
            DlnaManager.castStreamUrl(device, url, title)
                .onSuccess { toast(it) }
                .onFailure { err -> toast(err.localizedMessage ?: "تعذر البث إلى الشاشة") }
        }
    }

    fun stopDlna(device: DlnaDevice) {
        viewModelScope.launch {
            DlnaManager.stopCasting(device)
            toast("تم إيقاف البث على ${device.name}")
        }
    }

    // ---- VAULT ----
    fun setVaultPin(pin: String) {
        repository.updateSettings { it.copy(vaultPinHash = VaultManager.hashPin(pin)) }
        _isVaultUnlocked.value = true
        refreshVault()
        toast("تم تأمين الخزنة برمز PIN")
    }
    fun unlockVault(pin: String): Boolean {
        val ok = VaultManager.verifyPin(pin, settings.value.vaultPinHash)
        if (ok) {
            _isVaultUnlocked.value = true
            refreshVault()
        }
        return ok
    }
    fun unlockVaultBiometric() {
        _isVaultUnlocked.value = true
        refreshVault()
    }
    fun lockVault() { _isVaultUnlocked.value = false }
    fun refreshVault() {
        viewModelScope.launch { _vaultItems.value = VaultManager.listItems(app) }
    }
    fun hideUriInVault(uri: Uri, name: String, isVideo: Boolean) {
        viewModelScope.launch {
            VaultManager.hideUri(app, uri, name, isVideo)
                .onSuccess {
                    refreshVault()
                    toast("تم إخفاء الملف داخل الخزنة")
                }
                .onFailure { err -> toast(err.localizedMessage ?: "تعذر الإخفاء") }
        }
    }
    fun restoreVaultItem(item: VaultItem) {
        viewModelScope.launch {
            VaultManager.restoreItem(app, item)
                .onSuccess {
                    refreshVault()
                    refreshLocalMedia()
                    toast("تمت الاستعادة إلى المعرض")
                }
        }
    }
    fun deleteVaultItem(item: VaultItem) {
        viewModelScope.launch {
            VaultManager.deleteItem(item)
            refreshVault()
            toast("تم حذف الملف")
        }
    }

    // ---- AUDIO STUDIO, BOOKMARKS, LOOPS, HIDDEN & BACKUP ----
    fun saveBookmark(bookmark: TrackBookmark) {
        repository.upsertBookmark(bookmark)
        toast("تم حفظ اللحظة المميزة ⭐")
    }

    fun deleteBookmark(id: String) = repository.deleteBookmark(id)

    fun saveLoop(loop: TrackLoop) {
        repository.upsertLoop(loop)
        toast("تم حفظ مقطع التكرار 🔁")
    }

    fun deleteLoop(id: String) {
        if (audioState.value.activeLoop?.id == id) {
            audioPlayer.setActiveLoop(null)
        }
        repository.deleteLoop(id)
    }

    fun toggleHiddenAudio(id: String) {
        repository.toggleHiddenAudio(id)
        val isNowHidden = id in repository.hiddenAudioIds.value
        toast(if (isNowHidden) "تم إخفاء المقطع من القائمة" else "تم إظهار المقطع في القائمة")
    }

    fun toggleHiddenVideo(id: String) {
        repository.toggleHiddenVideo(id)
        val isNowHidden = id in repository.hiddenVideoIds.value
        toast(if (isNowHidden) "تم إخفاء الفيديو من القائمة" else "تم إظهار الفيديو في القائمة")
    }

    fun toggleHiddenAudioFolder(folderName: String) {
        repository.toggleHiddenAudioFolder(folderName)
        val isNowHidden = folderName in repository.hiddenAudioFolders.value
        toast(if (isNowHidden) "تم إخفاء مجلد $folderName" else "تم إظهار مجلد $folderName")
    }

    fun toggleHiddenVideoFolder(folderName: String) {
        repository.toggleHiddenVideoFolder(folderName)
        val isNowHidden = folderName in repository.hiddenVideoFolders.value
        toast(if (isNowHidden) "تم إخفاء مجلد الفيديو $folderName" else "تم إظهار مجلد الفيديو $folderName")
    }

    fun hideCallRecordingFolders() {
        val keywords = listOf("call", "record", "voice note", "voicenote", "مكالم", "تسجيل")
        fun isNoiseFolder(name: String): Boolean {
            val lower = name.lowercase()
            return keywords.any { lower.contains(it) }
        }
        val audioMatches = audioTracks.value.map { it.folderName }.distinct().filter(::isNoiseFolder)
        val videoMatches = videos.value.map { it.folderName }.distinct().filter(::isNoiseFolder)
        val newAudio = repository.hiddenAudioFolders.value + audioMatches
        val newVideo = repository.hiddenVideoFolders.value + videoMatches
        val addedCount = (newAudio.size - repository.hiddenAudioFolders.value.size) +
            (newVideo.size - repository.hiddenVideoFolders.value.size)
        if (addedCount > 0) {
            repository.setHiddenAudioFolders(newAudio)
            repository.setHiddenVideoFolders(newVideo)
            toast("تم إخفاء $addedCount مجلد تسجيلات/مكالمات تلقائياً")
        } else {
            toast("لا توجد مجلدات تسجيلات أو مكالمات ظاهرة لإخفائها")
        }
    }

    fun exportAudioClip(
        track: AudioTrackItem,
        startMs: Long,
        endMs: Long,
        speed: Float,
        pitch: Float,
        reverb: Boolean,
        outputName: String
    ) {
        if (_exportProgress.value != null) return
        viewModelScope.launch {
            _exportProgress.value = 0.01f
            AudioClipProcessor.exportClip(
                context = app,
                sourceUri = Uri.parse(track.uriString),
                startMs = startMs,
                endMs = endMs,
                speed = speed,
                pitch = pitch,
                reverbEnabled = reverb,
                outputBaseName = outputName
            ) { p ->
                _exportProgress.value = p
            }.onSuccess { res ->
                _exportProgress.value = null
                refreshLocalMedia()
                toast("تم حفظ المقطع المستقل: ${res.fileName}")
            }.onFailure { err ->
                _exportProgress.value = null
                toast(err.localizedMessage ?: "تعذر معالجة المقطع")
            }
        }
    }

    fun buildAudioCatalogText(): String =
        BackupManager.buildTrackCatalogText(
            tracks = _audioTracks.value,
            playlists = audioPlaylists.value,
            accountEmail = settings.value.googleAccountEmail
        )

    fun backupAudioToDriveTree(treeUri: Uri) {
        viewModelScope.launch {
            val tracks = _audioTracks.value
            if (tracks.isEmpty()) {
                toast("لا توجد ملفات صوتية للنسخ الاحتياطي")
                return@launch
            }
            _backupStatus.value = "جاري نسخ ${tracks.size} ملف..."
            BackupManager.backupTracksToTreeUri(
                context = app,
                treeUri = treeUri,
                tracks = tracks,
                playlists = audioPlaylists.value,
                accountEmail = settings.value.googleAccountEmail
            ) { done, total ->
                _backupStatus.value = "جاري النسخ: $done / $total"
            }.onSuccess { count ->
                _backupStatus.value = null
                toast("تم نسخ $count ملف + قائمة الأسماء بنجاح")
            }.onFailure { err ->
                _backupStatus.value = null
                toast(err.localizedMessage ?: "تعذر النسخ الاحتياطي")
            }
        }
    }

    fun restoreAudioFromDriveTree(treeUri: Uri) {
        viewModelScope.launch {
            _backupStatus.value = "جاري استعادة الملفات..."
            BackupManager.restoreTracksFromTreeUri(app, treeUri) { done, total ->
                _backupStatus.value = "جاري الاستعادة: $done / $total"
            }.onSuccess { count ->
                _backupStatus.value = null
                refreshLocalMedia()
                toast("تمت استعادة $count ملف صوتي")
            }.onFailure { err ->
                _backupStatus.value = null
                toast(err.localizedMessage ?: "تعذر الاستعادة")
            }
        }
    }

    fun setPlayerStyle(style: PlayerScreenStyle) = repository.updateSettings { it.copy(playerStyle = style) }
    fun setNavBarStyle(style: NavBarStyle) = repository.updateSettings { it.copy(navBarStyle = style) }
    fun setVisualizerStyle(style: VisualizerStyle) = repository.updateSettings { it.copy(visualizerStyle = style) }
    fun setVisualizerEnabled(enabled: Boolean) = repository.updateSettings { it.copy(visualizerEnabled = enabled) }
    fun setDynamicColorEnabled(enabled: Boolean) = repository.updateSettings { it.copy(dynamicColorEnabled = enabled) }
    fun toggleHideAlbumArt() {
        repository.updateSettings { it.copy(hideAlbumArt = !it.hideAlbumArt) }
        PlayerWidgetProvider.refreshAll(app)
    }
    fun setHiddenAudioPin(pin: String?) {
        repository.updateSettings {
            it.copy(hiddenAudioPinHash = pin?.takeIf { p -> p.length >= 4 }?.let { p -> VaultManager.hashPin(p) })
        }
        toast(if (pin.isNullOrBlank()) "تم إلغاء قفل الصوتيات المخفية" else "تم تأمين الصوتيات المخفية برقم سري 🔒")
    }
    fun verifyHiddenAudioPin(pin: String): Boolean =
        VaultManager.verifyPin(pin, settings.value.hiddenAudioPinHash)
    fun setGoogleAccountEmail(email: String?) {
        repository.updateSettings { it.copy(googleAccountEmail = email) }
        if (!email.isNullOrBlank()) toast("تم ربط الحساب: $email")
    }
    fun updateWidgetConfig(config: WidgetConfig) {
        repository.updateSettings { it.copy(widgetConfig = config) }
        PlayerWidgetProvider.refreshAll(app)
        toast("تم تحديث شكل ولون الويدجت")
    }

    // ---- SETTINGS ----
    fun setThemeMode(mode: ThemeMode) = repository.updateSettings { it.copy(themeMode = mode) }
    fun updateSettings(transform: (AppSettings) -> AppSettings) = repository.updateSettings(transform)

    fun checkForAppUpdate(manual: Boolean = true) {
        if (_updateState.value is UpdateCheckState.Checking ||
            _updateState.value is UpdateCheckState.Downloading
        ) return
        viewModelScope.launch {
            _updateState.value = UpdateCheckState.Checking
            AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
                .onSuccess { info ->
                    if (info != null) {
                        _updateState.value = UpdateCheckState.Available(info)
                        if (manual) toast("يتوفر تحديث جديد: ${info.versionName}")
                    } else {
                        _updateState.value = UpdateCheckState.UpToDate
                        if (manual) toast("لديك أحدث إصدار بالفعل (${BuildConfig.VERSION_NAME})")
                    }
                }
                .onFailure { err ->
                    _updateState.value = UpdateCheckState.Error(err.localizedMessage ?: "تعذر التحقق من التحديثات")
                    if (manual) toast(err.localizedMessage ?: "تعذر التحقق من التحديثات")
                }
        }
    }

    fun startAppUpdate(info: AppUpdateInfo) {
        if (_updateState.value is UpdateCheckState.Downloading) return
        viewModelScope.launch {
            _updateState.value = UpdateCheckState.Downloading(info, 0f, "جاري بدء تنزيل التحديث...")
            AppUpdater.downloadAndInstall(app, info) { pct, detail ->
                _updateState.value = UpdateCheckState.Downloading(info, pct, detail)
            }.onSuccess {
                _updateState.value = UpdateCheckState.Available(info)
                toast("تم تنزيل التحديث، اضغط تثبيت لإتمام العملية")
            }.onFailure { err ->
                _updateState.value = UpdateCheckState.Error(err.localizedMessage ?: "فشل تنزيل التحديث")
                toast(err.localizedMessage ?: "فشل تنزيل التحديث")
            }
        }
    }

    fun cancelAppUpdate() {
        AppUpdater.cancelDownload()
        val cur = _updateState.value
        if (cur is UpdateCheckState.Downloading) {
            _updateState.value = UpdateCheckState.Available(cur.info)
        }
    }

    private fun toast(msg: String) { _toast.tryEmit(msg) }

    override fun onCleared() {
        super.onCleared()
    }
}
