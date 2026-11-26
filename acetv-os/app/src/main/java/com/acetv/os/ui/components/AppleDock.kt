package com.acetv.os.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.acetv.os.data.TvSystemService
import com.acetv.os.model.InstalledApp
import com.acetv.os.model.WatchNextItem

/**
 * Compact Continue Watching strip (max 3 sleek cards) filtered for the active profile.
 * Automatically hidden when there are no real Watch Next items from YouTube, Netflix, etc.
 */
@Composable
fun ContinueWatchingRow(
    items: List<WatchNextItem>,
    onLaunchItem: (WatchNextItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = items.take(3)
    if (visible.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Continue Watching",
            color = Color(0xCCFFFFFF),
            fontSize = 19.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            visible.forEach { item ->
                ContinueWatchingCard(
                    item = item,
                    onClick = { onLaunchItem(item) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat((3 - visible.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueWatchingCard(
    item: WatchNextItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.05f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "cwScale"
    )
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .height(106.dp)
            .scale(scale)
            .clip(shape)
            .background(Color(0xA60B101D))
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else Color(0x2EFFFFFF),
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .combinedClickable(onClick = onClick)
    ) {
        if (item.posterUrl.isNotBlank()) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x22000000), Color(0xCC060913))
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.appName,
                color = Color(0xAAFFFFFF),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x38FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressFraction)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
            }
        }
    }
}

/**
 * Primary Apple TV Favourites / Frequently Used row (16:9 colour-matched cards).
 * Long-press OK on any tile to toggle Favourite status directly from the TV remote.
 */
@Composable
fun FeaturedAppsRow(
    title: String,
    apps: List<InstalledApp>,
    favouritePackages: Set<String>,
    systemService: TvSystemService,
    columns: Int = 6,
    firstItemFocusRequester: FocusRequester? = null,
    onAnyFocused: () -> Unit = {},
    onMoveDown: (() -> Unit)? = null,
    onLaunchApp: (String) -> Unit,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colCount = columns.coerceIn(4, 6)
    val items = apps.take(colCount)
    if (items.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            color = Color(0xE6FFFFFF),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items.forEachIndexed { idx, app ->
                AppPosterCard(
                    app = app,
                    isFavourite = favouritePackages.contains(app.packageName),
                    systemService = systemService,
                    compact = colCount >= 5,
                    focusRequester = if (idx == 0) firstItemFocusRequester else null,
                    onFocused = onAnyFocused,
                    onDpadDown = onMoveDown,
                    onClick = { onLaunchApp(app.packageName) },
                    onLongClick = { onToggleFavourite(app.packageName) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat((colCount - items.size).coerceAtLeast(0)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppPosterCard(
    app: InstalledApp,
    isFavourite: Boolean,
    systemService: TvSystemService,
    compact: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onDpadDown: (() -> Unit)? = null,
    onDpadUp: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "cardScale"
    )

    val (artwork, dominantColor) = remember(app.packageName) {
        val loaded = systemService.loadAppArtwork(app.packageName)
        val color = IconColorCache.extractOrCached(app.packageName, loaded?.bitmap)
        loaded to color
    }
    val iconBitmap = remember(artwork) { artwork?.bitmap?.asImageBitmap() }
    val isBanner = artwork?.isRectangularBanner == true

    val shape = RoundedCornerShape(22.dp)
    val tileGradient = Brush.verticalGradient(
        colors = listOf(
            dominantColor.copy(alpha = if (focused) 0.94f else 0.78f),
            dominantColor.copy(alpha = if (focused) 0.74f else 0.56f),
            Color(0xCC090E1A)
        )
    )

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .scale(scale)
            .drawBehind {
                if (focused) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                dominantColor.copy(alpha = 0.65f),
                                dominantColor.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.maxDimension * 0.82f
                        ),
                        radius = size.maxDimension * 0.82f
                    )
                }
            }
            .clip(shape)
            .background(dominantColor.copy(alpha = 0.35f))
            .then(if (!isBanner) Modifier.background(tileGradient) else Modifier)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Color.White else Color(0x33FFFFFF),
                shape = shape
            )
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.key) {
                        Key.F, Key.Bookmark -> {
                            onLongClick()
                            true
                        }
                        Key.DirectionDown -> {
                            if (onDpadDown != null) {
                                onDpadDown()
                                true
                            } else false
                        }
                        Key.DirectionUp -> {
                            if (onDpadUp != null) {
                                onDpadUp()
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        if (isBanner && iconBitmap != null) {
            // Rectangular 16:9 TV Banner (YouTube, Netflix, Disney+, Prime Video, etc.) -> fill full tile!
            Image(
                bitmap = iconBitmap,
                contentDescription = app.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isFavourite || focused) {
                Icon(
                    imageVector = if (isFavourite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFavourite) "Favourite" else "Hold OK to favourite",
                    tint = Color(if (isFavourite) 0xF0FFFFFF else 0xA0FFFFFF),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(20.dp)
                )
            }
        } else {
            // Square app icon -> colour-matched blended tile with centered native-ratio icon + title
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 12.dp)
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap,
                        contentDescription = app.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = if (compact) 12.dp else 14.dp)
                            .fillMaxHeight(if (compact) 0.56f else 0.60f)
                            .aspectRatio(1f)
                    )
                } else {
                    Text(
                        text = app.label.take(2).uppercase(),
                        color = Color.White,
                        fontSize = if (compact) 20.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                if (isFavourite || focused) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (isFavourite) "Favourite" else "Hold OK to favourite",
                        tint = Color(if (isFavourite) 0xE6FFFFFF else 0x80FFFFFF),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(if (compact) 16.dp else 18.dp)
                    )
                }

                Text(
                    text = app.label,
                    color = Color.White,
                    fontSize = if (compact) 15.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }
    }
}
