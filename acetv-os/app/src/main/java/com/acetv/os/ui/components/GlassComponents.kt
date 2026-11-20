package com.acetv.os.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.acetv.os.data.ProfileRepository
import com.acetv.os.model.UserProfile
import com.acetv.os.ui.theme.AceGlassPalette
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun LiquidGlassSurface(
    palette: AceGlassPalette,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    focused: Boolean = false,
    clearStyle: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (clearStyle) {
        Brush.verticalGradient(
            colors = listOf(Color(0x38080D18), Color(0x28080D18))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                if (focused) palette.glassBgFocused.copy(alpha = 0.72f) else palette.glassBg.copy(alpha = 0.52f),
                if (focused) palette.glassBgFocused.copy(alpha = 0.50f) else palette.glassBg.copy(alpha = 0.34f)
            )
        )
    }
    val borderColor = if (focused) Color.White else Color(0x2EFFFFFF)
    val borderWidth = if (focused) 2.dp else 1.dp

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(borderWidth, borderColor, shape),
        content = content
    )
}

@Composable
fun ProfileAvatarCircle(
    profile: UserProfile,
    repo: ProfileRepository,
    size: Dp = 28.dp
) {
    val avatarFile = remember(profile.id, profile.avatarPhotoUrl) { repo.avatarFile(profile.id) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x28FFFFFF))
            .border(1.dp, Color(0x40FFFFFF), CircleShape)
    ) {
        if (avatarFile != null) {
            val ctx = LocalContext.current
            val cacheKey = profile.avatarPhotoUrl.ifBlank { avatarFile.lastModified().toString() }
            AsyncImage(
                model = ImageRequest.Builder(ctx)
                    .data(avatarFile)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .build(),
                contentDescription = profile.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = profileLineIcon(profile),
                contentDescription = null,
                tint = Color(0xE6FFFFFF),
                modifier = Modifier.size(size * 0.62f)
            )
        }
    }
}

@Composable
fun TvFocusablePill(
    palette: AceGlassPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "pillScale"
    )

    LiquidGlassSurface(
        palette = palette,
        cornerRadius = 50.dp,
        focused = focused,
        modifier = modifier
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            content(focused)
        }
    }
}

@Composable
fun TvFocusableCircleButton(
    palette: AceGlassPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.12f else 1f,
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "circleScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(if (focused) Color(0x38FFFFFF) else Color(0x14FFFFFF))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color(0x33FFFFFF),
                shape = CircleShape
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        content(focused)
    }
}

@Composable
fun QrCodeImage(content: String, sizeDp: Dp = 136.dp) {
    val bitmap = remember(content) {
        runCatching {
            val sizePx = 280
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(
                        x,
                        y,
                        if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                    )
                }
            }
            bmp
        }.getOrNull()
    }

    if (bitmap != null) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .padding(5.dp)
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Companion Web App QR Code",
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Text(content, color = Color.White)
    }
}
