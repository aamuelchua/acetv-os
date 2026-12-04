package com.acetv.os.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.acetv.os.data.ProfileRepository
import com.acetv.os.model.*
import com.acetv.os.ui.theme.AceGlassPalette
import kotlinx.coroutines.delay

private val PanelIconTint = Color(0xE6FFFFFF)
private val PanelSurfaceBg = Color(0xD90A0E19) // Frosted dark tint (~85%) over blurred backdrop
private val PanelBorder = Color(0x28FFFFFF)

@Composable
fun ScreensaverOverlay(
    profile: UserProfile,
    photos: List<PhotoItem>,
    folders: List<PhotoFolder> = emptyList(),
    repo: ProfileRepository,
    weather: WeatherData,
    nowPlaying: NowPlayingInfo = NowPlayingInfo(),
    palette: AceGlassPalette,
    onWake: () -> Unit
) {
    val activeFolderObj = remember(folders, profile.screensaverFolder) {
        val target = profile.screensaverFolder.trim()
        if (target.isBlank()) null
        else folders.find { it.id == target || it.name.equals(target, ignoreCase = true) }
    }

    val isCollageMode = remember(activeFolderObj, profile.screensaverFolder, profile.screensaverCollage) {
        when {
            activeFolderObj != null -> activeFolderObj.collageEnabled
            profile.screensaverFolder.isBlank() -> profile.screensaverCollage
            else -> false
        }
    }

    val basePhotos = remember(photos, profile.id, profile.screensaverFolder, activeFolderObj) {
        val eligible = photos.filter { it.includeInScreensaver }
        val target = profile.screensaverFolder.trim()
        val folderFiltered = when {
            target.isBlank() -> eligible
            activeFolderObj != null -> eligible.filter { p ->
                p.folderIds.contains(activeFolderObj.id) ||
                    p.folder.equals(activeFolderObj.name, ignoreCase = true)
            }
            else -> eligible.filter { p ->
                p.folderIds.contains(target) || p.folder.equals(target, ignoreCase = true)
            }
        }
        folderFiltered.ifEmpty { eligible }.ifEmpty { photos }
    }

    // Randomise photo order on screensaver start and reshuffle cleanly at the end of each pass
    var shuffledPhotos by remember(basePhotos) { mutableStateOf(basePhotos.shuffled()) }
    var index by remember(basePhotos) { mutableIntStateOf(0) }
    val slideStep = if (isCollageMode && shuffledPhotos.size >= 4) 4 else if (isCollageMode && shuffledPhotos.size >= 3) 3 else 1

    LaunchedEffect(basePhotos, profile.screensaverIntervalSeconds, slideStep) {
        if (basePhotos.size > slideStep) {
            while (true) {
                delay(profile.screensaverIntervalSeconds.coerceAtLeast(5) * 1000L)
                val nextIndex = index + slideStep
                if (nextIndex >= shuffledPhotos.size) {
                    val lastId = shuffledPhotos.lastOrNull()?.id
                    var nextDeck = basePhotos.shuffled()
                    if (nextDeck.size > 1 && nextDeck.first().id == lastId) {
                        nextDeck = nextDeck.drop(1) + nextDeck.first()
                    }
                    shuffledPhotos = nextDeck
                    index = 0
                } else {
                    index = nextIndex
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "kenBurns")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (profile.screensaverKenBurns) (if (isCollageMode) 1.06f else 1.12f) else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kbScale"
    )

    val currentPhoto = if (shuffledPhotos.isNotEmpty()) shuffledPhotos[index % shuffledPhotos.size] else null
    val currentCollageBatch = remember(shuffledPhotos, index, isCollageMode) {
        if (!isCollageMode || shuffledPhotos.isEmpty()) emptyList()
        else {
            val count = minOf(4, shuffledPhotos.size)
            List(count) { offset -> shuffledPhotos[(index + offset) % shuffledPhotos.size] }
        }
    }
    val (timeText, dateText) = rememberLiveClock(profile.use24HourClock)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.solidBackdrop)
            .focusable()
            .clickable(onClick = onWake)
    ) {
        if (isCollageMode && currentCollageBatch.size >= 2) {
            Crossfade(
                targetState = currentCollageBatch,
                animationSpec = tween(1400),
                label = "collageCrossfade"
            ) { batch ->
                CollageScreensaverFrame(
                    photos = batch,
                    repo = repo,
                    kenBurnsScale = kenBurnsScale
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Transparent, Color(0x80000000))
                        )
                    )
            )
        } else if (currentPhoto != null) {
            Crossfade(
                targetState = currentPhoto,
                animationSpec = tween(1600),
                label = "photoCrossfade"
            ) { photo ->
                val model: Any = repo.photoFile(photo.id) ?: photo.url
                val isPortrait = photo.height > photo.width && photo.width > 0
                if (isPortrait) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.15f)
                                .blur(44.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x66040710))
                        )
                        AsyncImage(
                            model = model,
                            contentDescription = photo.caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(if (profile.screensaverKenBurns) 1.04f else 1f)
                        )
                    }
                } else {
                    AsyncImage(
                        model = model,
                        contentDescription = photo.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(kenBurnsScale)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x22000000), Color.Transparent, Color(0x99000000))
                        )
                    )
            )
        }

        if (profile.screensaverShowClock) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(48.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontSize = 66.sp,
                    fontWeight = FontWeight.ExtraLight
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(dateText, color = Color(0xDDFFFFFF), fontSize = 18.sp)
                    Text("·", color = Color(0x99FFFFFF), fontSize = 18.sp)
                    Icon(
                        imageVector = weatherLineIcon(weather.weatherCode),
                        contentDescription = null,
                        tint = PanelIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("${weather.currentTemp}° ${weather.conditionText}", color = Color(0xDDFFFFFF), fontSize = 18.sp)
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (profile.nowPlayingStyle != NowPlayingStyle.HIDDEN &&
                nowPlaying.title.isNotBlank() &&
                (nowPlaying.isPlaying || nowPlaying.isPaused)
            ) {
                NowPlayingGlassCard(
                    nowPlaying = nowPlaying,
                    style = profile.nowPlayingStyle,
                    palette = palette
                )
            }

            // Disable photo caption text & location when Collage Mode is active
            if (currentPhoto != null && !isCollageMode) {
                Column {
                    val primaryMeta = currentPhoto.location.ifBlank { currentPhoto.caption }
                    if (primaryMeta.isNotBlank()) {
                        Text(
                            text = primaryMeta,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    val secondaryMeta = listOfNotNull(
                        currentPhoto.caption.takeIf { it.isNotBlank() && it != primaryMeta },
                        currentPhoto.uploadedBy.takeIf { it.isNotBlank() && it != "ACE TV" }?.let { "Uploaded by $it" }
                    ).joinToString(" · ")
                    if (secondaryMeta.isNotBlank()) {
                        Text(
                            text = secondaryMeta,
                            color = Color(0xBBFFFFFF),
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NowPlayingGlassCard(
    nowPlaying: NowPlayingInfo,
    style: NowPlayingStyle = NowPlayingStyle.COMPACT_PILL,
    palette: AceGlassPalette,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (style == NowPlayingStyle.HIDDEN) return

    var isFocused by remember { mutableStateOf(false) }
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused && onClick != null) 1.04f else 1f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "npCardScale"
    )
    val interactiveMod = if (onClick != null) {
        modifier
            .scale(focusScale)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    val eqTransition = rememberInfiniteTransition(label = "eq")
    val bar1 by eqTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by eqTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by eqTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    val subLine = listOf(nowPlaying.artist, nowPlaying.album)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    when (style) {
        // 1) MINIMALIST TEXT — Zero box, whisper-thin single line with live equalizer
        NowPlayingStyle.MINIMAL_TEXT -> {
            Row(
                modifier = interactiveMod
                    .then(
                        if (isFocused && onClick != null) {
                            Modifier
                                .clip(RoundedCornerShape(50.dp))
                                .background(Color(0x2AFFFFFF))
                                .border(1.5.dp, palette.accent, RoundedCornerShape(50.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        } else Modifier
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NowPlayingEqIndicator(nowPlaying.isPlaying, bar1, bar2, bar3, heightDp = 12)
                val line = listOf(nowPlaying.title, nowPlaying.artist)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = line,
                    color = Color(0xF0FFFFFF),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }

        // 2) COMPACT GLASS PILL — Slim pill with tiny circular album art + title
        NowPlayingStyle.COMPACT_PILL -> {
            val shape = RoundedCornerShape(50.dp)
            Row(
                modifier = interactiveMod
                    .widthIn(max = 360.dp)
                    .clip(shape)
                    .background(if (isFocused) Color(0xCC0D1628) else Color(0x9E080D18))
                    .border(if (isFocused) 1.5.dp else 1.dp, if (isFocused) palette.accent else Color(0x2BFFFFFF), shape)
                    .padding(start = 7.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0x24FFFFFF))
                ) {
                    if (nowPlaying.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = nowPlaying.artworkUrl,
                            contentDescription = nowPlaying.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                NowPlayingEqIndicator(nowPlaying.isPlaying, bar1, bar2, bar3, heightDp = 11)
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = nowPlaying.title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (nowPlaying.artist.isNotBlank()) {
                        Text(
                            text = nowPlaying.artist,
                            color = Color(0xAAFFFFFF),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3) FLOATING GLASS CARD — Balanced medium card with artwork, source & volume
        NowPlayingStyle.FLOATING_CARD -> {
            val shape = RoundedCornerShape(20.dp)
            Row(
                modifier = interactiveMod
                    .widthIn(min = 280.dp, max = 380.dp)
                    .clip(shape)
                    .background(if (isFocused) Color(0xD90E1628) else Color(0xB8090E1B))
                    .border(if (isFocused) 1.5.dp else 1.dp, if (isFocused) palette.accent else Color(0x2EFFFFFF), shape)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x24FFFFFF))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(12.dp))
                ) {
                    if (nowPlaying.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = nowPlaying.artworkUrl,
                            contentDescription = nowPlaying.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NowPlayingEqIndicator(nowPlaying.isPlaying, bar1, bar2, bar3, heightDp = 11)
                        val volText = if (nowPlaying.volume >= 0) {
                            if (nowPlaying.muted) " · Muted" else " · Vol ${nowPlaying.volume}"
                        } else ""
                        Text(
                            text = "${nowPlaying.sourceLabel}$volText",
                            color = Color(0xAAFFFFFF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = nowPlaying.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subLine.isNotBlank()) {
                        Text(
                            text = subLine,
                            color = palette.textSecondary.copy(alpha = 0.82f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 4) ALBUM ART SHOWCASE — Hero artwork + typography for music-first listening
        NowPlayingStyle.VINYL_ART -> {
            val shape = RoundedCornerShape(26.dp)
            Row(
                modifier = interactiveMod
                    .widthIn(min = 360.dp, max = 500.dp)
                    .clip(shape)
                    .background(if (isFocused) Color(0xE60D1528) else Color(0xCC080D1A))
                    .border(if (isFocused) 2.dp else 1.dp, if (isFocused) palette.accent else Color(0x38FFFFFF), shape)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x24FFFFFF))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                ) {
                    if (nowPlaying.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = nowPlaying.artworkUrl,
                            contentDescription = nowPlaying.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NowPlayingEqIndicator(nowPlaying.isPlaying, bar1, bar2, bar3, heightDp = 13)
                        val volText = if (nowPlaying.volume >= 0) {
                            if (nowPlaying.muted) " · Muted" else " · Vol ${nowPlaying.volume}"
                        } else ""
                        Text(
                            text = "${nowPlaying.sourceLabel} · ${nowPlaying.speakerName}$volText",
                            color = Color(0xB8FFFFFF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = nowPlaying.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subLine.isNotBlank()) {
                        Text(
                            text = subLine,
                            color = palette.textSecondary.copy(alpha = 0.88f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        NowPlayingStyle.HIDDEN -> Unit
    }
}

@Composable
private fun NowPlayingEqIndicator(
    isPlaying: Boolean,
    bar1: Float,
    bar2: Float,
    bar3: Float,
    heightDp: Int
) {
    if (isPlaying) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.height(heightDp.dp)
        ) {
            listOf(bar1, bar2, bar3).forEach { frac ->
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight(frac)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF38BDF8))
                )
            }
        }
    } else {
        Icon(
            imageVector = Icons.Outlined.Pause,
            contentDescription = null,
            tint = Color(0xAAFFFFFF),
            modifier = Modifier.size((heightDp + 1).dp)
        )
    }
}

@Composable
fun InputsOverlay(
    inputs: List<TvInputItem>,
    palette: AceGlassPalette,
    onSwitchInput: (String) -> Unit,
    onClose: () -> Unit
) {
    val visibleInputs = remember(inputs) {
        inputs.filter { it.connected }.ifEmpty { inputs }
    }
    val firstInputFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstInputFocus.requestFocus() }
    }

    // Right-side frosted panel matching Control Center
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAD050812))
            .clickable(onClick = onClose)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(28.dp)
                .width(420.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(PanelSurfaceBg)
                .border(1.dp, PanelBorder, RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.SettingsInputHdmi,
                            null,
                            tint = PanelIconTint,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            "Inputs",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    ControlCenterChipButton(label = "Done", onClick = onClose)
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleInputs.forEachIndexed { idx, inp ->
                        ControlCenterRow(
                            icon = Icons.Outlined.SettingsInputHdmi,
                            title = inp.customLabel.ifBlank { inp.label },
                            subtitle = if (inp.customLabel.isNotBlank()) inp.label else null,
                            focusRequester = if (idx == 0) firstInputFocus else null,
                            onDpadLeft = onClose,
                            onClick = { onSwitchInput(inp.id) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Apple tvOS-style Frosted Control Center:
 * - Horizontal profile switcher at top
 * - Up Next calendar/reminders directly underneath (hidden if not synced yet)
 * - Unified monochrome TV Controls rows
 * - Compact dark-framed QR pairing card (hidden once paired)
 */
@Composable
fun ControlCenterSheet(
    profiles: List<UserProfile>,
    activeProfile: UserProfile,
    repo: ProfileRepository,
    events: List<CalendarEvent>,
    reminders: List<ReminderItem>,
    companionUrl: String,
    companionPaired: Boolean,
    sleepTimerMinutes: Int,
    palette: AceGlassPalette,
    onSelectProfile: (String) -> Unit,
    onOpenInputs: () -> Unit,
    onStartScreensaver: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSyncApple: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSleepTv: () -> Unit,
    onRestartTv: () -> Unit,
    onClose: () -> Unit
) {
    val firstRowFocus = remember { FocusRequester() }
    var showPowerMenu by remember { mutableStateOf(false) }
    val firstPowerFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstRowFocus.requestFocus() }
    }
    LaunchedEffect(showPowerMenu) {
        if (showPowerMenu) {
            delay(60)
            runCatching { firstPowerFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAD050812))
            .clickable(onClick = onClose)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(28.dp)
                .width(420.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(PanelSurfaceBg)
                .border(1.dp, PanelBorder, RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showPowerMenu) "Power" else "Control Center",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    ControlCenterPowerButton(
                        active = showPowerMenu,
                        onDpadLeft = onClose,
                        onClick = { showPowerMenu = !showPowerMenu }
                    )
                }

                if (showPowerMenu) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlCenterRow(
                            icon = Icons.Outlined.PowerSettingsNew,
                            title = "Turn Off / Sleep TV",
                            focusRequester = firstPowerFocus,
                            onDpadLeft = { showPowerMenu = false },
                            onClick = {
                                showPowerMenu = false
                                onSleepTv()
                            }
                        )
                        ControlCenterRow(
                            icon = Icons.Outlined.RestartAlt,
                            title = "Restart TV",
                            onDpadLeft = { showPowerMenu = false },
                            onClick = {
                                showPowerMenu = false
                                onRestartTv()
                            }
                        )
                        ControlCenterRow(
                            icon = Icons.Outlined.Close,
                            title = "Cancel",
                            onDpadLeft = { showPowerMenu = false },
                            onClick = { showPowerMenu = false }
                        )
                    }
                } else {

                // Section 1: Horizontal Profile Switcher (Apple tvOS style)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Who's Watching",
                        color = Color(0x99FFFFFF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(profiles, key = { _, p -> p.id }) { idx, p ->
                            HorizontalProfileTile(
                                profile = p,
                                repo = repo,
                                isActive = p.id == activeProfile.id,
                                focusRequester = if (idx == 0) firstRowFocus else null,
                                onDpadLeft = if (idx == 0) onClose else null,
                                onClick = { onSelectProfile(p.id) }
                            )
                        }
                    }
                }

                // Section 2: Up Next on User's Calendar (only shown if synced / has real items)
                val upcomingEvents = events.take(2)
                val activeReminders = reminders.filterNot { it.completed }.take(2)
                if (upcomingEvents.isNotEmpty() || activeReminders.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x14FFFFFF))
                            .border(1.dp, PanelBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Up Next · ${activeProfile.name}",
                            color = Color(0x99FFFFFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        upcomingEvents.forEach { ev ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CalendarToday,
                                    null,
                                    tint = PanelIconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.title,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (ev.isAllDay) "All Day" else ev.startTime,
                                        color = Color(0x88FFFFFF),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        activeReminders.forEach { rem ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    null,
                                    tint = PanelIconTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = rem.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Section 2: TV Controls (same unified row height, icon slot & radius)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TV Controls",
                        color = Color(0x99FFFFFF),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    ControlCenterRow(
                        icon = Icons.Outlined.SettingsInputHdmi,
                        title = "Switch HDMI Input",
                        onDpadLeft = onClose,
                        onClick = onOpenInputs
                    )
                    ControlCenterRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "Start Screensaver",
                        onDpadLeft = onClose,
                        onClick = onStartScreensaver
                    )
                    ControlCenterRow(
                        icon = Icons.Outlined.Bedtime,
                        title = if (sleepTimerMinutes > 0) "Sleep Timer · ${sleepTimerMinutes} min" else "Sleep Timer",
                        onDpadLeft = onClose,
                        onClick = onCycleSleepTimer
                    )
                    ControlCenterRow(
                        icon = Icons.Outlined.Sync,
                        title = "Sync Apple iCloud",
                        onDpadLeft = onClose,
                        onClick = onSyncApple
                    )
                    ControlCenterRow(
                        icon = Icons.Outlined.Settings,
                        title = "Settings",
                        onDpadLeft = onClose,
                        onClick = onOpenSystemSettings
                    )
                }

                // Section 3: Compact Pairing QR Card (hidden once paired, no raw IP text)
                if (!companionPaired) {
                    val qrSessionUrl = "$companionUrl/?profile=${activeProfile.id}&session=acetv"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x18FFFFFF))
                            .border(1.dp, PanelBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QrCodeImage(content = qrSessionUrl, sizeDp = 76.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Pair Phone",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Scan to open ${activeProfile.name}'s session",
                                color = Color(0xAAFFFFFF),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                } // end else (!showPowerMenu)
            }
        }
    }
}

@Composable
private fun ControlCenterPowerButton(
    active: Boolean,
    onDpadLeft: () -> Unit,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "powerBtnScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
                when {
                    focused -> Color(0x40FFFFFF)
                    active -> Color(0x2EFFFFFF)
                    else -> Color(0x1AFFFFFF)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else PanelBorder,
                shape = CircleShape
            )
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft) {
                    onDpadLeft()
                    true
                } else false
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.Outlined.PowerSettingsNew,
            contentDescription = "Power",
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HorizontalProfileTile(
    profile: UserProfile,
    repo: ProfileRepository,
    isActive: Boolean,
    focusRequester: FocusRequester?,
    onDpadLeft: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.08f else 1f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "profileScale"
    )
    val shape = RoundedCornerShape(16.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(108.dp)
            .scale(scale)
            .clip(shape)
            .background(if (focused) Color(0x2EFFFFFF) else if (isActive) Color(0x18FFFFFF) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else if (isActive) 1.dp else 0.dp,
                color = if (focused) Color.White else if (isActive) Color(0x55FFFFFF) else Color.Transparent,
                shape = shape
            )
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && onDpadLeft != null) {
                    onDpadLeft()
                    true
                } else false
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp)
    ) {
        Box {
            ProfileAvatarCircle(profile = profile, repo = repo, size = 50.dp)
            if (isActive) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Color(0xFF0A0E19),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Text(
            text = profile.name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ControlCenterRow(
    icon: ImageVector? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    onDpadLeft: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.03f else 1f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "rowScale"
    )
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .scale(scale)
            .clip(shape)
            .background(if (focused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else PanelBorder,
                shape = shape
            )
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && onDpadLeft != null) {
                    onDpadLeft()
                    true
                } else false
            }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            if (leadingContent != null) {
                leadingContent()
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PanelIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color(0x88FFFFFF),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = PanelIconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ControlCenterChipButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) Color(0x38FFFFFF) else Color(0x1AFFFFFF))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else PanelBorder, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun AllAppsOverlay(
    apps: List<InstalledApp>,
    pinnedPackages: List<String>,
    palette: AceGlassPalette,
    onLaunchApp: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onClose: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAD050812))
            .clickable(onClick = onClose)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.82f)
                .clip(RoundedCornerShape(28.dp))
                .background(PanelSurfaceBg)
                .border(1.dp, PanelBorder, RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}
                .padding(28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("All Apps", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    ControlCenterChipButton(label = "Close", onClick = onClose)
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(apps) { app ->
                        val pinned = pinnedPackages.contains(app.packageName)
                        ControlCenterRow(
                            icon = if (pinned) Icons.Outlined.Star else Icons.Outlined.Apps,
                            title = app.label,
                            subtitle = if (pinned) "In Dock" else null,
                            onClick = { onLaunchApp(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}
