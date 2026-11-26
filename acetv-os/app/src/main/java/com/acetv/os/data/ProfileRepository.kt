package com.acetv.os.data

import android.content.Context
import android.util.Base64
import com.acetv.os.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProfileRepository(private val context: Context) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val storeFile = File(context.filesDir, "acetv_store.json")
    val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
    val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }

    private val _store = MutableStateFlow(loadOrCreateDefault())
    val store: StateFlow<PersistedStore> = _store.asStateFlow()

    val builtinPhotos: List<PhotoItem> = listOf(
        PhotoItem(
            id = "builtin-atacama",
            filename = "atacama.jpg",
            caption = "Valle de la Luna",
            location = "Atacama Desert, Chile",
            folder = "Landscapes",
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?w=1920&q=80"
        ),
        PhotoItem(
            id = "builtin-twilight",
            filename = "twilight.jpg",
            caption = "Alpine Twilight Lake",
            location = "Queenstown, New Zealand",
            folder = "Landscapes",
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1920&q=80"
        ),
        PhotoItem(
            id = "builtin-aurora",
            filename = "aurora.jpg",
            caption = "Northern Lights",
            location = "Tromsø, Norway",
            folder = "Landscapes",
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1531366936337-7c912a4589a7?w=1920&q=80"
        ),
        PhotoItem(
            id = "builtin-kyoto",
            filename = "kyoto.jpg",
            caption = "Misty Cedar Forest",
            location = "Kyoto, Japan",
            folder = "Landscapes",
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?w=1920&q=80"
        )
    )

    private fun loadOrCreateDefault(): PersistedStore {
        if (storeFile.exists()) {
            runCatching {
                val parsed = json.decodeFromString<PersistedStore>(storeFile.readText())
                if (parsed.profiles.isNotEmpty()) {
                    return migrateLegacyGlobalData(parsed)
                }
            }
        }
        val defaultStore = PersistedStore(
            activeProfileId = "default-primary",
            profiles = listOf(
                UserProfile(
                    id = "default-primary",
                    name = "John",
                    tvTitle = "ACE TV",
                    avatarEmoji = "person",
                    accentColor = "#38BDF8",
                    layoutStyle = LayoutStyle.CLASSIC_RIGHT,
                    themePreset = ThemePreset.LIQUID_GLASS_DARK,
                    use24HourClock = false,
                    show7DayForecast = true,
                    showAgendaWidget = true,
                    showInputsBar = true,
                    weatherCity = "Singapore",
                    weatherLat = 1.3521,
                    weatherLon = 103.8198,
                    wallpaperPhotoId = "builtin-atacama",
                    pinnedAppPackages = listOf(
                        "com.google.android.youtube.tv",
                        "com.netflix.ninja",
                        "com.amazon.amazonvideo.livingroom",
                        "com.apple.atve.androidtv.appletv",
                        "com.disney.disneyplus",
                        "com.spotify.tv.android"
                    )
                ),
                UserProfile(
                    id = "default-living",
                    name = "Family & Guests",
                    tvTitle = "Living Room",
                    avatarEmoji = "home",
                    accentColor = "#A78BFA",
                    layoutStyle = LayoutStyle.MINIMAL_ZEN,
                    themePreset = ThemePreset.OCEAN_MIST,
                    use24HourClock = true,
                    show7DayForecast = false,
                    showAgendaWidget = false,
                    showInputsBar = true,
                    weatherCity = "Singapore",
                    weatherLat = 1.3521,
                    weatherLon = 103.8198,
                    wallpaperPhotoId = "builtin-twilight",
                    pinnedAppPackages = listOf(
                        "com.google.android.youtube.tv",
                        "com.netflix.ninja",
                        "com.spotify.tv.android"
                    )
                )
            )
        )
        runCatching {
            storeFile.writeText(json.encodeToString(defaultStore))
        }
        return defaultStore
    }

    /**
     * One-time migration: moves any legacy global events/reminders/contacts/launchCounts
     * strictly into the profile that originally owned them (preferring the first profile
     * with Apple iCloud configured, otherwise activeProfileId) and clears legacy globals
     * so other profiles can NEVER see another user's private calendar or reminders.
     */
    private fun migrateLegacyGlobalData(parsed: PersistedStore): PersistedStore {
        val hasLegacy = parsed.localEvents.isNotEmpty() ||
            parsed.localReminders.isNotEmpty() ||
            parsed.localContacts.isNotEmpty() ||
            parsed.appLaunchCounts.isNotEmpty()
        if (!hasLegacy) return parsed

        val ownerId = parsed.profiles
            .firstOrNull {
                it.appleCloud.enabled ||
                    it.appleCloud.webcalUrl.isNotBlank() ||
                    it.appleCloud.appleId.isNotBlank()
            }?.id
            ?: parsed.profiles.find { it.id == parsed.activeProfileId }?.id
            ?: parsed.profiles.first().id

        val nextEvents = parsed.profileEvents.toMutableMap()
        if (parsed.localEvents.isNotEmpty() && nextEvents[ownerId].isNullOrEmpty()) {
            nextEvents[ownerId] = parsed.localEvents.map { it.copy(profileId = ownerId) }
        }

        val nextReminders = parsed.profileReminders.toMutableMap()
        if (parsed.localReminders.isNotEmpty() && nextReminders[ownerId].isNullOrEmpty()) {
            nextReminders[ownerId] = parsed.localReminders.map { it.copy(profileId = ownerId) }
        }

        val nextContacts = parsed.profileContacts.toMutableMap()
        if (parsed.localContacts.isNotEmpty() && nextContacts[ownerId].isNullOrEmpty()) {
            nextContacts[ownerId] = parsed.localContacts.map { it.copy(profileId = ownerId) }
        }

        val nextLaunches = parsed.profileAppLaunchCounts.toMutableMap()
        if (parsed.appLaunchCounts.isNotEmpty() && nextLaunches[ownerId].isNullOrEmpty()) {
            nextLaunches[ownerId] = parsed.appLaunchCounts
        }

        val migrated = parsed.copy(
            localEvents = emptyList(),
            localReminders = emptyList(),
            localContacts = emptyList(),
            appLaunchCounts = emptyMap(),
            profileEvents = nextEvents,
            profileReminders = nextReminders,
            profileContacts = nextContacts,
            profileAppLaunchCounts = nextLaunches
        )
        runCatching {
            storeFile.writeText(json.encodeToString(migrated))
        }
        return migrated
    }

    @Synchronized
    private fun persist(next: PersistedStore) {
        _store.value = next
        runCatching {
            storeFile.writeText(json.encodeToString(next))
        }
    }

    fun activeProfile(): UserProfile {
        val current = _store.value
        return current.profiles.find { it.id == current.activeProfileId }
            ?: current.profiles.first()
    }

    fun eventsForProfile(profileId: String): List<CalendarEvent> =
        _store.value.profileEvents[profileId].orEmpty()

    fun remindersForProfile(profileId: String): List<ReminderItem> =
        _store.value.profileReminders[profileId].orEmpty()

    fun contactsForProfile(profileId: String): List<ContactItem> =
        _store.value.profileContacts[profileId].orEmpty()

    fun appLaunchCountsForProfile(profileId: String): Map<String, Int> =
        _store.value.profileAppLaunchCounts[profileId].orEmpty()

    fun profileDataMap(): Map<String, ProfileDataBucket> {
        val cur = _store.value
        return cur.profiles.associate { p ->
            p.id to ProfileDataBucket(
                events = cur.profileEvents[p.id].orEmpty(),
                reminders = cur.profileReminders[p.id].orEmpty(),
                contacts = cur.profileContacts[p.id].orEmpty()
            )
        }
    }

    fun allPhotos(): List<PhotoItem> {
        val cur = _store.value
        val hidden = cur.hiddenBuiltinPhotoIds.toSet()
        val builtins = builtinPhotos
            .filterNot { hidden.contains(it.id) }
            .map { base ->
                val ov = cur.builtinPhotoOverrides[base.id]
                if (ov != null) {
                    base.copy(
                        caption = ov.caption,
                        location = ov.location,
                        folder = ov.folder.ifBlank { base.folder },
                        includeInScreensaver = ov.includeInScreensaver
                    )
                } else {
                    base
                }
            }
        return cur.photos + builtins
    }

    fun photosForProfile(profileId: String): List<PhotoItem> =
        allPhotos().filter { it.profileId.isEmpty() || it.profileId == profileId }

    fun photoFile(photoId: String): File? {
        val item = _store.value.photos.find { it.id == photoId } ?: return null
        val file = File(photosDir, item.filename)
        return if (file.exists()) file else null
    }

    fun saveProfile(profile: UserProfile): UserProfile {
        val cur = _store.value
        val existing = cur.profiles.find { it.id == profile.id }
        val merged = if (existing != null && profile.avatarPhotoUrl.isBlank() && existing.avatarPhotoUrl.isNotBlank()) {
            profile.copy(avatarPhotoUrl = existing.avatarPhotoUrl)
        } else {
            profile
        }
        val updated = if (existing != null) {
            cur.profiles.map { if (it.id == merged.id) merged else it }
        } else {
            cur.profiles + merged
        }
        persist(cur.copy(profiles = updated))
        return merged
    }

    fun deleteProfile(id: String) {
        val cur = _store.value
        if (cur.profiles.size <= 1) return
        val remaining = cur.profiles.filterNot { it.id == id }
        val nextActive = if (cur.activeProfileId == id) remaining.first().id else cur.activeProfileId

        // Clean up private photos and avatar belonging solely to this deleted profile
        cur.photos.filter { it.profileId == id }.forEach { photo ->
            runCatching { File(photosDir, photo.filename).delete() }
        }
        avatarsDir.listFiles()
            ?.filter { it.name.startsWith("${id}_") || it.name == "$id.jpg" }
            ?.forEach { runCatching { it.delete() } }

        persist(
            cur.copy(
                profiles = remaining,
                activeProfileId = nextActive,
                photos = cur.photos.filterNot { it.profileId == id },
                profileEvents = cur.profileEvents - id,
                profileReminders = cur.profileReminders - id,
                profileContacts = cur.profileContacts - id,
                profileAppLaunchCounts = cur.profileAppLaunchCounts - id
            )
        )
    }

    fun setActiveProfile(id: String) {
        val cur = _store.value
        if (cur.profiles.any { it.id == id }) {
            persist(cur.copy(activeProfileId = id))
        }
    }

    fun markCompanionPaired() {
        val cur = _store.value
        if (!cur.companionPaired) {
            persist(cur.copy(companionPaired = true))
        }
    }

    fun resetCompanionPaired() {
        val cur = _store.value
        persist(cur.copy(companionPaired = false))
    }

    fun updateOnboarding(step: Int? = null, completed: Boolean? = null) {
        val cur = _store.value
        persist(
            cur.copy(
                onboardingStep = step ?: cur.onboardingStep,
                onboardingCompleted = completed ?: cur.onboardingCompleted,
                companionPaired = if (completed == true || (step != null && step > 0)) true else cur.companionPaired
            )
        )
    }

    fun resetAll() {
        photosDir.listFiles()?.forEach { it.delete() }
        avatarsDir.listFiles()?.forEach { it.delete() }
        storeFile.delete()
        val fresh = loadOrCreateDefault()
        persist(fresh)
    }

    fun setCompanionHostOverride(host: String) {
        val cur = _store.value
        if (cur.companionHostOverride != host) {
            persist(cur.copy(companionHostOverride = host.trim()))
        }
    }

    fun recordAppLaunch(packageName: String, profileId: String = activeProfile().id) {
        val cur = _store.value
        val allMaps = cur.profileAppLaunchCounts.toMutableMap()
        val profileMap = allMaps[profileId].orEmpty().toMutableMap()
        profileMap[packageName] = (profileMap[packageName] ?: 0) + 1
        allMaps[profileId] = profileMap
        persist(cur.copy(profileAppLaunchCounts = allMaps))
    }

    fun toggleFavoriteApp(packageName: String) {
        val active = activeProfile()
        val next = if (active.pinnedAppPackages.contains(packageName)) {
            active.pinnedAppPackages - packageName
        } else {
            active.pinnedAppPackages + packageName
        }
        saveProfile(active.copy(pinnedAppPackages = next))
    }

    fun saveProfileAvatar(profileId: String, dataBase64: String): String {
        val bytes = Base64.decode(dataBase64, Base64.DEFAULT)
        avatarsDir.listFiles()?.filter { it.name.startsWith("${profileId}_") || it.name == "$profileId.jpg" }?.forEach { it.delete() }
        val ts = System.currentTimeMillis()
        val file = File(avatarsDir, "${profileId}_${ts}.jpg")
        file.writeBytes(bytes)
        val url = "/media/avatars/$profileId?t=$ts"
        val cur = _store.value
        val updated = cur.profiles.map {
            if (it.id == profileId) it.copy(avatarPhotoUrl = url) else it
        }
        persist(cur.copy(profiles = updated))
        return url
    }

    fun avatarFile(profileId: String): File? {
        val latest = avatarsDir.listFiles()
            ?.filter { it.name.startsWith("${profileId}_") || it.name == "$profileId.jpg" }
            ?.maxByOrNull { it.lastModified() }
        return if (latest != null && latest.exists()) latest else null
    }

    fun saveUploadedPhoto(req: PhotoUploadRequest): PhotoItem {
        val id = "photo-${System.currentTimeMillis()}"
        val ext = req.filename.substringAfterLast('.', "jpg").lowercase().take(5)
        val safeName = "$id.$ext"
        val bytes = Base64.decode(req.dataBase64, Base64.DEFAULT)
        File(photosDir, safeName).writeBytes(bytes)

        val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val uploader = req.uploadedBy.ifBlank { activeProfile().name }
        val item = PhotoItem(
            id = id,
            filename = safeName,
            caption = req.caption.trim(),
            location = req.location.trim(),
            folder = req.folder.ifBlank { "Shared" },
            uploadedBy = uploader,
            profileId = req.profileId,
            includeInScreensaver = req.includeInScreensaver,
            uploadedAt = dateStr,
            url = "/media/photos/$id"
        )
        val cur = _store.value
        persist(cur.copy(photos = listOf(item) + cur.photos))
        return item
    }

    fun updatePhoto(photo: PhotoItem) {
        val cur = _store.value
        if (photo.id.startsWith("builtin-")) {
            val nextOverrides = cur.builtinPhotoOverrides.toMutableMap()
            nextOverrides[photo.id] = photo
            persist(cur.copy(builtinPhotoOverrides = nextOverrides))
            return
        }
        persist(cur.copy(photos = cur.photos.map { if (it.id == photo.id) photo else it }))
    }

    fun deletePhoto(id: String) {
        val cur = _store.value
        if (id.startsWith("builtin-")) {
            val nextHidden = (cur.hiddenBuiltinPhotoIds + id).distinct()
            persist(cur.copy(hiddenBuiltinPhotoIds = nextHidden))
            return
        }
        val target = cur.photos.find { it.id == id }
        if (target != null) {
            File(photosDir, target.filename).delete()
        }
        persist(cur.copy(photos = cur.photos.filterNot { it.id == id }))
    }

    fun renameInput(inputId: String, customLabel: String) {
        val cur = _store.value
        val nextMap = cur.customInputLabels.toMutableMap()
        if (customLabel.isBlank()) nextMap.remove(inputId) else nextMap[inputId] = customLabel
        persist(cur.copy(customInputLabels = nextMap))
    }

    fun addLocalReminder(
        title: String,
        dueDate: String,
        profileId: String = activeProfile().id
    ) {
        val cur = _store.value
        val item = ReminderItem(
            id = "rem-${System.currentTimeMillis()}",
            title = title,
            dueDate = dueDate.ifBlank { "Today" },
            completed = false,
            listName = "ACE TV",
            source = "local",
            profileId = profileId
        )
        val nextMap = cur.profileReminders.toMutableMap()
        nextMap[profileId] = listOf(item) + nextMap[profileId].orEmpty()
        persist(cur.copy(profileReminders = nextMap))
    }

    fun toggleReminder(id: String, profileId: String? = null) {
        val cur = _store.value
        val nextMap = cur.profileReminders.mapValues { (pid, list) ->
            if (profileId != null && pid != profileId) list
            else list.map { if (it.id == id) it.copy(completed = !it.completed) else it }
        }
        persist(cur.copy(profileReminders = nextMap))
    }

    fun deleteReminder(id: String, profileId: String? = null) {
        val cur = _store.value
        val nextMap = cur.profileReminders.mapValues { (pid, list) ->
            if (profileId != null && pid != profileId) list
            else list.filterNot { it.id == id }
        }
        persist(cur.copy(profileReminders = nextMap))
    }

    fun updateAppleSyncResults(
        profileId: String,
        events: List<CalendarEvent>,
        reminders: List<ReminderItem>,
        contacts: List<ContactItem>,
        status: String
    ) {
        val cur = _store.value
        val timestamp = SimpleDateFormat("HH:mm, MMM d", Locale.getDefault()).format(Date())
        val updatedProfiles = cur.profiles.map { p ->
            if (p.id == profileId) {
                p.copy(
                    appleCloud = p.appleCloud.copy(
                        lastSyncedAt = timestamp,
                        lastSyncStatus = status
                    )
                )
            } else p
        }

        val existingLocalEvents = cur.profileEvents[profileId].orEmpty().filter { it.source == "local" }
        val existingLocalReminders = cur.profileReminders[profileId].orEmpty().filter { it.source == "local" }

        val nextEvents = cur.profileEvents.toMutableMap()
        nextEvents[profileId] = events.map { it.copy(profileId = profileId) } + existingLocalEvents

        val nextReminders = cur.profileReminders.toMutableMap()
        nextReminders[profileId] = reminders.map { it.copy(profileId = profileId) } + existingLocalReminders

        val nextContacts = cur.profileContacts.toMutableMap()
        nextContacts[profileId] = contacts.map { it.copy(profileId = profileId) }

        persist(
            cur.copy(
                profiles = updatedProfiles,
                profileEvents = nextEvents,
                profileReminders = nextReminders,
                profileContacts = nextContacts
            )
        )
    }
}
