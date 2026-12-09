package com.acetv.os.server

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.acetv.os.data.AppleCloudService
import com.acetv.os.data.ProfileRepository
import com.acetv.os.data.SonyAudioService
import com.acetv.os.data.TvSystemService
import com.acetv.os.model.*
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.FileInputStream

class CompanionServer(
    private val context: Context,
    private val repo: ProfileRepository,
    private val systemService: TvSystemService,
    private val appleCloudService: AppleCloudService,
    private val sonyAudioService: SonyAudioService,
    private val getNowPlaying: () -> NowPlayingInfo,
    private val onNowPlayingRefreshed: (NowPlayingInfo) -> Unit,
    private val getStatus: () -> TvStatus,
    private val onRemoteCommand: (String, String?) -> Unit,
    val port: Int = 8080
) : NanoHTTPD(port) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var mdnsResponder: MdnsHostnameResponder? = null

    init {
        // Android's default java.io.tmpdir is often non-writable; use app cacheDir so
        // NanoHTTPD can cleanly buffer photo & avatar uploads larger than 1KB!
        setTempFileManagerFactory {
            object : TempFileManager {
                private val tempFiles = mutableListOf<TempFile>()
                override fun clear() {
                    tempFiles.forEach { runCatching { it.delete() } }
                    tempFiles.clear()
                }
                override fun createTempFile(filenameHint: String?): TempFile {
                    val f = DefaultTempFile(context.cacheDir)
                    tempFiles.add(f)
                    return f
                }
            }
        }
    }

    fun startWithMdns() {
        runCatching { start(SOCKET_READ_TIMEOUT, false) }
        registerMdns()
        mdnsResponder = MdnsHostnameResponder(
            context = context,
            hostname = "acetvos",
            httpPort = port,
            getIpAddress = { systemService.getLocalIpAddress() }
        ).also { it.start() }
    }

    fun stopWithMdns() {
        runCatching { mdnsResponder?.stop() }
        mdnsResponder = null
        runCatching {
            registrationListener?.let { nsdManager?.unregisterService(it) }
        }
        runCatching { stop() }
    }

    private fun registerMdns() {
        runCatching {
            val info = NsdServiceInfo().apply {
                serviceName = "ACE-TV-Companion"
                serviceType = "_http._tcp."
                port = this@CompanionServer.port
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo?) {}
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {}
                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo?) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {}
            }
            nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            registrationListener = listener
            nsdManager?.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri.trimEnd('/').ifEmpty { "/" }
        val method = session.method

        if (method == Method.OPTIONS) {
            return cors(newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, ""))
        }

        return try {
            when {
                // Full State (strictly scoped to requested or active profile, plus per-profile data map)
                uri == "/api/state" && method == Method.GET -> {
                    val store = repo.store.value
                    val ip = extractClientIp(session)
                    val matchedByIp = repo.profileForDeviceIp(ip)?.id.orEmpty()
                    val requestedProfileId = session.parameters["profileId"]?.firstOrNull()
                        ?.takeIf { id -> store.profiles.any { it.id == id } }
                        ?: store.activeProfileId
                    val payload = FullApiState(
                        status = getStatus(),
                        profiles = store.profiles,
                        photos = repo.photosForProfile(requestedProfileId),
                        folders = repo.foldersForProfile(requestedProfileId),
                        apps = systemService.getInstalledApps(),
                        inputs = systemService.getTvInputs(store.customInputLabels),
                        events = repo.eventsForProfile(requestedProfileId),
                        reminders = repo.remindersForProfile(requestedProfileId),
                        contacts = repo.contactsForProfile(requestedProfileId),
                        profileData = repo.profileDataMap(),
                        nowPlaying = getNowPlaying(),
                        clientIp = ip,
                        matchedProfileId = matchedByIp
                    )
                    jsonResp(json.encodeToString(payload))
                }

                // Admin Full State (unrestricted platform-wide view across all profiles, photos & folders)
                uri == "/api/admin/state" && method == Method.GET -> {
                    val store = repo.store.value
                    val ip = extractClientIp(session)
                    val payload = AdminFullState(
                        status = getStatus(),
                        profiles = store.profiles,
                        photos = repo.allPhotos(),
                        folders = repo.allFolders(),
                        inputs = systemService.getTvInputs(store.customInputLabels),
                        nowPlaying = getNowPlaying(),
                        clientIp = ip
                    )
                    jsonResp(json.encodeToString(payload))
                }

                // Admin Bulk Photo Operations (reassign owner, add/remove folders, edit location, toggle screensaver, delete)
                uri == "/api/admin/photos/bulk" && method == Method.POST -> {
                    val req = json.decodeFromString<AdminBulkPhotoRequest>(readBody(session))
                    repo.adminBulkUpdatePhotos(req)
                    jsonResp("""{"ok":true}""")
                }

                // Admin Delete Any Folder
                uri.startsWith("/api/admin/folders/") && method == Method.DELETE -> {
                    val id = java.net.URLDecoder.decode(uri.removePrefix("/api/admin/folders/"), "UTF-8")
                    repo.deleteFolder(id, requesterProfileId = null)
                    jsonResp("""{"ok":true}""")
                }

                // Admin Bind / Unbind Device IP to a Profile
                uri == "/api/admin/profiles/ips" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val action = obj["action"]?.jsonPrimitive?.content.orEmpty().lowercase()
                    val profileId = obj["profileId"]?.jsonPrimitive?.content.orEmpty()
                    val ip = obj["ip"]?.jsonPrimitive?.content.orEmpty()
                    if (action == "unbind") {
                        repo.unbindDeviceIp(profileId, ip)
                    } else if (ip.isNotBlank() && profileId.isNotBlank()) {
                        repo.bindDeviceIp(profileId, ip)
                    }
                    jsonResp("""{"ok":true}""")
                }

                // Live Now Playing endpoint (instant sync for web app, zero lag)
                uri == "/api/now-playing" && method == Method.GET -> {
                    val current = getNowPlaying()
                    val ageMs = System.currentTimeMillis() - current.updatedAtMs
                    val fresh = if (ageMs > 1200L) {
                        runBlocking { sonyAudioService.pollNowPlaying() }.also {
                            onNowPlayingRefreshed(it)
                        }
                    } else {
                        current
                    }
                    jsonResp(json.encodeToString(fresh))
                }

                // Configure Built-in AirPlay Home Speaker mode
                uri == "/api/settings/airplay" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val enabled = obj["enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                    val name = obj["name"]?.jsonPrimitive?.content
                    repo.setAirPlaySpeakerConfig(enabled = enabled, name = name)
                    val st = repo.store.value
                    jsonResp("""{"ok":true,"airPlaySpeakerEnabled":${st.airPlaySpeakerEnabled},"airPlaySpeakerName":${json.encodeToString(st.airPlaySpeakerName)}}""")
                }

                // Save Profile
                uri == "/api/profiles" && method == Method.POST -> {
                    val body = readBody(session)
                    val profile = json.decodeFromString<UserProfile>(body)
                    val saved = repo.saveProfile(profile)
                    jsonResp(json.encodeToString(saved))
                }

                // Set Active Profile (also binds the calling phone's IP to this profile for LAN auto-detect)
                uri == "/api/profiles/active" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val id = obj["profileId"]?.jsonPrimitive?.content.orEmpty()
                    val bindIp = obj["bindIp"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true
                    val ip = extractClientIp(session)
                    repo.setActiveProfile(id)
                    if (bindIp && ip.isNotBlank()) {
                        repo.bindDeviceIp(id, ip)
                    }
                    repo.markCompanionPaired()
                    jsonResp("""{"ok":true,"clientIp":"$ip"}""")
                }

                // Upload Profile Avatar
                uri.startsWith("/api/profiles/") && uri.endsWith("/avatar") && method == Method.POST -> {
                    val rawId = uri.removePrefix("/api/profiles/").removeSuffix("/avatar")
                    val id = java.net.URLDecoder.decode(rawId, "UTF-8")
                    val bodyStr = readBody(session)
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    val b64 = obj["dataBase64"]?.jsonPrimitive?.content.orEmpty()
                    if (b64.isBlank()) {
                        return cors(newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", """{"error":"Empty image payload"}"""))
                    }
                    val url = repo.saveProfileAvatar(id, b64)
                    jsonResp("""{"ok":true,"avatarPhotoUrl":"$url"}""")
                }

                // Delete Profile
                uri.startsWith("/api/profiles/") && method == Method.DELETE -> {
                    val id = uri.removePrefix("/api/profiles/")
                    repo.deleteProfile(id)
                    jsonResp("""{"ok":true}""")
                }

                // Photo Folders CRUD (private / public / collage)
                uri == "/api/folders" && method == Method.POST -> {
                    val folder = json.decodeFromString<PhotoFolder>(readBody(session))
                    val saved = repo.saveFolder(folder)
                    jsonResp(json.encodeToString(saved))
                }
                uri.startsWith("/api/folders/") && method == Method.PUT -> {
                    val folder = json.decodeFromString<PhotoFolder>(readBody(session))
                    val saved = repo.saveFolder(folder)
                    jsonResp(json.encodeToString(saved))
                }
                uri.startsWith("/api/folders/") && method == Method.DELETE -> {
                    val id = java.net.URLDecoder.decode(uri.removePrefix("/api/folders/"), "UTF-8")
                    val requester = session.parameters["profileId"]?.firstOrNull()
                    repo.deleteFolder(id, requester)
                    jsonResp("""{"ok":true}""")
                }

                // Batch organize photos into multiple folders (with deduplication)
                uri == "/api/photos/batch-folders" && method == Method.POST -> {
                    val req = json.decodeFromString<BatchPhotoFolderRequest>(readBody(session))
                    repo.batchUpdatePhotoFolders(req)
                    jsonResp("""{"ok":true}""")
                }

                // Upload Photo
                uri == "/api/photos/upload" && method == Method.POST -> {
                    val req = json.decodeFromString<PhotoUploadRequest>(readBody(session))
                    val saved = repo.saveUploadedPhoto(req)
                    jsonResp(json.encodeToString(saved))
                }

                // Update / Delete Photo
                uri.startsWith("/api/photos/") && method == Method.PUT -> {
                    val photo = json.decodeFromString<PhotoItem>(readBody(session))
                    repo.updatePhoto(photo)
                    jsonResp("""{"ok":true}""")
                }
                uri.startsWith("/api/photos/") && method == Method.DELETE -> {
                    val id = uri.removePrefix("/api/photos/")
                    repo.deletePhoto(id)
                    jsonResp("""{"ok":true}""")
                }

                // Calendar & Cloud Sync (Apple iCloud + Google/Outlook/ICS Feeds strictly per profile)
                uri == "/api/apple/sync" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val profileId = obj["profileId"]?.jsonPrimitive?.content ?: repo.activeProfile().id
                    val profile = repo.store.value.profiles.find { it.id == profileId } ?: repo.activeProfile()
                    val bundle = runBlocking {
                        appleCloudService.sync(profile.appleCloud, profile.integrations.calendarFeeds)
                    }
                    repo.updateAppleSyncResults(
                        profileId = profile.id,
                        events = bundle.events,
                        reminders = bundle.reminders,
                        contacts = bundle.contacts,
                        status = bundle.statusMessage
                    )
                    val safeMsg = bundle.statusMessage.replace("\"", "'")
                    jsonResp("""{"ok":true,"message":"$safeMsg"}""")
                }

                // Reminders (strictly scoped to profileId)
                uri == "/api/reminders" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val title = obj["title"]?.jsonPrimitive?.content.orEmpty()
                    val due = obj["dueDate"]?.jsonPrimitive?.content.orEmpty()
                    val profileId = obj["profileId"]?.jsonPrimitive?.content
                        ?.takeIf { it.isNotBlank() }
                        ?: repo.activeProfile().id
                    if (title.isNotBlank()) repo.addLocalReminder(title, due, profileId)
                    jsonResp("""{"ok":true}""")
                }
                uri.startsWith("/api/reminders/") && uri.endsWith("/toggle") && method == Method.POST -> {
                    val id = uri.removePrefix("/api/reminders/").removeSuffix("/toggle")
                    val bodyStr = runCatching { readBody(session) }.getOrDefault("")
                    val profileId = runCatching {
                        json.parseToJsonElement(bodyStr).jsonObject["profileId"]?.jsonPrimitive?.content
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                    repo.toggleReminder(id, profileId)
                    jsonResp("""{"ok":true}""")
                }
                uri.startsWith("/api/reminders/") && method == Method.DELETE -> {
                    val id = uri.removePrefix("/api/reminders/")
                    repo.deleteReminder(id)
                    jsonResp("""{"ok":true}""")
                }

                // Launch App
                uri == "/api/apps/launch" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val pkg = obj["packageName"]?.jsonPrimitive?.content.orEmpty()
                    val ok = systemService.launchApp(pkg)
                    jsonResp("""{"ok":$ok}""")
                }

                // Inputs
                uri == "/api/inputs/switch" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val id = obj["inputId"]?.jsonPrimitive?.content.orEmpty()
                    val ok = systemService.switchToInput(id)
                    jsonResp("""{"ok":$ok}""")
                }
                uri == "/api/inputs/rename" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val id = obj["inputId"]?.jsonPrimitive?.content.orEmpty()
                    val label = obj["customLabel"]?.jsonPrimitive?.content.orEmpty()
                    repo.renameInput(id, label)
                    jsonResp("""{"ok":true}""")
                }

                // Onboarding step / completion sync from phone
                uri == "/api/onboarding" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val step = obj["step"]?.jsonPrimitive?.content?.toIntOrNull()
                    val completed = obj["completed"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                    repo.updateOnboarding(step = step, completed = completed)
                    jsonResp("""{"ok":true}""")
                }

                // Factory reset everything back to fresh onboarding
                uri == "/api/reset" && method == Method.POST -> {
                    repo.resetAll()
                    jsonResp("""{"ok":true}""")
                }

                // Sony HT-A9 Home Speaker Controls — immediately refreshes track state so Web & TV stay in sync!
                uri == "/api/speaker/control" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val action = obj["action"]?.jsonPrimitive?.content.orEmpty().uppercase()
                    val cur = getNowPlaying()
                    val ok = runBlocking {
                        when (action) {
                            "PAUSE" -> sonyAudioService.togglePause(cur.isPaused)
                            "NEXT" -> sonyAudioService.nextTrack()
                            "PREV" -> sonyAudioService.previousTrack()
                            "VOL_UP" -> sonyAudioService.adjustVolume(2)
                            "VOL_DOWN" -> sonyAudioService.adjustVolume(-2)
                            "MUTE" -> sonyAudioService.toggleMute(cur.muted)
                            else -> false
                        }
                    }
                    // Immediately re-poll speaker so both TV and Web UI reflect the new track/state with zero lag
                    val fresh = runBlocking {
                        kotlinx.coroutines.delay(260L)
                        var updated = sonyAudioService.pollNowPlaying()
                        if ((action == "NEXT" || action == "PREV") &&
                            updated.title == cur.title &&
                            cur.title.isNotBlank()
                        ) {
                            kotlinx.coroutines.delay(500L)
                            updated = sonyAudioService.pollNowPlaying()
                        }
                        updated
                    }
                    onNowPlayingRefreshed(fresh)
                    val npJson = json.encodeToString(fresh)
                    jsonResp("""{"ok":$ok,"nowPlaying":$npJson}""")
                }

                // Remote Commands
                uri == "/api/remote" && method == Method.POST -> {
                    val obj = json.parseToJsonElement(readBody(session)).jsonObject
                    val cmd = obj["command"]?.jsonPrimitive?.content.orEmpty()
                    val value = obj["value"]?.jsonPrimitive?.content
                    onRemoteCommand(cmd, value)
                    jsonResp("""{"ok":true}""")
                }

                // Serve profile avatars
                uri.startsWith("/media/avatars/") -> {
                    val id = java.net.URLDecoder.decode(
                        uri.removePrefix("/media/avatars/").substringBefore("?"),
                        "UTF-8"
                    )
                    val file = repo.avatarFile(id)
                    if (file != null) {
                        cors(newFixedLengthResponse(Response.Status.OK, "image/jpeg", FileInputStream(file), file.length())).apply {
                            addHeader("Cache-Control", "no-store")
                        }
                    } else {
                        cors(newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found"))
                    }
                }

                // Serve uploaded photos
                uri.startsWith("/media/photos/") -> {
                    val id = uri.removePrefix("/media/photos/")
                    val file = repo.photoFile(id)
                    if (file != null) {
                        val mime = if (file.extension == "png") "image/png" else "image/jpeg"
                        cors(newFixedLengthResponse(Response.Status.OK, mime, FileInputStream(file), file.length()))
                    } else {
                        cors(newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found"))
                    }
                }

                // Serve app icons
                uri.startsWith("/media/icons/") -> {
                    val pkg = uri.removePrefix("/media/icons/").removeSuffix(".png")
                    val bytes = systemService.getAppIconPng(pkg)
                    if (bytes != null) {
                        cors(
                            newFixedLengthResponse(
                                Response.Status.OK,
                                "image/png",
                                ByteArrayInputStream(bytes),
                                bytes.size.toLong()
                            )
                        )
                    } else {
                        cors(newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "No icon"))
                    }
                }

                // Static Companion Web App from assets/web/
                else -> serveWebAsset(uri)
            }
        } catch (e: Exception) {
            cors(
                newFixedLengthResponse(
                    Response.Status.INTERNAL_ERROR,
                    "application/json",
                    """{"error":"${e.message?.replace("\"", "'") ?: "Unknown error"}"}"""
                )
            )
        }
    }

    private fun serveWebAsset(rawUri: String): Response {
        val cleanPath = rawUri.removePrefix("/").ifEmpty { "index.html" }
        val assetPath = "web/$cleanPath"
        val resolved = runCatching { context.assets.open(assetPath) }.getOrNull()
            ?: runCatching { context.assets.open("web/index.html") }.getOrNull()
            ?: return cors(
                newFixedLengthResponse(
                    Response.Status.NOT_FOUND,
                    MIME_PLAINTEXT,
                    "Companion web bundle not found in assets/web/."
                )
            )
        val mime = when {
            cleanPath.endsWith(".html") || !cleanPath.contains(".") -> "text/html"
            cleanPath.endsWith(".webmanifest") -> "application/manifest+json"
            cleanPath.endsWith(".js") -> "application/javascript"
            cleanPath.endsWith(".css") -> "text/css"
            cleanPath.endsWith(".svg") -> "image/svg+xml"
            cleanPath.endsWith(".png") -> "image/png"
            cleanPath.endsWith(".json") -> "application/json"
            else -> "application/octet-stream"
        }
        return cors(newChunkedResponse(Response.Status.OK, mime, resolved))
    }

    private fun readBody(session: IHTTPSession): String {
        val files = HashMap<String, String>()
        session.parseBody(files)
        val raw = files["postData"].orEmpty()
        if (raw.isNotEmpty() && !raw.trimStart().startsWith("{") && !raw.trimStart().startsWith("[")) {
            val maybeFile = java.io.File(raw)
            if (maybeFile.exists()) return maybeFile.readText()
        }
        return raw
    }

    private fun extractClientIp(session: IHTTPSession): String {
        val fwd = session.headers["x-forwarded-for"]?.split(",")?.firstOrNull()?.trim().orEmpty()
        val raw = fwd.ifBlank { session.remoteIpAddress.orEmpty().trim() }
        return raw.removePrefix("::ffff:")
    }

    private fun jsonResp(body: String): Response =
        cors(newFixedLengthResponse(Response.Status.OK, "application/json", body)).apply {
            addHeader("Cache-Control", "no-store, no-cache, must-revalidate")
            addHeader("Pragma", "no-cache")
        }

    private fun cors(resp: Response): Response = resp.apply {
        addHeader("Access-Control-Allow-Origin", "*")
        addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
        addHeader("Access-Control-Allow-Headers", "Content-Type, Authorization")
    }
}
