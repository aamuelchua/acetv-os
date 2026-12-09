package com.acetv.os.data

import android.content.Context
import android.graphics.BitmapFactory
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

    val builtinLandscapesFolder = PhotoFolder(
        id = "builtin-landscapes",
        name = "Landscapes",
        ownerProfileId = "",
        isPublic = true,
        collageEnabled = false,
        createdAt = "Built-in"
    )

    val builtinPhotos: List<PhotoItem> = listOf(
        PhotoItem(
            id = "builtin-atacama",
            filename = "atacama.jpg",
            caption = "Valle de la Luna",
            location = "Atacama Desert, Chile",
            folder = "Landscapes",
            folderIds = listOf("builtin-landscapes"),
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1509316975850-ff9c5deb0cd9?w=1920&q=80",
            width = 1920,
            height = 1080
        ),
        PhotoItem(
            id = "builtin-twilight",
            filename = "twilight.jpg",
            caption = "Alpine Twilight Lake",
            location = "Queenstown, New Zealand",
            folder = "Landscapes",
            folderIds = listOf("builtin-landscapes"),
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1920&q=80",
            width = 1920,
            height = 1080
        ),
        PhotoItem(
            id = "builtin-aurora",
            filename = "aurora.jpg",
            caption = "Northern Lights",
            location = "Tromsø, Norway",
            folder = "Landscapes",
            folderIds = listOf("builtin-landscapes"),
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1531366936337-7c912a4589a7?w=1920&q=80",
            width = 1920,
            height = 1080
        ),
        PhotoItem(
            id = "builtin-kyoto",
            filename = "kyoto.jpg",
            caption = "Misty Cedar Forest",
            location = "Kyoto, Japan",
            folder = "Landscapes",
            folderIds = listOf("builtin-landscapes"),
            uploadedBy = "ACE TV",
            profileId = "",
            includeInScreensaver = true,
            uploadedAt = "Built-in",
            url = "https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?w=1920&q=80",
            width = 1920,
            height = 1080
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
        val migratedGlobal = if (hasLegacy) {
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

            parsed.copy(
                localEvents = emptyList(),
                localReminders = emptyList(),
                localContacts = emptyList(),
                appLaunchCounts = emptyMap(),
                profileEvents = nextEvents,
                profileReminders = nextReminders,
                profileContacts = nextContacts,
                profileAppLaunchCounts = nextLaunches
            )
        } else parsed

        // Migrate legacy photo.folder strings into persisted PhotoFolder objects + photo.folderIds
        // Also repair any photo whose uploadedBy matches a profile's name but profileId was mismatched!
        val needsPhotoMigration = migratedGlobal.photos.any { p ->
            (p.folderIds.isEmpty() && p.folder.isNotBlank()) ||
                p.profileId.isBlank() ||
                (p.uploadedBy.isNotBlank() &&
                    migratedGlobal.profiles.any {
                        it.name.equals(p.uploadedBy, ignoreCase = true) && it.id != p.profileId
                    })
        }
        val finalStore = if (needsPhotoMigration) {
            val defaultOwner = migratedGlobal.profiles.find { it.id == migratedGlobal.activeProfileId }?.id
                ?: migratedGlobal.profiles.first().id
            val foldersList = migratedGlobal.photoFolders.toMutableList()
            val updatedPhotos = migratedGlobal.photos.map { photo ->
                val matchedByUploader = migratedGlobal.profiles.find {
                    it.name.equals(photo.uploadedBy.trim(), ignoreCase = true)
                }?.id
                val owner = matchedByUploader ?: photo.profileId.ifBlank { defaultOwner }
                val legacyName = photo.folder.trim()
                val nextFolderIds = photo.folderIds.toMutableList()
                if (legacyName.isNotBlank() && !legacyName.equals("Landscapes", ignoreCase = true)) {
                    val existingFolder = foldersList.find {
                        it.ownerProfileId == owner && it.name.equals(legacyName, ignoreCase = true)
                    }
                    val folderObj = existingFolder ?: PhotoFolder(
                        id = "folder-${owner.take(12)}-${legacyName.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
                        name = legacyName,
                        ownerProfileId = owner,
                        isPublic = legacyName.equals("Shared", ignoreCase = true),
                        collageEnabled = false,
                        createdAt = photo.uploadedAt
                    ).also { foldersList.add(it) }
                    if (!nextFolderIds.contains(folderObj.id)) {
                        nextFolderIds.add(folderObj.id)
                    }
                }
                photo.copy(
                    profileId = owner,
                    folderIds = nextFolderIds.distinct()
                )
            }
            migratedGlobal.copy(
                photos = updatedPhotos,
                photoFolders = foldersList.distinctBy { it.id }
            )
        } else migratedGlobal

        if (hasLegacy || needsPhotoMigration) {
            runCatching {
                storeFile.writeText(json.encodeToString(finalStore))
            }
        }
        return finalStore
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

    fun allFolders(): List<PhotoFolder> {
        val cur = _store.value
        val hasBuiltinOverride = cur.photoFolders.any { it.id == builtinLandscapesFolder.id }
        return if (hasBuiltinOverride) cur.photoFolders else listOf(builtinLandscapesFolder) + cur.photoFolders
    }

    fun foldersForProfile(profileId: String): List<PhotoFolder> =
        allFolders().filter { f ->
            f.ownerProfileId.isEmpty() || f.ownerProfileId == profileId || f.isPublic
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
                        folderIds = ov.folderIds.ifEmpty { base.folderIds }.distinct(),
                        includeInScreensaver = ov.includeInScreensaver
                    )
                } else {
                    base
                }
            }
        return cur.photos + builtins
    }

    /**
     * Strictly scoped photos visible to [profileId]:
     * - Built-in landscapes (profileId == "")
     * - Photos owned by [profileId]
     * - Photos placed inside a PUBLIC folder (isPublic == true) owned by another family member
     */
    fun photosForProfile(profileId: String): List<PhotoItem> {
        val publicFolderIds = allFolders()
            .filter { it.isPublic && it.ownerProfileId.isNotBlank() && it.ownerProfileId != profileId }
            .map { it.id }
            .toSet()
        return allPhotos().filter { photo ->
            photo.profileId.isEmpty() ||
                photo.profileId == profileId ||
                photo.folderIds.any { publicFolderIds.contains(it) }
        }
    }

    fun saveFolder(folder: PhotoFolder): PhotoFolder {
        val cur = _store.value
        val cleanName = folder.name.trim().ifBlank { "Untitled Album" }
        val normalized = folder.copy(
            id = folder.id.ifBlank { "folder-${System.currentTimeMillis()}" },
            name = cleanName,
            createdAt = folder.createdAt.ifBlank {
                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
            }
        )
        val exists = cur.photoFolders.any { it.id == normalized.id }
        val updated = if (exists) {
            cur.photoFolders.map { if (it.id == normalized.id) normalized else it }
        } else {
            cur.photoFolders + normalized
        }
        persist(cur.copy(photoFolders = updated))
        return normalized
    }

    fun deleteFolder(folderId: String, requesterProfileId: String? = null) {
        if (folderId == builtinLandscapesFolder.id) return
        val cur = _store.value
        val target = cur.photoFolders.find { it.id == folderId } ?: return
        if (requesterProfileId != null &&
            target.ownerProfileId.isNotBlank() &&
            target.ownerProfileId != requesterProfileId
        ) {
            return
        }
        val nextFolders = cur.photoFolders.filterNot { it.id == folderId }
        val nextPhotos = cur.photos.map { p ->
            if (p.folderIds.contains(folderId)) {
                val remIds = p.folderIds.filterNot { it == folderId }
                val nextLegacy = nextFolders.find { it.id == remIds.firstOrNull() }?.name.orEmpty()
                p.copy(folderIds = remIds, folder = nextLegacy)
            } else p
        }
        val nextProfiles = cur.profiles.map { prof ->
            if (prof.screensaverFolder == folderId || prof.screensaverFolder.equals(target.name, ignoreCase = true)) {
                prof.copy(screensaverFolder = "")
            } else prof
        }
        persist(cur.copy(photoFolders = nextFolders, photos = nextPhotos, profiles = nextProfiles))
    }

    fun batchUpdatePhotoFolders(req: BatchPhotoFolderRequest) {
        val cur = _store.value
        val photoSet = req.photoIds.toSet()
        if (photoSet.isEmpty()) return
        val validAddIds = req.addFolderIds.filter { it.isNotBlank() }.distinct()
        val validRemoveIds = req.removeFolderIds.toSet()
        val allFoldersById = allFolders().associateBy { it.id }
        val requesterName = cur.profiles.find { it.id == req.profileId }?.name.orEmpty()

        val updatedPhotos = cur.photos.map { photo ->
            if (!photoSet.contains(photo.id)) return@map photo
            val matchesByName = requesterName.isNotBlank() && photo.uploadedBy.equals(requesterName, ignoreCase = true)
            // Only the owner (or matched uploader) can reorganize their own photos
            if (req.profileId.isNotBlank() && photo.profileId.isNotBlank() && photo.profileId != req.profileId && !matchesByName) {
                return@map photo
            }
            val nextIds = (photo.folderIds.filterNot { validRemoveIds.contains(it) } + validAddIds).distinct()
            val primaryName = nextIds.firstOrNull()?.let { allFoldersById[it]?.name }.orEmpty()
            photo.copy(
                profileId = if (matchesByName && req.profileId.isNotBlank()) req.profileId else photo.profileId,
                folderIds = nextIds,
                folder = primaryName
            )
        }
        persist(cur.copy(photos = updatedPhotos))
    }

    fun adminBulkUpdatePhotos(req: AdminBulkPhotoRequest) {
        val cur = _store.value
        val photoSet = req.photoIds.toSet()
        if (photoSet.isEmpty()) return

        if (req.delete) {
            val builtinIds = photoSet.filter { it.startsWith("builtin-") }
            val userPhotosToDelete = cur.photos.filter { photoSet.contains(it.id) }
            userPhotosToDelete.forEach { target ->
                runCatching { File(photosDir, target.filename).delete() }
            }
            persist(
                cur.copy(
                    photos = cur.photos.filterNot { photoSet.contains(it.id) },
                    hiddenBuiltinPhotoIds = (cur.hiddenBuiltinPhotoIds + builtinIds).distinct()
                )
            )
            return
        }

        val validAddIds = req.addFolderIds.filter { it.isNotBlank() }.distinct()
        val validRemoveIds = req.removeFolderIds.toSet()
        val allFoldersById = allFolders().associateBy { it.id }
        val newOwnerProfile = req.ownerProfileId?.let { oid ->
            if (oid.isBlank()) null else cur.profiles.find { it.id == oid }
        }

        val updatedPhotos = cur.photos.map { photo ->
            if (!photoSet.contains(photo.id)) return@map photo
            val nextIds = (photo.folderIds.filterNot { validRemoveIds.contains(it) } + validAddIds).distinct()
            val primaryName = nextIds.firstOrNull()?.let { allFoldersById[it]?.name }.orEmpty()
            photo.copy(
                profileId = req.ownerProfileId ?: photo.profileId,
                uploadedBy = newOwnerProfile?.name ?: photo.uploadedBy,
                folderIds = nextIds,
                folder = primaryName,
                location = req.location ?: photo.location,
                includeInScreensaver = req.includeInScreensaver ?: photo.includeInScreensaver
            )
        }
        persist(cur.copy(photos = updatedPhotos))
    }

    fun unbindDeviceIp(profileId: String, ip: String) {
        val cleanIp = ip.trim()
        val cur = _store.value
        val updated = cur.profiles.map { p ->
            if (p.id == profileId) p.copy(knownDeviceIps = p.knownDeviceIps.filterNot { it == cleanIp }) else p
        }
        persist(cur.copy(profiles = updated))
    }

    fun bindDeviceIp(profileId: String, ip: String) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank() || cleanIp == "127.0.0.1" || cleanIp == "::1" || cleanIp.startsWith("0.")) return
        val cur = _store.value
        if (cur.profiles.none { it.id == profileId }) return
        val alreadyBound = cur.profiles.find { it.id == profileId }?.knownDeviceIps?.contains(cleanIp) == true
        val boundElsewhere = cur.profiles.any { it.id != profileId && it.knownDeviceIps.contains(cleanIp) }
        if (alreadyBound && !boundElsewhere) return
        val updated = cur.profiles.map { p ->
            when {
                p.id == profileId -> p.copy(knownDeviceIps = (p.knownDeviceIps + cleanIp).distinct())
                p.knownDeviceIps.contains(cleanIp) -> p.copy(knownDeviceIps = p.knownDeviceIps.filterNot { it == cleanIp })
                else -> p
            }
        }
        persist(cur.copy(profiles = updated))
    }

    fun profileForDeviceIp(ip: String): UserProfile? {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return null
        return _store.value.profiles.find { it.knownDeviceIps.contains(cleanIp) }
    }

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
                photoFolders = cur.photoFolders.filterNot { it.ownerProfileId == id },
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
        val id = "photo-${System.currentTimeMillis()}-${(100..999).random()}"
        val ext = req.filename.substringAfterLast('.', "jpg").lowercase().take(5)
        val safeName = "$id.$ext"
        val bytes = Base64.decode(req.dataBase64, Base64.DEFAULT)
        val outFile = File(photosDir, safeName)
        outFile.writeBytes(bytes)

        // Determine actual pixel dimensions for portrait/collage support
        var imgWidth = req.width
        var imgHeight = req.height
        if (imgWidth <= 0 || imgHeight <= 0) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                imgWidth = opts.outWidth.coerceAtLeast(0)
                imgHeight = opts.outHeight.coerceAtLeast(0)
            }
        }

        val ownerProfileId = req.profileId.ifBlank { activeProfile().id }
        val ownerProfile = _store.value.profiles.find { it.id == ownerProfileId } ?: activeProfile()
        val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val uploader = req.uploadedBy.ifBlank { ownerProfile.name }

        val cur = _store.value
        val resolvedFolderIds = req.folderIds.filter { it.isNotBlank() }.toMutableList()
        var nextFolders = cur.photoFolders

        // Support legacy folder name if folderIds wasn't explicitly passed
        val legacyName = req.folder.trim()
        if (resolvedFolderIds.isEmpty() && legacyName.isNotBlank() &&
            !legacyName.equals("Personal", ignoreCase = true) &&
            !legacyName.equals("All Photos", ignoreCase = true) &&
            !legacyName.equals("Landscapes", ignoreCase = true)
        ) {
            val match = allFolders().find {
                it.id == legacyName ||
                    (it.ownerProfileId == ownerProfileId && it.name.equals(legacyName, ignoreCase = true))
            }
            if (match != null) {
                resolvedFolderIds.add(match.id)
            } else {
                val created = PhotoFolder(
                    id = "folder-${System.currentTimeMillis()}",
                    name = legacyName,
                    ownerProfileId = ownerProfileId,
                    isPublic = false,
                    collageEnabled = false,
                    createdAt = dateStr
                )
                nextFolders = nextFolders + created
                resolvedFolderIds.add(created.id)
            }
        }

        val dedupedFolderIds = resolvedFolderIds.distinct()
        val primaryFolderName = dedupedFolderIds.firstOrNull()?.let { fid ->
            (listOf(builtinLandscapesFolder) + nextFolders).find { it.id == fid }?.name
        }.orEmpty()

        val item = PhotoItem(
            id = id,
            filename = safeName,
            caption = req.caption.trim(),
            location = req.location.trim(),
            folder = primaryFolderName,
            folderIds = dedupedFolderIds,
            uploadedBy = uploader,
            profileId = ownerProfileId,
            includeInScreensaver = req.includeInScreensaver,
            uploadedAt = dateStr,
            url = "/media/photos/$id",
            width = imgWidth,
            height = imgHeight
        )
        persist(cur.copy(photos = listOf(item) + cur.photos, photoFolders = nextFolders))
        return item
    }

    fun updatePhoto(photo: PhotoItem) {
        val cur = _store.value
        val normalized = photo.copy(folderIds = photo.folderIds.filter { it.isNotBlank() }.distinct())
        if (normalized.id.startsWith("builtin-")) {
            val nextOverrides = cur.builtinPhotoOverrides.toMutableMap()
            nextOverrides[normalized.id] = normalized
            persist(cur.copy(builtinPhotoOverrides = nextOverrides))
            return
        }
        persist(cur.copy(photos = cur.photos.map { if (it.id == normalized.id) normalized else it }))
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

    fun setAirPlaySpeakerConfig(enabled: Boolean? = null, name: String? = null) {
        val cur = _store.value
        val nextEnabled = enabled ?: cur.airPlaySpeakerEnabled
        val nextName = name?.trim()?.takeIf { it.isNotBlank() } ?: cur.airPlaySpeakerName
        persist(
            cur.copy(
                airPlaySpeakerEnabled = nextEnabled,
                airPlaySpeakerName = nextName
            )
        )
    }
}
