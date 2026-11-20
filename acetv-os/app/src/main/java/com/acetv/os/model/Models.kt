package com.acetv.os.model

import kotlinx.serialization.Serializable

@Serializable
enum class LayoutStyle {
    CLASSIC_RIGHT,
    LOCKSCREEN_LEFT,
    DEPTH_CENTER,
    AMBIENT_SPLIT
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
data class UserProfile(
    val id: String,
    val name: String,
    val tvTitle: String = "ACE TV",
    val avatarEmoji: String = "🎬",
    val avatarPhotoUrl: String = "",
    val accentColor: String = "#38BDF8",
    val layoutStyle: LayoutStyle = LayoutStyle.CLASSIC_RIGHT,
    val themePreset: ThemePreset = ThemePreset.LIQUID_GLASS_DARK,
    val use24HourClock: Boolean = false,
    val show7DayForecast: Boolean = true,
    val showAgendaWidget: Boolean = true,
    val showInputsBar: Boolean = true,
    val temperatureUnit: String = "C",
    val weatherCity: String = "Singapore",
    val weatherLat: Double = 1.3521,
    val weatherLon: Double = 103.8198,
    val wallpaperPhotoId: String = "builtin-atacama",
    val screensaverFolder: String = "",
    val screensaverTimeoutMinutes: Int = 5,
    val screensaverIntervalSeconds: Int = 20,
    val screensaverKenBurns: Boolean = true,
    val screensaverShowClock: Boolean = true,
    val pinnedAppPackages: List<String> = emptyList(),
    val appleCloud: AppleCloudConfig = AppleCloudConfig()
)

@Serializable
data class PhotoItem(
    val id: String,
    val filename: String,
    val caption: String = "",
    val location: String = "",
    val folder: String = "Shared",
    val uploadedBy: String = "",
    val profileId: String = "",
    val includeInScreensaver: Boolean = true,
    val uploadedAt: String = "",
    val url: String = ""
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
    val source: String = "local"
)

@Serializable
data class ReminderItem(
    val id: String,
    val title: String,
    val dueDate: String = "Today",
    val completed: Boolean = false,
    val listName: String = "Reminders",
    val priority: Int = 0,
    val source: String = "local"
)

@Serializable
data class ContactItem(
    val id: String,
    val fullName: String,
    val nickname: String = "",
    val email: String = "",
    val phone: String = "",
    val birthday: String = "",
    val source: String = "local"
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
    val appVersion: String = "1.0.0"
)

@Serializable
data class PersistedStore(
    val activeProfileId: String = "default-primary",
    val companionPaired: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val companionHostOverride: String = "",
    val profiles: List<UserProfile> = emptyList(),
    val photos: List<PhotoItem> = emptyList(),
    val hiddenBuiltinPhotoIds: List<String> = emptyList(),
    val builtinPhotoOverrides: Map<String, PhotoItem> = emptyMap(),
    val customInputLabels: Map<String, String> = emptyMap(),
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val localEvents: List<CalendarEvent> = emptyList(),
    val localReminders: List<ReminderItem> = emptyList(),
    val localContacts: List<ContactItem> = emptyList()
)

@Serializable
data class FullApiState(
    val status: TvStatus,
    val profiles: List<UserProfile>,
    val photos: List<PhotoItem>,
    val apps: List<InstalledApp>,
    val inputs: List<TvInputItem>,
    val events: List<CalendarEvent>,
    val reminders: List<ReminderItem>,
    val contacts: List<ContactItem>
)

@Serializable
data class PhotoUploadRequest(
    val filename: String,
    val mimeType: String = "image/jpeg",
    val dataBase64: String,
    val caption: String = "",
    val location: String = "",
    val folder: String = "Shared",
    val uploadedBy: String = "",
    val profileId: String = "",
    val includeInScreensaver: Boolean = true
)
