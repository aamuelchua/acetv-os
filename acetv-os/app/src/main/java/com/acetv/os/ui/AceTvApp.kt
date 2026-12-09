package com.acetv.os.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.acetv.os.airplay.AirPlaySpeakerReceiver
import com.acetv.os.data.*
import com.acetv.os.model.*
import com.acetv.os.ui.components.*
import com.acetv.os.ui.theme.paletteFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetAddress

enum class ActiveOverlay {
    NONE,
    INPUTS,
    CONTROL_CENTER,
    SETTINGS,
    ALL_APPS,
    NOW_PLAYING
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun AceTvApp(
    repo: ProfileRepository,
    weatherService: WeatherService,
    appleCloudService: AppleCloudService,
    systemService: TvSystemService,
    sonyAudioService: SonyAudioService,
    airPlaySpeakerReceiver: AirPlaySpeakerReceiver,
    companionUrl: String,
    screensaverActive: Boolean,
    sleepTimerMinutes: Int,
    activeOverlay: ActiveOverlay,
    externalNowPlaying: NowPlayingInfo = NowPlayingInfo(),
    onSetScreensaver: (Boolean) -> Unit,
    onSetOverlay: (ActiveOverlay) -> Unit,
    onCycleSleepTimer: () -> Unit,
    onWeatherUpdated: (WeatherData) -> Unit,
    onNowPlayingUpdated: (NowPlayingInfo) -> Unit
) {
    val store by repo.store.collectAsState()
    val airPlaySpeakerStatus by airPlaySpeakerReceiver.statusText.collectAsState()
    val localAirPlayNowPlaying by airPlaySpeakerReceiver.nowPlaying.collectAsState()
    val activeProfile = remember(store) { repo.activeProfile() }

    LaunchedEffect(store.airPlaySpeakerEnabled, store.airPlaySpeakerName) {
        airPlaySpeakerReceiver.reconfigure(
            enabled = store.airPlaySpeakerEnabled,
            speakerName = store.airPlaySpeakerName
        )
    }
    val profilePhotos = remember(store, activeProfile.id) { repo.photosForProfile(activeProfile.id) }
    val profileFolders = remember(store, activeProfile.id) { repo.foldersForProfile(activeProfile.id) }
    val profileEvents = remember(store, activeProfile.id) { repo.eventsForProfile(activeProfile.id) }
    val profileReminders = remember(store, activeProfile.id) { repo.remindersForProfile(activeProfile.id) }
    val profileContacts = remember(store, activeProfile.id) { repo.contactsForProfile(activeProfile.id) }
    val profileLaunchCounts = remember(store, activeProfile.id) { repo.appLaunchCountsForProfile(activeProfile.id) }
    val palette = remember(activeProfile.themePreset, activeProfile.accentColor) {
        paletteFor(activeProfile.themePreset, activeProfile.accentColor)
    }

    val scope = rememberCoroutineScope()
    val drawerListState = rememberLazyListState()
    var allAppsOpen by remember { mutableStateOf(false) }

    val firstFavFocus = remember { FocusRequester() }
    val firstDrawerAppFocus = remember { FocusRequester() }

    var weather by remember {
        mutableStateOf(WeatherData(city = activeProfile.weatherCity, unit = activeProfile.temperatureUnit))
    }
    var nowPlaying by remember { mutableStateOf(externalNowPlaying) }
    LaunchedEffect(externalNowPlaying) {
        if (externalNowPlaying.updatedAtMs > nowPlaying.updatedAtMs) {
            nowPlaying = externalNowPlaying
        }
    }
    LaunchedEffect(localAirPlayNowPlaying) {
        if (localAirPlayNowPlaying.isPlaying || localAirPlayNowPlaying.isPaused) {
            val wasPlaying = nowPlaying.isPlaying
            val enriched = if (localAirPlayNowPlaying.artworkUrl.isBlank() && localAirPlayNowPlaying.title.isNotBlank()) {
                sonyAudioService.pollNowPlaying()
            } else {
                localAirPlayNowPlaying
            }
            nowPlaying = enriched
            onNowPlayingUpdated(enriched)
            if (enriched.isPlaying && !wasPlaying &&
                activeProfile.autoSlideshowOnMusic &&
                store.onboardingCompleted &&
                activeOverlay == ActiveOverlay.NONE &&
                !screensaverActive
            ) {
                onSetScreensaver(true)
            }
        }
    }
    val installedApps = remember { systemService.getInstalledApps() }
    val tvInputs = remember(store.customInputLabels) { systemService.getTvInputs(store.customInputLabels) }

    // Top-left Profile Switch Toast Chip state
    var profileToastVisible by remember { mutableStateOf(false) }
    var profileToastSubtitle by remember { mutableStateOf("Welcome Home") }
    var lastObservedProfileId by remember { mutableStateOf(activeProfile.id) }
    var profileSwitchNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeProfile.id) {
        if (activeProfile.id != lastObservedProfileId) {
            lastObservedProfileId = activeProfile.id
            profileSwitchNonce += 1
        }
    }
    LaunchedEffect(profileSwitchNonce) {
        if (profileSwitchNonce > 0) {
            profileToastVisible = true
            delay(4200L)
            profileToastVisible = false
        }
    }

    // Background LAN IP Presence Monitor: checks known phone IPs on the network;
    // when a known phone newly connects to the home Wi-Fi, automatically switches TV profile!
    LaunchedEffect(Unit) {
        val onlineIps = mutableSetOf<String>()
        var firstScan = true
        while (true) {
            val profilesWithIps = repo.store.value.profiles.filter { it.knownDeviceIps.isNotEmpty() }
            if (profilesWithIps.isNotEmpty()) {
                val reachableNow = withContext(Dispatchers.IO) {
                    val arpActive = runCatching {
                        File("/proc/net/arp").readLines().drop(1).mapNotNull { line ->
                            val cols = line.trim().split(Regex("\\s+"))
                            if (cols.size >= 4 && cols[2] != "0x0" && cols[3] != "00:00:00:00:00:00") cols[0] else null
                        }.toSet()
                    }.getOrDefault(emptySet())

                    val found = mutableSetOf<String>()
                    profilesWithIps.forEach { prof ->
                        prof.knownDeviceIps.forEach { ip ->
                            val isUp = arpActive.contains(ip) || runCatching {
                                InetAddress.getByName(ip).isReachable(700)
                            }.getOrDefault(false)
                            if (isUp) found.add(ip)
                        }
                    }
                    found
                }

                if (!firstScan) {
                    val newlyArrived = reachableNow - onlineIps
                    if (newlyArrived.isNotEmpty()) {
                        val arrivedProfile = profilesWithIps.firstOrNull { prof ->
                            prof.knownDeviceIps.any { newlyArrived.contains(it) }
                        }
                        if (arrivedProfile != null && arrivedProfile.id != repo.activeProfile().id) {
                            profileToastSubtitle = "Welcome Home"
                            repo.setActiveProfile(arrivedProfile.id)
                        }
                    }
                }
                onlineIps.clear()
                onlineIps.addAll(reachableNow)
                firstScan = false
            }
            delay(18_000L)
        }
    }

    // Poll Sony HT-A9 Home Speaker over LAN for live AirPlay / Cast / Spotify playback
    // and automatically launch the 4K Photo Slideshow when music starts playing!
    LaunchedEffect(Unit) {
        sonyAudioService.resolveSpeakerHost()
        var wasPlaying = false
        while (true) {
            val info = sonyAudioService.pollNowPlaying()
            nowPlaying = info
            onNowPlayingUpdated(info)
            if (info.isPlaying && !wasPlaying) {
                if (activeProfile.autoSlideshowOnMusic &&
                    store.onboardingCompleted &&
                    activeOverlay == ActiveOverlay.NONE &&
                    !screensaverActive
                ) {
                    onSetScreensaver(true)
                }
            }
            wasPlaying = info.isPlaying
            delay(2_000L)
        }
    }

    // Guarantee crisp focus when switching between Home Favourites and All Apps Drawer or closing overlays
    LaunchedEffect(activeOverlay, screensaverActive, allAppsOpen, store.onboardingCompleted) {
        if (store.onboardingCompleted && activeOverlay == ActiveOverlay.NONE && !screensaverActive) {
            delay(110)
            if (allAppsOpen) {
                drawerListState.scrollToItem(0)
                runCatching { firstDrawerAppFocus.requestFocus() }
            } else {
                runCatching { firstFavFocus.requestFocus() }
            }
        }
    }

    // Fetch live Open-Meteo weather whenever profile location/unit changes + every 20 min
    LaunchedEffect(activeProfile.weatherLat, activeProfile.weatherLon, activeProfile.temperatureUnit, activeProfile.weatherCity) {
        while (true) {
            val fetched = weatherService.fetchWeather(
                lat = activeProfile.weatherLat,
                lon = activeProfile.weatherLon,
                city = activeProfile.weatherCity,
                unit = activeProfile.temperatureUnit
            )
            weather = fetched
            onWeatherUpdated(fetched)
            delay(20 * 60 * 1000L)
        }
    }

    // Auto-refresh upcoming Calendar events (Apple iCloud + extra ICS feeds) every 30 min strictly for activeProfile
    LaunchedEffect(
        activeProfile.id,
        activeProfile.appleCloud.webcalUrl,
        activeProfile.appleCloud.appleId,
        activeProfile.integrations.calendarFeeds
    ) {
        val cfg = activeProfile.appleCloud
        val feeds = activeProfile.integrations.calendarFeeds
        val hasAnyCalendar = cfg.webcalUrl.isNotBlank() ||
            (cfg.appleId.isNotBlank() && cfg.appSpecificPassword.isNotBlank()) ||
            feeds.any { it.enabled && it.url.isNotBlank() }
        if (hasAnyCalendar) {
            while (true) {
                runCatching {
                    val bundle = appleCloudService.sync(cfg, feeds)
                    repo.updateAppleSyncResults(
                        profileId = activeProfile.id,
                        events = bundle.events,
                        reminders = bundle.reminders,
                        contacts = bundle.contacts,
                        status = bundle.statusMessage
                    )
                }
                delay(30 * 60 * 1000L)
            }
        }
    }

    val favouriteSet = remember(activeProfile.pinnedAppPackages) {
        activeProfile.pinnedAppPackages.toSet()
    }
    val watchNextItems = remember(activeProfile.id, activeProfile.pinnedAppPackages) {
        systemService.getWatchNextPrograms(favouriteSet)
    }
    val favLimit = activeProfile.favouritesColumns.coerceIn(4, 6)
    val favouriteApps = remember(activeProfile.pinnedAppPackages, profileLaunchCounts, installedApps, favLimit) {
        val byPkg = installedApps.associateBy { it.packageName }
        val pinned = activeProfile.pinnedAppPackages.mapNotNull { byPkg[it] }
        val frequent = installedApps
            .filterNot { favouriteSet.contains(it.packageName) }
            .sortedByDescending { profileLaunchCounts[it.packageName] ?: 0 }
        (pinned + frequent).take(favLimit)
    }

    val allAppsRows = remember(installedApps, profileLaunchCounts, favouriteSet) {
        installedApps
            .sortedWith(
                compareByDescending<InstalledApp> { favouriteSet.contains(it.packageName) }
                    .thenByDescending { profileLaunchCounts[it.packageName] ?: 0 }
                    .thenBy { it.label.lowercase() }
            )
            .chunked(5)
    }

    val launchAndTrack: (String) -> Unit = { pkg ->
        repo.recordAppLaunch(pkg, activeProfile.id)
        systemService.launchApp(pkg)
    }

    val wallpaperPhoto = remember(activeProfile.wallpaperPhotoId, profilePhotos) {
        profilePhotos.find { it.id == activeProfile.wallpaperPhotoId } ?: profilePhotos.firstOrNull()
    }
    val wallpaperModel: Any? = wallpaperPhoto?.let { repo.photoFile(it.id) ?: it.url }
    val context = LocalContext.current
    var depthForeground by remember(wallpaperPhoto?.id, activeProfile.layoutStyle) {
        mutableStateOf<android.graphics.Bitmap?>(null)
    }
    LaunchedEffect(wallpaperPhoto?.id, wallpaperModel, activeProfile.layoutStyle) {
        depthForeground = if (
            activeProfile.layoutStyle == LayoutStyle.DEPTH_CENTER &&
            wallpaperPhoto != null &&
            wallpaperModel != null
        ) {
            DepthForegroundExtractor.extractForeground(context, wallpaperPhoto.id, wallpaperModel)
        } else {
            null
        }
    }
    val isOverlayOpen = activeOverlay != ActiveOverlay.NONE || !store.onboardingCompleted

    Box(modifier = Modifier.fillMaxSize().background(palette.solidBackdrop)) {
        // Wallpaper + Home Hero layer (disabled for focus when All Apps drawer or Side Panel opens)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !allAppsOpen && !isOverlayOpen }
                .then(if (isOverlayOpen || allAppsOpen) Modifier.blur(28.dp) else Modifier)
        ) {
            if (wallpaperPhoto != null && wallpaperModel != null) {
                AsyncImage(
                    model = wallpaperModel,
                    contentDescription = wallpaperPhoto.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                val dim = activeProfile.wallpaperDimming.coerceIn(0f, 0.8f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.scrimTop.copy(alpha = (dim * 0.9f).coerceIn(0.05f, 0.78f)),
                                    Color(0xFF060913).copy(alpha = (dim * 0.35f).coerceIn(0f, 0.45f)),
                                    palette.scrimBottom.copy(alpha = (dim + 0.25f).coerceIn(0.2f, 0.88f))
                                )
                            )
                        )
                )
            } else {
                // Contrasting solid backdrop when no images are present
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.solidBackdrop)
                )
            }

            // When DEPTH_CENTER is active, place the giant clock BEHIND the extracted wallpaper foreground!
            if (activeProfile.layoutStyle == LayoutStyle.DEPTH_CENTER) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 48.dp, vertical = 34.dp)
                ) {
                    WeatherClockHeader(
                        profile = activeProfile,
                        repo = repo,
                        weather = weather,
                        events = profileEvents,
                        reminders = profileReminders,
                        contacts = profileContacts,
                        palette = palette,
                        onOpenInputs = { onSetOverlay(ActiveOverlay.INPUTS) },
                        onOpenControlCenter = { onSetOverlay(ActiveOverlay.CONTROL_CENTER) }
                    )
                }

                // Real extracted wallpaper foreground layer overlapping the lower portion of the clock!
                depthForeground?.let { fgBmp ->
                    Image(
                        bitmap = fgBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Home Hero Viewport
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 48.dp, vertical = 34.dp),
                verticalArrangement = if (activeProfile.layoutStyle == LayoutStyle.DEPTH_CENTER) {
                    Arrangement.Bottom
                } else {
                    Arrangement.SpaceBetween
                }
            ) {
                if (activeProfile.layoutStyle != LayoutStyle.DEPTH_CENTER) {
                    WeatherClockHeader(
                        profile = activeProfile,
                        repo = repo,
                        weather = weather,
                        events = profileEvents,
                        reminders = profileReminders,
                        contacts = profileContacts,
                        palette = palette,
                        onOpenInputs = { onSetOverlay(ActiveOverlay.INPUTS) },
                        onOpenControlCenter = { onSetOverlay(ActiveOverlay.CONTROL_CENTER) }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (activeProfile.nowPlayingStyle != NowPlayingStyle.HIDDEN &&
                        nowPlaying.title.isNotBlank() &&
                        (nowPlaying.isPlaying || nowPlaying.isPaused)
                    ) {
                        NowPlayingGlassCard(
                            nowPlaying = nowPlaying,
                            style = activeProfile.nowPlayingStyle,
                            palette = palette,
                            onClick = { onSetOverlay(ActiveOverlay.NOW_PLAYING) }
                        )
                    }

                    if (activeProfile.showContinueWatching) {
                        ContinueWatchingRow(
                            items = watchNextItems,
                            onLaunchItem = { item ->
                                repo.recordAppLaunch(item.packageName, activeProfile.id)
                                systemService.launchWatchNext(item)
                            }
                        )
                    }

                    FeaturedAppsRow(
                        title = "Favourites",
                        apps = favouriteApps,
                        favouritePackages = favouriteSet,
                        systemService = systemService,
                        columns = favLimit,
                        firstItemFocusRequester = firstFavFocus,
                        onMoveDown = { allAppsOpen = true },
                        onLaunchApp = launchAndTrack,
                        onToggleFavourite = { repo.toggleFavoriteApp(it) }
                    )

                    if (activeProfile.showPhotoCaption) {
                        val captionText = wallpaperPhoto?.let { wp ->
                            listOfNotNull(
                                wp.location.takeIf { it.isNotBlank() },
                                wp.caption.takeIf { it.isNotBlank() && it != wp.location },
                                wp.uploadedBy.takeIf { it.isNotBlank() && it != "ACE TV" }?.let { "Uploaded by $it" }
                            ).joinToString(" · ")
                        }.orEmpty()
                        if (captionText.isNotBlank()) {
                            Text(
                                text = captionText,
                                color = Color(0x99FFFFFF),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Bottom Drawer: Snaps cleanly to the top when pressing DOWN from Favourites;
        // pressing UP from row 0 snaps cleanly back to Home Favourites!
        AnimatedVisibility(
            visible = allAppsOpen,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(200)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 230, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8060913))
                    .focusProperties { canFocus = !isOverlayOpen }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown &&
                            (ev.key == Key.Back || ev.key == Key.Escape)
                        ) {
                            allAppsOpen = false
                            true
                        } else false
                    }
                    .then(if (isOverlayOpen) Modifier.blur(28.dp) else Modifier)
            ) {
                LazyColumn(
                    state = drawerListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 36.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    item(key = "drawer-header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "All Apps",
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Press Up to return to Home",
                                color = Color(0x88FFFFFF),
                                fontSize = 16.sp
                            )
                        }
                    }

                    itemsIndexed(allAppsRows) { rowIndex, rowApps ->
                        val isLastRow = rowIndex == allAppsRows.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isLastRow) 40.dp else 0.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            rowApps.forEachIndexed { colIndex, app ->
                                AppPosterCard(
                                    app = app,
                                    isFavourite = favouriteSet.contains(app.packageName),
                                    systemService = systemService,
                                    compact = true,
                                    focusRequester = if (rowIndex == 0 && colIndex == 0) firstDrawerAppFocus else null,
                                    onFocused = {
                                        if (isLastRow) {
                                            scope.launch {
                                                delay(80)
                                                drawerListState.animateScrollToItem(allAppsRows.size + 1)
                                            }
                                        }
                                    },
                                    onDpadUp = if (rowIndex == 0) {
                                        { allAppsOpen = false }
                                    } else null,
                                    onClick = { launchAndTrack(app.packageName) },
                                    onLongClick = { repo.toggleFavoriteApp(app.packageName) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat((5 - rowApps.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    item(key = "drawer-bottom-spacer") {
                        Spacer(modifier = Modifier.height(64.dp))
                    }
                }
            }
        }

        // 3) Side Panels & Overlays
        when (activeOverlay) {
            ActiveOverlay.INPUTS -> InputsOverlay(
                inputs = tvInputs,
                palette = palette,
                onSwitchInput = {
                    systemService.switchToInput(it)
                    onSetOverlay(ActiveOverlay.NONE)
                },
                onClose = { onSetOverlay(ActiveOverlay.NONE) }
            )

            ActiveOverlay.CONTROL_CENTER -> ControlCenterSheet(
                profiles = store.profiles,
                activeProfile = activeProfile,
                repo = repo,
                events = profileEvents,
                reminders = profileReminders,
                companionUrl = companionUrl,
                companionPaired = store.companionPaired,
                sleepTimerMinutes = sleepTimerMinutes,
                palette = palette,
                onSelectProfile = { repo.setActiveProfile(it) },
                onOpenInputs = { onSetOverlay(ActiveOverlay.INPUTS) },
                onStartScreensaver = {
                    onSetOverlay(ActiveOverlay.NONE)
                    onSetScreensaver(true)
                },
                onCycleSleepTimer = onCycleSleepTimer,
                onSyncApple = {
                    scope.launch {
                        val bundle = appleCloudService.sync(
                            activeProfile.appleCloud,
                            activeProfile.integrations.calendarFeeds
                        )
                        repo.updateAppleSyncResults(
                            profileId = activeProfile.id,
                            events = bundle.events,
                            reminders = bundle.reminders,
                            contacts = bundle.contacts,
                            status = bundle.statusMessage
                        )
                    }
                },
                onOpenSystemSettings = { onSetOverlay(ActiveOverlay.SETTINGS) },
                onSleepTv = {
                    if (!systemService.sleepTv()) {
                        onSetOverlay(ActiveOverlay.NONE)
                        onSetScreensaver(true)
                    }
                },
                onRestartTv = {
                    onSetOverlay(ActiveOverlay.NONE)
                    systemService.restartTv()
                },
                onClose = { onSetOverlay(ActiveOverlay.NONE) }
            )

            ActiveOverlay.SETTINGS -> SettingsOverlay(
                profile = activeProfile,
                companionUrl = companionUrl,
                companionPaired = store.companionPaired,
                deviceModel = systemService.getDeviceModel(),
                eventsCount = profileEvents.size,
                remindersCount = profileReminders.size,
                contactsCount = profileContacts.size,
                airPlaySpeakerEnabled = store.airPlaySpeakerEnabled,
                airPlaySpeakerName = store.airPlaySpeakerName,
                airPlaySpeakerStatus = airPlaySpeakerStatus,
                onToggleAirPlaySpeaker = {
                    repo.setAirPlaySpeakerConfig(enabled = !store.airPlaySpeakerEnabled)
                },
                onCycleAirPlaySpeakerName = {
                    val presets = AirPlaySpeakerReceiver.SPEAKER_NAME_PRESETS
                    val idx = presets.indexOfFirst { it.equals(store.airPlaySpeakerName, ignoreCase = true) }
                    val next = presets[(idx + 1) % presets.size]
                    repo.setAirPlaySpeakerConfig(name = next)
                },
                onUpdateProfile = { repo.saveProfile(it) },
                onStartScreensaver = {
                    onSetOverlay(ActiveOverlay.NONE)
                    onSetScreensaver(true)
                },
                onSyncApple = {
                    scope.launch {
                        val bundle = appleCloudService.sync(
                            activeProfile.appleCloud,
                            activeProfile.integrations.calendarFeeds
                        )
                        repo.updateAppleSyncResults(
                            profileId = activeProfile.id,
                            events = bundle.events,
                            reminders = bundle.reminders,
                            contacts = bundle.contacts,
                            status = bundle.statusMessage
                        )
                    }
                },
                onResetPairing = { repo.resetCompanionPaired() },
                onReplayOnboarding = {
                    onSetOverlay(ActiveOverlay.NONE)
                    repo.updateOnboarding(step = 0, completed = false)
                },
                onFactoryReset = {
                    onSetOverlay(ActiveOverlay.NONE)
                    repo.resetAll()
                },
                onOpenAndroidSettings = { systemService.openSystemSettings() },
                onClose = { onSetOverlay(ActiveOverlay.NONE) }
            )

            ActiveOverlay.ALL_APPS -> AllAppsOverlay(
                apps = installedApps,
                pinnedPackages = activeProfile.pinnedAppPackages,
                palette = palette,
                onLaunchApp = {
                    launchAndTrack(it)
                    onSetOverlay(ActiveOverlay.NONE)
                },
                onTogglePin = { repo.toggleFavoriteApp(it) },
                onClose = { onSetOverlay(ActiveOverlay.NONE) }
            )

            ActiveOverlay.NOW_PLAYING -> NowPlayingFullScreenOverlay(
                nowPlaying = nowPlaying,
                palette = palette,
                onAction = { action ->
                    scope.launch {
                        val cur = nowPlaying
                        when (action) {
                            "PAUSE" -> sonyAudioService.togglePause(cur.isPaused)
                            "NEXT" -> sonyAudioService.nextTrack()
                            "PREV" -> sonyAudioService.previousTrack()
                            "VOL_UP" -> sonyAudioService.adjustVolume(2)
                            "VOL_DOWN" -> sonyAudioService.adjustVolume(-2)
                            "MUTE" -> sonyAudioService.toggleMute(cur.muted)
                        }
                        delay(260L)
                        var updated = sonyAudioService.pollNowPlaying()
                        if ((action == "NEXT" || action == "PREV") &&
                            updated.title == cur.title &&
                            cur.title.isNotBlank()
                        ) {
                            delay(500L)
                            updated = sonyAudioService.pollNowPlaying()
                        }
                        nowPlaying = updated
                        onNowPlayingUpdated(updated)
                    }
                },
                onClose = { onSetOverlay(ActiveOverlay.NONE) }
            )

            ActiveOverlay.NONE -> Unit
        }

        // 4) Fullscreen First-Launch Onboarding Wizard
        if (!store.onboardingCompleted) {
            OnboardingOverlay(
                companionUrl = companionUrl,
                currentStep = store.onboardingStep,
                onSkip = { repo.updateOnboarding(completed = true) }
            )
        }

        // 5) Fullscreen Ambient Screensaver
        if (screensaverActive && store.onboardingCompleted) {
            ScreensaverOverlay(
                profile = activeProfile,
                photos = profilePhotos,
                folders = profileFolders,
                repo = repo,
                weather = weather,
                nowPlaying = nowPlaying,
                palette = palette,
                onWake = { onSetScreensaver(false) }
            )
        }

        // 6) Top-Left Profile Switch Toast Chip (always floats above Home & Screensaver)
        ProfileSwitchToastChip(
            visible = profileToastVisible,
            profile = activeProfile,
            subtitle = profileToastSubtitle,
            repo = repo,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 36.dp, top = 28.dp)
        )
    }
}
