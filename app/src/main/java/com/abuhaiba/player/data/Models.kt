package com.abuhaiba.player.data

enum class ThemeMode(val labelAr: String) {
    DARK("داكن"),
    AMOLED("AMOLED"),
    LIGHT("فاتح"),
    SYSTEM("تلقائي")
}

enum class AspectMode(val labelAr: String) {
    FIT("ملائمة"),
    FILL("ملء الشاشة"),
    ZOOM("تكبير"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class RepeatModeOption(val labelAr: String) {
    OFF("إيقاف"),
    ALL("تكرار الكل"),
    ONE("تكرار المقطع")
}

enum class SortOption(val labelAr: String) {
    DATE_DESC("الأحدث"),
    NAME_ASC("الاسم"),
    SIZE_DESC("الحجم"),
    DURATION_DESC("المدة")
}

data class VideoItem(
    val id: String,
    val uriString: String,
    val path: String,
    val title: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val mimeType: String
)

data class AudioTrackItem(
    val id: String,
    val uriString: String,
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val albumArtUri: String? = null,
    val isLiveStream: Boolean = false
)

data class ResumeEntry(
    val key: String,
    val title: String,
    val uriString: String,
    val positionMs: Long,
    val durationMs: Long,
    val isLive: Boolean = false,
    val userAgent: String? = null,
    val referer: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class AudioPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class LrcLine(
    val timeMs: Long,
    val text: String
)

// IPTV & EPG
enum class IptvSourceType(val labelAr: String) {
    M3U_URL("رابط M3U"),
    M3U_LOCAL("ملف M3U"),
    XTREAM("Xtream Codes")
}

data class IptvPlaylistSource(
    val id: String,
    val name: String,
    val type: IptvSourceType,
    val url: String = "",
    val epgUrl: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val channelCount: Int = 0,
    val lastUpdatedAt: Long = System.currentTimeMillis()
)

data class IptvChannel(
    val id: String,
    val playlistId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val group: String = "عام",
    val tvgId: String? = null,
    val userAgent: String? = null,
    val referer: String? = null,
    val isVod: Boolean = false
)

data class EpgProgramme(
    val channelId: String,
    val title: String,
    val description: String = "",
    val startMs: Long,
    val endMs: Long
)

// Radio & Podcasts
data class RadioStation(
    val id: String,
    val name: String,
    val streamUrl: String,
    val category: String = "راديو",
    val logoUrl: String? = null
)

data class PodcastFeed(
    val id: String,
    val title: String,
    val feedUrl: String,
    val imageUrl: String? = null
)

data class PodcastEpisode(
    val id: String,
    val feedTitle: String,
    val title: String,
    val audioUrl: String,
    val pubDate: String = "",
    val imageUrl: String? = null
)

// Network Servers (WebDAV / HTTP Directory / SMB/FTP bookmarks)
enum class NetworkProtocol(val label: String) {
    WEBDAV("WebDAV"),
    HTTP("HTTP Index"),
    SMB("SMB (مرجع)"),
    FTP("FTP (مرجع)")
}

data class NetworkServer(
    val id: String,
    val name: String,
    val protocol: NetworkProtocol,
    val url: String,
    val username: String = "",
    val password: String = ""
)

data class NetworkFileEntry(
    val name: String,
    val url: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L
)

// DLNA / Cast
data class DlnaDevice(
    val usn: String,
    val name: String,
    val locationUrl: String,
    val controlUrl: String? = null
)

// Vault
data class VaultItem(
    val fileName: String,
    val displayName: String,
    val path: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val addedAt: Long
)

// Equalizer preset state
data class EqualizerState(
    val enabled: Boolean = false,
    val presetName: String = "عادي",
    val bandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val loudnessGainMb: Int = 0 // 0..2000 mB
)

// Audio Bookmarks (Starred moments) & Named A-B Loops
data class TrackBookmark(
    val id: String,
    val trackId: String,
    val positionMs: Long,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class TrackLoop(
    val id: String,
    val trackId: String,
    val startMs: Long,
    val endMs: Long,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class PlayerScreenStyle(val labelAr: String, val descAr: String) {
    GLASS("زجاجي حديث", "خلفية متدرجة ناعمة وتأثير زجاجي"),
    VINYL("فينيل دوّار", "أسطوانة كلاسيكية دوّارة مع غلاف الألبوم"),
    AURORA("أورورا موجي", "هالة لونية حية مع فيجولايزر بارز"),
    CINEMATIC("سينمائي كامل", "غلاف كامل مع تدرج سينمائي أنيق"),
    LYRICS_FOCUS("تركيز الكلمات", "عرض واضح للكلمات المتزامنة والموجة")
}

enum class NavBarStyle(val labelAr: String) {
    FLOATING_PILL("عائم زجاجي"),
    CLASSIC("كلاسيك متكامل"),
    NEON("نيون مضيء"),
    MINIMAL("أيقونات فقط")
}

enum class VisualizerStyle(val labelAr: String) {
    WAVE("أمواج"),
    BARS("أعمدة"),
    CIRCULAR("دائري"),
    PARTICLES("نقاط متراقصة")
}

enum class WidgetShape(val labelAr: String) {
    ROUNDED("دائري الزوايا"),
    PILL("كبسولة"),
    RECTANGLE("مستطيل"),
    GLASS("زجاجي شفاف")
}

enum class WidgetColorTheme(val labelAr: String, val bgColorHex: Long, val accentColorHex: Long) {
    DYNAMIC("تلقائي مع الأغنية", 0xFF0F172A, 0xFF06B6D4),
    CYAN("فيروزي ليلي", 0xFF082F49, 0xFF06B6D4),
    VIOLET("بنفسجي ملكي", 0xFF2E1065, 0xFFA855F7),
    AMOLED("أسود AMOLED", 0xFF000000, 0xFF22D3EE),
    LIGHT("فاتح نقي", 0xFFF8FAFC, 0xFF0891B2),
    ROSE("وردي دافئ", 0xFF4C0519, 0xFFF43F5E)
}

data class WidgetConfig(
    val shape: WidgetShape = WidgetShape.ROUNDED,
    val colorTheme: WidgetColorTheme = WidgetColorTheme.DYNAMIC,
    val transparencyPercent: Int = 88,
    val showAlbumArt: Boolean = true,
    val customBgColor: Long? = null,
    val customAccentColor: Long? = null
)

// Video player launch request
data class PlaybackRequest(
    val key: String,
    val title: String,
    val uriString: String,
    val startPositionMs: Long = 0L,
    val userAgent: String? = null,
    val referer: String? = null,
    val isLive: Boolean = false,
    val queue: List<PlaybackQueueItem> = emptyList(),
    val queueIndex: Int = 0
)

data class PlaybackQueueItem(
    val key: String,
    val title: String,
    val uriString: String,
    val userAgent: String? = null,
    val referer: String? = null,
    val isLive: Boolean = false
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoResumeWatching: Boolean = true,
    val subtitleFontSizeSp: Float = 18f,
    val defaultUserAgent: String = "ABU-HAIBA-PLAYER/1.0 (Android; Media3)",
    val vaultPinHash: String? = null,
    val vaultBiometricEnabled: Boolean = true,
    val hardwareDecodingPreferred: Boolean = true,
    val equalizer: EqualizerState = EqualizerState(),
    val dynamicColorEnabled: Boolean = true,
    val playerStyle: PlayerScreenStyle = PlayerScreenStyle.GLASS,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    val visualizerEnabled: Boolean = true,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.WAVE,
    val hideAlbumArt: Boolean = false,
    val hiddenAudioPinHash: String? = null,
    val googleAccountEmail: String? = null,
    val widgetConfig: WidgetConfig = WidgetConfig()
)
