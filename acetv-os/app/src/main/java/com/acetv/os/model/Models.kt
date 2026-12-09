package com.acetv.os.model

import kotlinx.serialization.Serializable

@Serializable
enum class LayoutStyle {
    MINIMAL_ZEN,
    CINEMA_GALLERY,
    CLASSIC_RIGHT,
    LOCKSCREEN_LEFT,
    DEPTH_CENTER,
    AMBIENT_SPLIT,
    COMPLICATIONS_DASH,
    BENTO_COMMAND
}

@Serializable
enum class ClockStyle {
    ULTRA_LIGHT,
    CLASSIC,
    BOLD_MODERN,
    ROUNDED_DIGITAL
}

@Serializable
enum class ClockSize {
    COMPACT,
    MEDIUM,
    LARGE
}

@Serializable
enum class GlassIntensity {
    CLEAR,
    FROSTED,
    SOLID_DARK
}

@Serializable
enum class NowPlayingStyle {
    MINIMAL_TEXT,
    COMPACT_PILL,
    FLOATING_CARD,
    VINYL_ART,
    HIDDEN
}

@Serializable
enum class ThemePreset {
    LIQUID_GLASS_DARK,
    LIQUID_GLASS_LIGHT,
    MIDNIGHT_OLED,
    SUNSET_WARM,
    OCEAN_MIST
}

@Serializable
data class AppleCloudConfig(
    val enabled: Boolean = false,
    val appleId: String = "",
    val appSpecificPassword: String = "",
    val webcalUrl: String = "",
    val syncCalendar: Boolean = true,
    val syncReminders: Boolean = true,
    val syncContacts: Boolean = true,
    val lastSyncedAt: String = "",
    val lastSyncStatus: String = "Not configured yet"
)

@Serializable
data class CalendarFeedConfig(
    val id: String,
    val name: String,
    val url: String,
    val provider: String = "ics", // "apple", "google", "outlook", "ics"
    val enabled: Boolean = true
)

@Serializable
data class ProfileIntegrations(
    val calendarFeeds: List<CalendarFeedConfig> = emptyList(),
    val pinnedNote: String = "",
    val homeAssistantUrl: String = "",
    val homeAssistantToken: String = "",
    val rssFeedName: String = "",
    val rssFeedUrl: String = ""
)

@Serializable
data class UserProfile(
    val id: String,
    val name: String,
    val tvTitle: String = "ACE TV",
    val avatarEmoji: String = "🎬",
    val avatarPhotoUrl: String = "",
    val accentColor: String = "#38BDF8",
    val layoutStyle: LayoutStyle = LayoutStyle.CLASSIC_RIGHT,
    val themePreset: ThemePreset = ThemePreset.LIQUID_GLASS_DARK,
    val clockStyle: ClockStyle = ClockStyle.ULTRA_LIGHT,
    val clockSize: ClockSize = ClockSize.MEDIUM,
    val glassIntensity: GlassIntensity = GlassIntensity.FROSTED,
    val use24HourClock: Boolean = false,
    val showClock: Boolean = true,
    val showGreeting: Boolean = true,
    val showWeatherComplication: Boolean = true,
    val show7DayForecast: Boolean = true,
    val showAgendaWidget: Boolean = true,
    val showRemindersComplication: Boolean = true,
    val showInputsBar: Boolean = true,
    val showPhotoCaption: Boolean = true,
    val showContinueWatching: Boolean = true,
    val favouritesColumns: Int = 6,
    val wallpaperDimming: Float = 0.35f,
    val temperatureUnit: String = "C",
    val weatherCity: String = "Singapore",
    val weatherLat: Double = 1.3521,
    val weatherLon: Double = 103.8198,
    val wallpaperPhotoId: String = "builtin-atacama",
    val screensaverFolder: String = "",
    val screensaverCollage: Boolean = false,
    val screensaverTimeoutMinutes: Int = 5,
    val screensaverIntervalSeconds: Int = 20,
    val screensaverKenBurns: Boolean = true,
    val screensaverShowClock: Boolean = true,
    val nowPlayingStyle: NowPlayingStyle = NowPlayingStyle.FLOATING_CARD,
    val autoSlideshowOnMusic: Boolean = true,
    val pinnedAppPackages: List<String> = emptyList(),
    val knownDeviceIps: List<String> = emptyList(),
    val appleCloud: AppleCloudConfig = AppleCloudConfig(),
    val integrations: ProfileIntegrations = ProfileIntegrations()
)

@Serializable
data class PhotoFolder(
    val id: String,
    val name: String,
    val ownerProfileId: String = "", // "" for built-in Landscapes
    val isPublic: Boolean = false,
    val collageEnabled: Boolean = false,
    val createdAt: String = ""
)

@Serializable
data class PhotoItem(
    val id: String,
    val filename: String,
    val caption: String = "",
    val location: String = "",
    val folder: String = "",
    val folderIds: List<String> = emptyList(),
    val uploadedBy: String = "",
    val profileId: String = "",
    val includeInScreensaver: Boolean = true,
    val uploadedAt: String = "",
    val url: String = "",
    val width: Int = 0,
    val height: Int = 0
)

@Serializable
data class CalendarEvent(
    val id: String,
    val title: String,
    val startTime: String,
    val endTime: String = "",
    val location: String = "",
    val isAllDay: Boolean = false,
    val calendarName: String = "Calendar",
    val source: String = "local",
    val profileId: String = ""
)

@Serializable
data class ReminderItem(
    val id: String,
    val title: String,
    val dueDate: String = "Today",
    val completed: Boolean = false,
    val listName: String = "Reminders",
    val priority: Int = 0,
    val source: String = "local",
    val profileId: String = ""
)

@Serializable
data class ContactItem(
    val id: String,
    val fullName: String,
    val nickname: String = "",
    val email: String = "",
    val phone: String = "",
    val birthday: String = "",
    val source: String = "local",
    val profileId: String = ""
)

@Serializable
data class InstalledApp(
    val packageName: String,
    val label: String,
    val isTvApp: Boolean = true,
    val iconUrl: String = ""
)

@Serializable
data class WatchNextItem(
    val id: String,
    val title: String,
    val appName: String,
    val packageName: String,
    val posterUrl: String = "",
    val intentUri: String = "",
    val progressFraction: Float = 0f
)

@Serializable
data class TvInputItem(
    val id: String,
    val label: String,
    val customLabel: String = "",
    val type: String = "HDMI",
    val connected: Boolean = true
)

@Serializable
data class DailyForecast(
    val dayName: String,
    val weatherCode: Int,
    val maxTemp: Int,
    val minTemp: Int,
    val precipProbability: Int
)

@Serializable
data class WeatherData(
    val currentTemp: Int = 28,
    val highTemp: Int = 31,
    val lowTemp: Int = 25,
    val weatherCode: Int = 1,
    val conditionText: String = "Mostly Clear",
    val city: String = "Singapore",
    val unit: String = "C",
    val daily: List<DailyForecast> = emptyList()
)

@Serializable
data class TvStatus(
    val deviceName: String,
    val tvModel: String,
    val ipAddress: String,
    val serverPort: Int,
    val activeProfileId: String,
    val screensaverActive: Boolean,
    val sleepTimerMinutes: Int,
    val weatherSummary: String,
    val weatherTemp: String,
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val airPlaySpeakerEnabled: Boolean = false,
    val airPlaySpeakerName: String = "ACE Home Speaker",
    val appVersion: String = "1.1.0"
)

@Serializable
data class ProfileDataBucket(
    val events: List<CalendarEvent> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val contacts: List<ContactItem> = emptyList()
)

@Serializable
data class PersistedStore(
    val activeProfileId: String = "default-primary",
    val companionPaired: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val companionHostOverride: String = "",
    val airPlaySpeakerEnabled: Boolean = false,
    val airPlaySpeakerName: String = "ACE Home Speaker",
    val profiles: List<UserProfile> = emptyList(),
    val photos: List<PhotoItem> = emptyList(),
    val photoFolders: List<PhotoFolder> = emptyList(),
    val hiddenBuiltinPhotoIds: List<String> = emptyList(),
    val builtinPhotoOverrides: Map<String, PhotoItem> = emptyMap(),
    val customInputLabels: Map<String, String> = emptyMap(),
    // Legacy global fields kept for seamless one-time migration on load
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val localEvents: List<CalendarEvent> = emptyList(),
    val localReminders: List<ReminderItem> = emptyList(),
    val localContacts: List<ContactItem> = emptyList(),
    // Strictly isolated per-profile data maps keyed by profileId
    val profileAppLaunchCounts: Map<String, Map<String, Int>> = emptyMap(),
    val profileEvents: Map<String, List<CalendarEvent>> = emptyMap(),
    val profileReminders: Map<String, List<ReminderItem>> = emptyMap(),
    val profileContacts: Map<String, List<ContactItem>> = emptyMap()
)

@Serializable
data class NowPlayingInfo(
    val speakerConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artworkUrl: String = "",
    val source: String = "",
    val sourceLabel: String = "AirPlay",
    val speakerName: String = "Home Speaker (HT-A9)",
    val volume: Int = -1,
    val muted: Boolean = false,
    val durationSec: Int = 0,
    val positionSec: Int = 0,
    val updatedAtMs: Long = 0L
)

@Serializable
data class FullApiState(
    val status: TvStatus,
    val profiles: List<UserProfile>,
    val photos: List<PhotoItem>,
    val folders: List<PhotoFolder> = emptyList(),
    val apps: List<InstalledApp>,
    val inputs: List<TvInputItem>,
    val events: List<CalendarEvent>,
    val reminders: List<ReminderItem>,
    val contacts: List<ContactItem>,
    val profileData: Map<String, ProfileDataBucket> = emptyMap(),
    val nowPlaying: NowPlayingInfo = NowPlayingInfo(),
    val clientIp: String = "",
    val matchedProfileId: String = ""
)

@Serializable
data class PhotoUploadRequest(
    val filename: String,
    val mimeType: String = "image/jpeg",
    val dataBase64: String,
    val caption: String = "",
    val location: String = "",
    val folder: String = "",
    val folderIds: List<String> = emptyList(),
    val uploadedBy: String = "",
    val profileId: String = "",
    val includeInScreensaver: Boolean = true,
    val width: Int = 0,
    val height: Int = 0
)

@Serializable
data class BatchPhotoFolderRequest(
    val photoIds: List<String> = emptyList(),
    val addFolderIds: List<String> = emptyList(),
    val removeFolderIds: List<String> = emptyList(),
    val profileId: String = ""
)

@Serializable
data class AdminBulkPhotoRequest(
    val photoIds: List<String> = emptyList(),
    val ownerProfileId: String? = null,
    val addFolderIds: List<String> = emptyList(),
    val removeFolderIds: List<String> = emptyList(),
    val location: String? = null,
    val includeInScreensaver: Boolean? = null,
    val delete: Boolean = false
)

@Serializable
data class AdminFullState(
    val status: TvStatus,
    val profiles: List<UserProfile>,
    val photos: List<PhotoItem>,
    val folders: List<PhotoFolder>,
    val inputs: List<TvInputItem>,
    val nowPlaying: NowPlayingInfo = NowPlayingInfo(),
    val clientIp: String = ""
)
