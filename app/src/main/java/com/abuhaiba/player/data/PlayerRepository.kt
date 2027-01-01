package com.abuhaiba.player.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class PlayerRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val resumeFile = File(appContext.filesDir, "resume_positions.json")
    private val iptvSourcesFile = File(appContext.filesDir, "iptv_sources.json")
    private val iptvChannelsFile = File(appContext.filesDir, "iptv_channels.json")
    private val epgCacheFile = File(appContext.filesDir, "epg_cache.json")
    private val audioPlaylistsFile = File(appContext.filesDir, "audio_playlists.json")
    private val radioFile = File(appContext.filesDir, "radio_stations.json")
    private val podcastsFile = File(appContext.filesDir, "podcast_feeds.json")
    private val serversFile = File(appContext.filesDir, "network_servers.json")
    private val recentStreamsFile = File(appContext.filesDir, "recent_streams.json")
    private val bookmarksFile = File(appContext.filesDir, "track_bookmarks.json")
    private val loopsFile = File(appContext.filesDir, "track_loops.json")

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _resumeMap = MutableStateFlow(loadResumeEntries())
    val resumeEntries: StateFlow<List<ResumeEntry>> = _resumeMap.asStateFlow()

    private val _videoFavorites = MutableStateFlow(loadStringSet(KEY_VIDEO_FAVS))
    val videoFavorites: StateFlow<Set<String>> = _videoFavorites.asStateFlow()

    private val _audioFavorites = MutableStateFlow(loadStringSet(KEY_AUDIO_FAVS))
    val audioFavorites: StateFlow<Set<String>> = _audioFavorites.asStateFlow()

    private val _iptvFavorites = MutableStateFlow(loadStringSet(KEY_IPTV_FAVS))
    val iptvFavorites: StateFlow<Set<String>> = _iptvFavorites.asStateFlow()

    private val _hiddenAudioIds = MutableStateFlow(loadStringSet(KEY_HIDDEN_AUDIO_IDS))
    val hiddenAudioIds: StateFlow<Set<String>> = _hiddenAudioIds.asStateFlow()

    private val _hiddenVideoIds = MutableStateFlow(loadStringSet(KEY_HIDDEN_VIDEO_IDS))
    val hiddenVideoIds: StateFlow<Set<String>> = _hiddenVideoIds.asStateFlow()

    private val _hiddenAudioFolders = MutableStateFlow(loadStringSet(KEY_HIDDEN_AUDIO_FOLDERS))
    val hiddenAudioFolders: StateFlow<Set<String>> = _hiddenAudioFolders.asStateFlow()

    private val _hiddenVideoFolders = MutableStateFlow(loadStringSet(KEY_HIDDEN_VIDEO_FOLDERS))
    val hiddenVideoFolders: StateFlow<Set<String>> = _hiddenVideoFolders.asStateFlow()

    private val _trackBookmarks = MutableStateFlow(loadList<TrackBookmark>(bookmarksFile))
    val trackBookmarks: StateFlow<List<TrackBookmark>> = _trackBookmarks.asStateFlow()

    private val _trackLoops = MutableStateFlow(loadList<TrackLoop>(loopsFile))
    val trackLoops: StateFlow<List<TrackLoop>> = _trackLoops.asStateFlow()

    private val _iptvSources = MutableStateFlow(loadList<IptvPlaylistSource>(iptvSourcesFile))
    val iptvSources: StateFlow<List<IptvPlaylistSource>> = _iptvSources.asStateFlow()

    private val _iptvChannels = MutableStateFlow(loadList<IptvChannel>(iptvChannelsFile))
    val iptvChannels: StateFlow<List<IptvChannel>> = _iptvChannels.asStateFlow()

    private val _epgProgrammes = MutableStateFlow(loadList<EpgProgramme>(epgCacheFile))
    val epgProgrammes: StateFlow<List<EpgProgramme>> = _epgProgrammes.asStateFlow()

    private val _audioPlaylists = MutableStateFlow(loadList<AudioPlaylist>(audioPlaylistsFile))
    val audioPlaylists: StateFlow<List<AudioPlaylist>> = _audioPlaylists.asStateFlow()

    private val _radioStations = MutableStateFlow(
        loadList<RadioStation>(radioFile).ifEmpty { defaultRadioStations() }
    )
    val radioStations: StateFlow<List<RadioStation>> = _radioStations.asStateFlow()

    private val _podcastFeeds = MutableStateFlow(loadList<PodcastFeed>(podcastsFile))
    val podcastFeeds: StateFlow<List<PodcastFeed>> = _podcastFeeds.asStateFlow()

    private val _networkServers = MutableStateFlow(loadList<NetworkServer>(serversFile))
    val networkServers: StateFlow<List<NetworkServer>> = _networkServers.asStateFlow()

    private val _recentStreams = MutableStateFlow(loadList<String>(recentStreamsFile))
    val recentStreams: StateFlow<List<String>> = _recentStreams.asStateFlow()

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY_SETTINGS, gson.toJson(next)).apply()
    }

    fun saveResumePosition(entry: ResumeEntry) {
        val list = _resumeMap.value.filterNot { it.key == entry.key }
        val updated = if (!entry.isLive && entry.durationMs > 0 && entry.positionMs >= entry.durationMs - 4000L) {
            list // Finished watching, clear resume item
        } else {
            (listOf(entry) + list).take(60)
        }
        _resumeMap.value = updated
        saveJson(resumeFile, updated)
    }

    fun getResumePosition(key: String): Long =
        _resumeMap.value.firstOrNull { it.key == key }?.positionMs ?: 0L

    fun clearWatchHistory() {
        _resumeMap.value = emptyList()
        saveJson(resumeFile, emptyList<ResumeEntry>())
    }

    fun toggleVideoFavorite(id: String) {
        val updated = toggleInSet(_videoFavorites.value, id)
        _videoFavorites.value = updated
        prefs.edit().putStringSet(KEY_VIDEO_FAVS, updated).apply()
    }

    fun toggleAudioFavorite(id: String) {
        val updated = toggleInSet(_audioFavorites.value, id)
        _audioFavorites.value = updated
        prefs.edit().putStringSet(KEY_AUDIO_FAVS, updated).apply()
    }

    fun toggleIptvFavorite(id: String) {
        val updated = toggleInSet(_iptvFavorites.value, id)
        _iptvFavorites.value = updated
        prefs.edit().putStringSet(KEY_IPTV_FAVS, updated).apply()
    }

    fun upsertIptvSource(source: IptvPlaylistSource, channels: List<IptvChannel>) {
        val nextSources = listOf(source.copy(channelCount = channels.size)) +
            _iptvSources.value.filterNot { it.id == source.id }
        val nextChannels = _iptvChannels.value.filterNot { it.playlistId == source.id } + channels
        _iptvSources.value = nextSources
        _iptvChannels.value = nextChannels
        saveJson(iptvSourcesFile, nextSources)
        saveJson(iptvChannelsFile, nextChannels)
    }

    fun deleteIptvSource(sourceId: String) {
        val nextSources = _iptvSources.value.filterNot { it.id == sourceId }
        val nextChannels = _iptvChannels.value.filterNot { it.playlistId == sourceId }
        _iptvSources.value = nextSources
        _iptvChannels.value = nextChannels
        saveJson(iptvSourcesFile, nextSources)
        saveJson(iptvChannelsFile, nextChannels)
    }

    fun updateEpgProgrammes(items: List<EpgProgramme>) {
        _epgProgrammes.value = items
        saveJson(epgCacheFile, items.take(5000))
    }

    fun saveAudioPlaylists(list: List<AudioPlaylist>) {
        _audioPlaylists.value = list
        saveJson(audioPlaylistsFile, list)
    }

    fun saveRadioStations(list: List<RadioStation>) {
        _radioStations.value = list
        saveJson(radioFile, list)
    }

    fun savePodcastFeeds(list: List<PodcastFeed>) {
        _podcastFeeds.value = list
        saveJson(podcastsFile, list)
    }

    fun saveNetworkServers(list: List<NetworkServer>) {
        _networkServers.value = list
        saveJson(serversFile, list)
    }

    fun addRecentStream(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _recentStreams.value.filterNot { it == clean }).take(15)
        _recentStreams.value = updated
        saveJson(recentStreamsFile, updated)
    }

    // ---- Bookmarks (Starred moments) ----
    fun upsertBookmark(bookmark: TrackBookmark) {
        val updated = (listOf(bookmark) + _trackBookmarks.value.filterNot { it.id == bookmark.id })
            .sortedBy { it.positionMs }
        _trackBookmarks.value = updated
        saveJson(bookmarksFile, updated)
    }

    fun deleteBookmark(id: String) {
        val updated = _trackBookmarks.value.filterNot { it.id == id }
        _trackBookmarks.value = updated
        saveJson(bookmarksFile, updated)
    }

    // ---- Named A-B Loops ----
    fun upsertLoop(loop: TrackLoop) {
        val updated = listOf(loop) + _trackLoops.value.filterNot { it.id == loop.id }
        _trackLoops.value = updated
        saveJson(loopsFile, updated)
    }

    fun deleteLoop(id: String) {
        val updated = _trackLoops.value.filterNot { it.id == id }
        _trackLoops.value = updated
        saveJson(loopsFile, updated)
    }

    // ---- Hidden Audio Tracks & Folders ----
    fun toggleHiddenAudio(id: String) {
        val updated = toggleInSet(_hiddenAudioIds.value, id)
        _hiddenAudioIds.value = updated
        prefs.edit().putStringSet(KEY_HIDDEN_AUDIO_IDS, updated).apply()
    }

    fun toggleHiddenVideo(id: String) {
        val updated = toggleInSet(_hiddenVideoIds.value, id)
        _hiddenVideoIds.value = updated
        prefs.edit().putStringSet(KEY_HIDDEN_VIDEO_IDS, updated).apply()
    }

    fun toggleHiddenAudioFolder(folderName: String) {
        val updated = toggleInSet(_hiddenAudioFolders.value, folderName)
        _hiddenAudioFolders.value = updated
        prefs.edit().putStringSet(KEY_HIDDEN_AUDIO_FOLDERS, updated).apply()
    }

    fun setHiddenAudioFolders(folders: Set<String>) {
        _hiddenAudioFolders.value = folders
        prefs.edit().putStringSet(KEY_HIDDEN_AUDIO_FOLDERS, folders).apply()
    }

    fun toggleHiddenVideoFolder(folderName: String) {
        val updated = toggleInSet(_hiddenVideoFolders.value, folderName)
        _hiddenVideoFolders.value = updated
        prefs.edit().putStringSet(KEY_HIDDEN_VIDEO_FOLDERS, updated).apply()
    }

    fun setHiddenVideoFolders(folders: Set<String>) {
        _hiddenVideoFolders.value = folders
        prefs.edit().putStringSet(KEY_HIDDEN_VIDEO_FOLDERS, folders).apply()
    }

    private fun toggleInSet(set: Set<String>, item: String): Set<String> =
        if (item in set) set - item else set + item

    @Suppress("SENSELESS_COMPARISON")
    private fun loadSettings(): AppSettings {
        val json = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val raw = gson.fromJson(json, AppSettings::class.java) ?: return AppSettings()
            raw.copy(
                themeMode = raw.themeMode ?: ThemeMode.DARK,
                equalizer = raw.equalizer ?: EqualizerState(),
                playerStyle = raw.playerStyle ?: PlayerScreenStyle.GLASS,
                navBarStyle = raw.navBarStyle ?: NavBarStyle.FLOATING_PILL,
                visualizerStyle = raw.visualizerStyle ?: VisualizerStyle.WAVE,
                widgetConfig = (raw.widgetConfig ?: WidgetConfig()).let { wc ->
                    wc.copy(
                        shape = wc.shape ?: WidgetShape.ROUNDED,
                        colorTheme = wc.colorTheme ?: WidgetColorTheme.DYNAMIC
                    )
                }
            )
        }.getOrDefault(AppSettings())
    }

    private fun loadResumeEntries(): List<ResumeEntry> = loadList(resumeFile)

    private fun loadStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet().orEmpty()

    private inline fun <reified T> loadList(file: File): List<T> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val type = TypeToken.getParameterized(List::class.java, T::class.java).type
            gson.fromJson<List<T>>(file.readText(), type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun saveJson(file: File, value: Any) {
        runCatching { file.writeText(gson.toJson(value)) }
    }

    private fun defaultRadioStations(): List<RadioStation> = listOf(
        RadioStation("quran_cairo", "إذاعة القرآن الكريم - القاهرة", "https://stream.radiojar.com/8s5u5tpdtwzuv", "إسلامي"),
        RadioStation("bbc_ar", "BBC عربي راديو", "https://stream.live.vc.bbcmedia.co.uk/bbc_arabic_radio", "أخبار"),
        RadioStation("somafm_groove", "SomaFM Groove Salad", "https://ice1.somafm.com/groovesalad-128-mp3", "موسيقى هادئة")
    )

    companion object {
        private const val PREFS = "abu_haiba_player_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_VIDEO_FAVS = "video_favs"
        private const val KEY_AUDIO_FAVS = "audio_favs"
        private const val KEY_IPTV_FAVS = "iptv_favs"
        private const val KEY_HIDDEN_AUDIO_IDS = "hidden_audio_ids"
        private const val KEY_HIDDEN_VIDEO_IDS = "hidden_video_ids"
        private const val KEY_HIDDEN_AUDIO_FOLDERS = "hidden_audio_folders"
        private const val KEY_HIDDEN_VIDEO_FOLDERS = "hidden_video_folders"
    }
}
