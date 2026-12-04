package com.acetv.os.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.acetv.os.data.ProfileRepository
import com.acetv.os.model.NowPlayingInfo
import com.acetv.os.model.PhotoItem
import com.acetv.os.model.UserProfile
import com.acetv.os.ui.theme.AceGlassPalette
import kotlinx.coroutines.delay

/**
 * Top-left sleek Liquid Glass chip shown whenever the active TV profile switches
 * (via Companion Web App, LAN IP auto-detection, Control Center, or Remote).
 */
@Composable
fun ProfileSwitchToastChip(
    visible: Boolean,
    profile: UserProfile,
    subtitle: String,
    repo: ProfileRepository,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            initialOffsetX = { -it - 40 },
            animationSpec = tween(320, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(260)),
        exit = slideOutHorizontally(
            targetOffsetX = { -it - 40 },
            animationSpec = tween(280, easing = FastOutSlowInEasing)
        ) + fadeOut(tween(240)),
        modifier = modifier
    ) {
        val shape = RoundedCornerShape(50.dp)
        val avatarFile = remember(profile.id, profile.avatarPhotoUrl) {
            repo.avatarFile(profile.id)
        }
        val accent = parseHexColor(profile.accentColor, Color(0xFF38BDF8))

        Row(
            modifier = Modifier
                .clip(shape)
                .background(Color(0xD6080D19))
                .border(1.dp, accent.copy(alpha = 0.55f), shape)
                .padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.5.dp, accent.copy(alpha = 0.85f), CircleShape)
            ) {
                if (avatarFile != null) {
                    AsyncImage(
                        model = avatarFile,
                        contentDescription = profile.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = subtitle,
                    color = accent.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
                Text(
                    text = profile.name,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color((0xFF000000L or value).toInt())
            8 -> Color(value.toInt())
            else -> fallback
        }
    }.getOrDefault(fallback)
}

/**
 * Full-screen futuristic & minimalistic AirPlay / Now Playing experience on TV.
 * Triggered by clicking the Now Playing card on the Home screen.
 */
@Composable
fun NowPlayingFullScreenOverlay(
    nowPlaying: NowPlayingInfo,
    palette: AceGlassPalette,
    onAction: (String) -> Unit,
    onClose: () -> Unit
) {
    val playPauseFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { playPauseFocus.requestFocus() }
    }

    // Track local elapsed seconds smoothly between speaker polls
    var elapsedSec by remember(nowPlaying.title, nowPlaying.artist) {
        mutableIntStateOf(nowPlaying.positionSec.coerceAtLeast(0))
    }
    LaunchedEffect(nowPlaying.positionSec, nowPlaying.updatedAtMs) {
        if (nowPlaying.positionSec > 0) {
            elapsedSec = nowPlaying.positionSec
        }
    }
    LaunchedEffect(nowPlaying.isPlaying, nowPlaying.title, nowPlaying.artist) {
        while (nowPlaying.isPlaying) {
            delay(1000L)
            elapsedSec = if (nowPlaying.durationSec > 0) {
                (elapsedSec + 1).coerceAtMost(nowPlaying.durationSec)
            } else {
                elapsedSec + 1
            }
        }
    }

    // Ambient pulse for futuristic aesthetic
    val pulseTransition = rememberInfiniteTransition(label = "npPulse")
    val ambientScale by pulseTransition.animateFloat(
        initialValue = 1.08f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientScale"
    )
    val indeterminateSweep by pulseTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep"
    )

    val progressFraction = remember(elapsedSec, nowPlaying.durationSec, indeterminateSweep, nowPlaying.isPlaying) {
        when {
            nowPlaying.durationSec > 0 -> (elapsedSec.toFloat() / nowPlaying.durationSec.toFloat()).coerceIn(0f, 1f)
            nowPlaying.isPlaying -> ((elapsedSec % 210) / 210f).coerceIn(0.05f, 0.96f)
            else -> 0.35f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF040710))
    ) {
        // 1) Heavily blurred ambient artwork backdrop
        if (nowPlaying.artworkUrl.isNotBlank()) {
            Crossfade(
                targetState = nowPlaying.artworkUrl,
                animationSpec = tween(700),
                label = "ambientArt"
            ) { artUrl ->
                AsyncImage(
                    model = artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(ambientScale)
                        .blur(72.dp)
                )
            }
        }

        // Deep futuristic vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x66060B18),
                            Color(0xCC040711),
                            Color(0xF203050C)
                        )
                    )
                )
        )

        // Top bar: Source indicator & Close hint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 56.dp, vertical = 38.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color(0x22FFFFFF))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(50.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Airplay,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${nowPlaying.sourceLabel.uppercase()} · ${nowPlaying.speakerName.uppercase()}",
                    color = Color(0xDDFFFFFF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }

            FuturisticIconChip(
                icon = Icons.Outlined.Close,
                label = "Back",
                accent = palette.accent,
                onClick = onClose
            )
        }

        // Main Center Content: Large Album Art + Track Info + Futuristic Seek Bar + Transport Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 76.dp),
            horizontalArrangement = Arrangement.spacedBy(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Hero Album Art with luminous frame
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(340.dp)
                    .shadow(36.dp, RoundedCornerShape(32.dp), ambientColor = palette.accent, spotColor = palette.accent)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0x22FFFFFF))
                    .border(1.2.dp, Color(0x3DFFFFFF), RoundedCornerShape(32.dp))
            ) {
                if (nowPlaying.artworkUrl.isNotBlank()) {
                    Crossfade(
                        targetState = nowPlaying.artworkUrl,
                        animationSpec = tween(450),
                        label = "heroArt"
                    ) { artUrl ->
                        AsyncImage(
                            model = artUrl,
                            contentDescription = nowPlaying.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        tint = Color(0xCCFFFFFF),
                        modifier = Modifier.size(110.dp)
                    )
                }
            }

            // Right Column: Track Typography + Seek Bar + Controls
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(26.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (nowPlaying.isPlaying) "NOW PLAYING" else "PAUSED",
                        color = palette.accent.copy(alpha = 0.9f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.4.sp
                    )
                    Text(
                        text = nowPlaying.title.ifBlank { nowPlaying.sourceLabel },
                        color = Color.White,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 48.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(nowPlaying.artist, nowPlaying.album)
                        .filter { it.isNotBlank() }
                        .joinToString("  ·  ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = Color(0xAAFFFFFF),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Futuristic Hairline Seek Bar
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // Track background
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x28FFFFFF))
                        )
                        // Active luminous fill
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0.02f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(palette.accent.copy(alpha = 0.7f), Color.White)
                                    )
                                )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDuration(elapsedSec),
                            color = Color(0x88FFFFFF),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = if (nowPlaying.durationSec > 0) formatDuration(nowPlaying.durationSec) else "LIVE",
                            color = Color(0x88FFFFFF),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Futuristic Minimalistic Transport & Volume Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    FuturisticTransportButton(
                        icon = Icons.Outlined.SkipPrevious,
                        contentDescription = "Previous",
                        sizeDp = 56,
                        accent = palette.accent,
                        onClick = { onAction("PREV") }
                    )
                    FuturisticTransportButton(
                        icon = if (nowPlaying.isPaused || !nowPlaying.isPlaying) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = if (nowPlaying.isPaused) "Play" else "Pause",
                        sizeDp = 72,
                        primary = true,
                        accent = palette.accent,
                        focusRequester = playPauseFocus,
                        onClick = { onAction("PAUSE") }
                    )
                    FuturisticTransportButton(
                        icon = Icons.Outlined.SkipNext,
                        contentDescription = "Next",
                        sizeDp = 56,
                        accent = palette.accent,
                        onClick = { onAction("NEXT") }
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    // Minimal Volume Cluster
                    FuturisticTransportButton(
                        icon = Icons.Outlined.VolumeDown,
                        contentDescription = "Volume Down",
                        sizeDp = 46,
                        accent = palette.accent,
                        onClick = { onAction("VOL_DOWN") }
                    )
                    FuturisticTransportButton(
                        icon = if (nowPlaying.muted) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp,
                        contentDescription = "Mute",
                        sizeDp = 46,
                        accent = palette.accent,
                        onClick = { onAction("MUTE") }
                    )
                    FuturisticTransportButton(
                        icon = Icons.Outlined.Add,
                        contentDescription = "Volume Up",
                        sizeDp = 46,
                        accent = palette.accent,
                        onClick = { onAction("VOL_UP") }
                    )
                    if (nowPlaying.volume >= 0) {
                        Text(
                            text = if (nowPlaying.muted) "MUTED" else "${nowPlaying.volume}",
                            color = Color(0x88FFFFFF),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FuturisticTransportButton(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Int,
    accent: Color,
    primary: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "transportScale"
    )
    val bg = when {
        primary && focused -> Color.White
        primary -> Color(0xE6FFFFFF)
        focused -> Color(0x38FFFFFF)
        else -> Color(0x18FFFFFF)
    }
    val tint = if (primary) Color(0xFF060913) else Color.White
    val borderColor = when {
        focused -> accent
        primary -> Color.White
        else -> Color(0x28FFFFFF)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .scale(scale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(CircleShape)
            .background(bg)
            .border(if (focused) 2.dp else 1.dp, borderColor, CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.44f).dp)
        )
    }
}

@Composable
private fun FuturisticIconChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = tween(150),
        label = "chipScale"
    )
    val shape = RoundedCornerShape(50.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .scale(scale)
            .clip(shape)
            .background(if (focused) Color(0x36FFFFFF) else Color(0x1AFFFFFF))
            .border(if (focused) 1.5.dp else 1.dp, if (focused) accent else Color(0x28FFFFFF), shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatDuration(totalSec: Int): String {
    val safe = totalSec.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%d:%02d".format(mins, secs)
}

/**
 * Apple MacBook / macOS Photo Wall style curated multi-photo collage layout.
 * Intelligently fits portrait & landscape photos of varying dimensions into one balanced screen.
 */
@Composable
fun CollageScreensaverFrame(
    photos: List<PhotoItem>,
    repo: ProfileRepository,
    kenBurnsScale: Float,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) return

    val portraits = remember(photos) { photos.filter { it.height > it.width && it.width > 0 } }
    val landscapes = remember(photos) { photos.filterNot { it.height > it.width && it.width > 0 } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF04060D))
            .padding(14.dp)
    ) {
        when {
            // 1) Portrait-rich collage: 3 vertical columns (or 2 portraits + 2 stacked landscapes)
            photos.size >= 4 && portraits.size >= 2 -> {
                val p1 = portraits[0]
                val p2 = portraits[1]
                val others = photos.filterNot { it.id == p1.id || it.id == p2.id }.take(2)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollageTile(p1, repo, kenBurnsScale, Modifier.weight(0.95f).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        others.forEach { photo ->
                            CollageTile(photo, repo, kenBurnsScale, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                    CollageTile(p2, repo, kenBurnsScale, Modifier.weight(0.95f).fillMaxHeight())
                }
            }

            // 2) Mixed hero portrait + 2 stacked landscapes (classic macOS Photo Wall look)
            photos.size >= 3 && portraits.isNotEmpty() -> {
                val heroPortrait = portraits.first()
                val rest = photos.filterNot { it.id == heroPortrait.id }.take(2)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollageTile(heroPortrait, repo, kenBurnsScale, Modifier.weight(0.85f).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(1.35f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rest.forEach { photo ->
                            CollageTile(photo, repo, kenBurnsScale, Modifier.weight(1f).fillMaxWidth())
                        }
                    }
                }
            }

            // 3) 4+ landscape / mixed photos: asymmetric 2-column bento collage
            photos.size >= 4 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1.35f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CollageTile(photos[0], repo, kenBurnsScale, Modifier.weight(1.3f).fillMaxWidth())
                        CollageTile(photos[1], repo, kenBurnsScale, Modifier.weight(0.9f).fillMaxWidth())
                    }
                    Column(
                        modifier = Modifier.weight(1.0f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CollageTile(photos[2], repo, kenBurnsScale, Modifier.weight(0.9f).fillMaxWidth())
                        CollageTile(photos[3], repo, kenBurnsScale, Modifier.weight(1.3f).fillMaxWidth())
                    }
                }
            }

            // 4) 3 landscape photos: 1 large hero left + 2 stacked right
            photos.size == 3 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollageTile(photos[0], repo, kenBurnsScale, Modifier.weight(1.4f).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CollageTile(photos[1], repo, kenBurnsScale, Modifier.weight(1f).fillMaxWidth())
                        CollageTile(photos[2], repo, kenBurnsScale, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            // 5) 2 photos: balanced side-by-side diptych
            photos.size == 2 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CollageTile(photos[0], repo, kenBurnsScale, Modifier.weight(1f).fillMaxHeight())
                    CollageTile(photos[1], repo, kenBurnsScale, Modifier.weight(1f).fillMaxHeight())
                }
            }

            // 6) Fallback single photo
            else -> {
                CollageTile(photos[0], repo, kenBurnsScale, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun CollageTile(
    photo: PhotoItem,
    repo: ProfileRepository,
    kenBurnsScale: Float,
    modifier: Modifier = Modifier
) {
    val model: Any = repo.photoFile(photo.id) ?: photo.url
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0C101B))
            .border(0.75.dp, Color(0x1EFFFFFF), shape)
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(kenBurnsScale)
        )
    }
}
