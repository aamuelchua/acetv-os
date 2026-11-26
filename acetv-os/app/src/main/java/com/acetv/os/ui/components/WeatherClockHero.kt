package com.acetv.os.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acetv.os.data.ProfileRepository
import com.acetv.os.model.*
import com.acetv.os.ui.theme.AceGlassPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val MonochromeIconTint = Color(0xE6FFFFFF)

fun weatherLineIcon(code: Int): ImageVector = when (code) {
    0 -> Icons.Outlined.WbSunny
    1, 2 -> Icons.Outlined.WbCloudy
    3, 45, 48 -> Icons.Outlined.Cloud
    51, 53, 55, 61, 63, 65, 80, 81, 82 -> Icons.Outlined.WaterDrop
    71, 73, 75 -> Icons.Outlined.AcUnit
    95, 96, 99 -> Icons.Outlined.Thunderstorm
    else -> Icons.Outlined.WbCloudy
}

fun profileLineIcon(profile: UserProfile): ImageVector =
    if (profile.name.contains("family", ignoreCase = true) ||
        profile.name.contains("guest", ignoreCase = true) ||
        profile.tvTitle.contains("living", ignoreCase = true)
    ) {
        Icons.Outlined.Home
    } else {
        Icons.Outlined.Person
    }

fun personalGreeting(profileName: String): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning, $profileName"
        in 12..17 -> "Good afternoon, $profileName"
        in 18..21 -> "Good evening, $profileName"
        else -> "Welcome back, $profileName"
    }
}

private fun clockFontWeight(style: ClockStyle, defaultWeight: FontWeight): FontWeight = when (style) {
    ClockStyle.ULTRA_LIGHT -> FontWeight.ExtraLight
    ClockStyle.CLASSIC -> FontWeight.Light
    ClockStyle.BOLD_MODERN -> FontWeight.Bold
    ClockStyle.ROUNDED_DIGITAL -> FontWeight.Medium
}

private fun clockFontFamily(style: ClockStyle): FontFamily = when (style) {
    ClockStyle.ROUNDED_DIGITAL -> FontFamily.Monospace
    else -> FontFamily.Default
}

private fun scaledClockSize(baseSp: Float, size: ClockSize): TextUnit = when (size) {
    ClockSize.COMPACT -> (baseSp * 0.80f).sp
    ClockSize.MEDIUM -> baseSp.sp
    ClockSize.LARGE -> (baseSp * 1.18f).sp
}

@Composable
fun ProfileGlassCard(
    profile: UserProfile,
    palette: AceGlassPalette,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    when (profile.glassIntensity) {
        GlassIntensity.SOLID_DARK -> {
            val shape = RoundedCornerShape(cornerRadius)
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(Color(0xCC0A0F1D))
                    .border(1.dp, Color(0x2EFFFFFF), shape),
                content = content
            )
        }
        GlassIntensity.FROSTED -> {
            LiquidGlassSurface(
                palette = palette,
                cornerRadius = cornerRadius,
                clearStyle = false,
                modifier = modifier,
                content = content
            )
        }
        GlassIntensity.CLEAR -> {
            LiquidGlassSurface(
                palette = palette,
                cornerRadius = cornerRadius,
                clearStyle = true,
                modifier = modifier,
                content = content
            )
        }
    }
}

@Composable
fun rememberLiveClock(use24Hour: Boolean): Pair<String, String> {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(10_000)
        }
    }
    val date = Date(now)
    val timeFmt = if (use24Hour) "HH:mm" else "h:mm a"
    val timeStr = SimpleDateFormat(timeFmt, Locale.getDefault()).format(date).lowercase()
    val dateStr = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(date)
    return timeStr to dateStr
}

@Composable
fun WeatherClockHeader(
    profile: UserProfile,
    repo: ProfileRepository,
    weather: WeatherData,
    events: List<CalendarEvent>,
    reminders: List<ReminderItem>,
    contacts: List<ContactItem>,
    palette: AceGlassPalette,
    onOpenInputs: () -> Unit,
    onOpenControlCenter: () -> Unit
) {
    val (timeText, dateText) = rememberLiveClock(profile.use24HourClock)
    val greeting = remember(profile.name, timeText) { personalGreeting(profile.name) }
    val clockWeight = clockFontWeight(profile.clockStyle, FontWeight.Light)
    val clockFamily = clockFontFamily(profile.clockStyle)

    when (profile.layoutStyle) {
        // 1) MINIMAL ZEN — Ultra-clean gallery mode: top pills + whisper-thin corner clock only
        LayoutStyle.MINIMAL_ZEN -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    UnifiedTopPills(
                        profile = profile,
                        repo = repo,
                        palette = palette,
                        onOpenControlCenter = onOpenControlCenter,
                        onOpenInputs = onOpenInputs
                    )
                    if (profile.showGreeting) {
                        Text(
                            text = greeting,
                            color = palette.textPrimary.copy(alpha = 0.85f),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                    PinnedNotePill(profile, palette)
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (profile.showClock) {
                        Text(
                            text = timeText.replace(" am", "").replace(" pm", ""),
                            color = palette.textPrimary.copy(alpha = 0.94f),
                            fontSize = scaledClockSize(48f, profile.clockSize),
                            fontWeight = clockWeight,
                            fontFamily = clockFamily,
                            letterSpacing = (-1).sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = dateText,
                                color = palette.textSecondary.copy(alpha = 0.8f),
                                fontSize = 15.sp
                            )
                            if (profile.showWeatherComplication) {
                                Text("·", color = Color(0x77FFFFFF), fontSize = 15.sp)
                                Text(
                                    text = "${weather.currentTemp}°",
                                    color = palette.textPrimary.copy(alpha = 0.85f),
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2) CINEMA GALLERY — Maximum unobstructed art-frame view with subtle pill bar
        LayoutStyle.CINEMA_GALLERY -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        UnifiedTopPills(
                            profile = profile,
                            repo = repo,
                            palette = palette,
                            onOpenControlCenter = onOpenControlCenter,
                            onOpenInputs = onOpenInputs
                        )
                        if (profile.showGreeting) {
                            Text(
                                text = profile.tvTitle.ifBlank { profile.name },
                                color = palette.textPrimary.copy(alpha = 0.85f),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        PinnedNotePill(profile, palette)
                    }

                    if (profile.showClock || profile.showWeatherComplication) {
                        ProfileGlassCard(
                            profile = profile,
                            palette = palette,
                            cornerRadius = 50.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (profile.showWeatherComplication) {
                                    Icon(
                                        imageVector = weatherLineIcon(weather.weatherCode),
                                        contentDescription = null,
                                        tint = MonochromeIconTint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${weather.currentTemp}° ${weather.conditionText}",
                                        color = palette.textPrimary,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (profile.showClock && profile.showWeatherComplication) {
                                    Text("·", color = Color(0x66FFFFFF), fontSize = 17.sp)
                                }
                                if (profile.showClock) {
                                    Text(
                                        text = timeText,
                                        color = palette.textPrimary,
                                        fontSize = scaledClockSize(20f, profile.clockSize),
                                        fontWeight = clockWeight,
                                        fontFamily = clockFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) APPLE LOCK SCREEN (LEFT)
        LayoutStyle.LOCKSCREEN_LEFT -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (profile.showGreeting) {
                        Text(
                            text = greeting,
                            color = palette.textPrimary.copy(alpha = 0.92f),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = dateText,
                        color = palette.textSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal
                    )
                    if (profile.showClock) {
                        Text(
                            text = timeText.replace(" am", "").replace(" pm", ""),
                            color = palette.textPrimary,
                            fontSize = scaledClockSize(82f, profile.clockSize),
                            fontWeight = clockWeight,
                            fontFamily = clockFamily,
                            letterSpacing = (-2).sp,
                            lineHeight = scaledClockSize(84f, profile.clockSize)
                        )
                    }
                    if (profile.showWeatherComplication) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = weatherLineIcon(weather.weatherCode),
                                contentDescription = null,
                                tint = MonochromeIconTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${weather.currentTemp}° ${weather.conditionText}",
                                color = palette.textPrimary.copy(alpha = 0.9f),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                    PinnedNotePill(profile, palette)
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    UnifiedTopPills(
                        profile = profile,
                        repo = repo,
                        palette = palette,
                        onOpenControlCenter = onOpenControlCenter,
                        onOpenInputs = onOpenInputs
                    )
                    if (profile.showAgendaWidget) {
                        AgendaGlassCard(
                            profile = profile,
                            events = events,
                            reminders = reminders,
                            contacts = contacts,
                            palette = palette,
                            modifier = Modifier.width(380.dp)
                        )
                    }
                    if (profile.show7DayForecast && profile.showWeatherComplication && weather.daily.isNotEmpty()) {
                        FiveDayForecastCard(profile, weather, palette)
                    }
                }
            }
        }

        // 4) SMART HOME SPLIT
        LayoutStyle.AMBIENT_SPLIT -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UnifiedTopPills(
                        profile = profile,
                        repo = repo,
                        palette = palette,
                        onOpenControlCenter = onOpenControlCenter,
                        onOpenInputs = onOpenInputs
                    )
                    if (profile.showGreeting) {
                        Text(
                            text = greeting,
                            color = palette.textPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (profile.showClock) {
                        Text(
                            text = timeText,
                            color = palette.textPrimary,
                            fontSize = scaledClockSize(68f, profile.clockSize),
                            fontWeight = clockWeight,
                            fontFamily = clockFamily,
                            letterSpacing = (-1.5).sp
                        )
                    }
                    Text(
                        text = if (profile.showWeatherComplication) {
                            "$dateText  ·  ${weather.currentTemp}° ${weather.conditionText}"
                        } else {
                            dateText
                        },
                        color = palette.textSecondary,
                        fontSize = 20.sp
                    )
                    PinnedNotePill(profile, palette)
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (profile.showAgendaWidget) {
                        AgendaGlassCard(
                            profile = profile,
                            events = events,
                            reminders = reminders,
                            contacts = contacts,
                            palette = palette,
                            modifier = Modifier.width(380.dp)
                        )
                    }
                    if (profile.show7DayForecast && profile.showWeatherComplication && weather.daily.isNotEmpty()) {
                        FiveDayForecastCard(profile, weather, palette)
                    }
                }
            }
        }

        // 5) APPLE DEPTH CLOCK (CENTER)
        LayoutStyle.DEPTH_CENTER -> {
            Box(modifier = Modifier.fillMaxWidth()) {
                UnifiedTopPills(
                    profile = profile,
                    repo = repo,
                    palette = palette,
                    onOpenControlCenter = onOpenControlCenter,
                    onOpenInputs = onOpenInputs
                )

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    if (profile.showGreeting) {
                        Text(
                            text = greeting,
                            color = palette.textSecondary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                    PinnedNotePill(profile, palette)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = dateText,
                            color = palette.textPrimary.copy(alpha = 0.92f),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (profile.showWeatherComplication) {
                            Text("·", color = Color(0x88FFFFFF), fontSize = 22.sp)
                            Icon(
                                imageVector = weatherLineIcon(weather.weatherCode),
                                contentDescription = null,
                                tint = MonochromeIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${weather.currentTemp}° ${weather.conditionText}",
                                color = palette.textPrimary.copy(alpha = 0.92f),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    if (profile.showClock) {
                        Text(
                            text = timeText.replace(" am", "").replace(" pm", ""),
                            color = Color(0xF5FFFFFF),
                            fontSize = scaledClockSize(156f, profile.clockSize),
                            fontWeight = clockFontWeight(profile.clockStyle, FontWeight.Bold),
                            fontFamily = clockFamily,
                            letterSpacing = (-4).sp,
                            lineHeight = scaledClockSize(156f, profile.clockSize)
                        )
                    }
                }
            }
        }

        // 6) COMPLICATIONS HUB — Apple Watch / Standby-inspired complications strip
        LayoutStyle.COMPLICATIONS_DASH -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        UnifiedTopPills(
                            profile = profile,
                            repo = repo,
                            palette = palette,
                            onOpenControlCenter = onOpenControlCenter,
                            onOpenInputs = onOpenInputs
                        )
                        if (profile.showGreeting) {
                            Text(
                                text = greeting,
                                color = palette.textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }

                    if (profile.showClock) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = timeText,
                                color = palette.textPrimary,
                                fontSize = scaledClockSize(62f, profile.clockSize),
                                fontWeight = clockWeight,
                                fontFamily = clockFamily,
                                letterSpacing = (-1.5).sp
                            )
                            Text(
                                text = dateText,
                                color = palette.textSecondary,
                                fontSize = 18.sp
                            )
                        }
                    }
                }

                // Complications Row (modular glass pills tailored strictly to this profile)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (profile.showWeatherComplication) {
                        ComplicationPill(
                            profile = profile,
                            palette = palette,
                            icon = weatherLineIcon(weather.weatherCode),
                            label = weather.city,
                            value = "${weather.currentTemp}° · ${weather.conditionText}",
                            subValue = "H:${weather.highTemp}° L:${weather.lowTemp}°"
                        )
                    }

                    if (profile.showAgendaWidget) {
                        val nextEv = events.firstOrNull()
                        ComplicationPill(
                            profile = profile,
                            palette = palette,
                            icon = Icons.Outlined.CalendarToday,
                            label = "Next Event",
                            value = nextEv?.title ?: "Clear schedule",
                            subValue = nextEv?.let { if (it.isAllDay) "All Day" else it.startTime }
                                ?: "${events.size} upcoming"
                        )
                    }

                    if (profile.showRemindersComplication) {
                        val openCount = reminders.count { !it.completed }
                        val firstRem = reminders.firstOrNull { !it.completed }
                        ComplicationPill(
                            profile = profile,
                            palette = palette,
                            icon = Icons.Outlined.CheckCircle,
                            label = "Reminders",
                            value = if (openCount == 0) "All caught up" else "$openCount pending",
                            subValue = firstRem?.title ?: "${profile.name}'s list"
                        )
                    }

                    if (profile.integrations.pinnedNote.isNotBlank()) {
                        ComplicationPill(
                            profile = profile,
                            palette = palette,
                            icon = Icons.Outlined.StickyNote2,
                            label = "Pinned Note",
                            value = profile.integrations.pinnedNote,
                            subValue = profile.name
                        )
                    }
                }

                if (profile.show7DayForecast && profile.showWeatherComplication && weather.daily.isNotEmpty()) {
                    FiveDayForecastCard(profile, weather, palette)
                }
            }
        }

        // 7) BENTO COMMAND CENTER — Structured multi-card glass dashboard
        LayoutStyle.BENTO_COMMAND -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        UnifiedTopPills(
                            profile = profile,
                            repo = repo,
                            palette = palette,
                            onOpenControlCenter = onOpenControlCenter,
                            onOpenInputs = onOpenInputs
                        )
                        if (profile.showGreeting) {
                            Text(
                                text = greeting,
                                color = palette.textPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    PinnedNotePill(profile, palette)
                }

                // 3-Column Bento Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Bento Tile 1: Clock & Date
                    if (profile.showClock) {
                        ProfileGlassCard(
                            profile = profile,
                            palette = palette,
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(166.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = profile.tvTitle.ifBlank { "ACE TV" },
                                    color = palette.textSecondary.copy(alpha = 0.78f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = timeText.replace(" am", "").replace(" pm", ""),
                                    color = palette.textPrimary,
                                    fontSize = scaledClockSize(58f, profile.clockSize),
                                    fontWeight = clockWeight,
                                    fontFamily = clockFamily,
                                    letterSpacing = (-1.5).sp
                                )
                                Text(
                                    text = dateText,
                                    color = palette.textSecondary,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Bento Tile 2: Weather & 5-Day Mini Forecast
                    if (profile.showWeatherComplication) {
                        ProfileGlassCard(
                            profile = profile,
                            palette = palette,
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .weight(1.1f)
                                .height(166.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = weatherLineIcon(weather.weatherCode),
                                            contentDescription = null,
                                            tint = MonochromeIconTint,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = "${weather.currentTemp}°",
                                            color = Color.White,
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Light
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = weather.city,
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = weather.conditionText,
                                            color = palette.textSecondary.copy(alpha = 0.8f),
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                if (profile.show7DayForecast && weather.daily.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        weather.daily.take(5).forEach { day ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = day.dayName,
                                                    color = palette.textSecondary.copy(alpha = 0.78f),
                                                    fontSize = 11.sp
                                                )
                                                Icon(
                                                    imageVector = weatherLineIcon(day.weatherCode),
                                                    contentDescription = null,
                                                    tint = MonochromeIconTint,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${day.maxTemp}°",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bento Tile 3: Profile Agenda & Reminders
                    if (profile.showAgendaWidget || profile.showRemindersComplication) {
                        ProfileGlassCard(
                            profile = profile,
                            palette = palette,
                            cornerRadius = 22.dp,
                            modifier = Modifier
                                .weight(1.25f)
                                .height(166.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${profile.name}'s Agenda",
                                        color = palette.textSecondary.copy(alpha = 0.82f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    val openRemCount = reminders.count { !it.completed }
                                    if (profile.showRemindersComplication && openRemCount > 0) {
                                        Text(
                                            text = "$openRemCount tasks",
                                            color = Color(0xCCFFFFFF),
                                            fontSize = 12.sp
                                        )
                                    }
                                }

                                val topEvents = if (profile.showAgendaWidget) events.take(2) else emptyList()
                                val topReminders = if (profile.showRemindersComplication) {
                                    reminders.filterNot { it.completed }.take(if (topEvents.size >= 2) 1 else 2)
                                } else emptyList()

                                if (topEvents.isEmpty() && topReminders.isEmpty()) {
                                    Text(
                                        text = "Nothing upcoming — enjoy your time!",
                                        color = palette.textSecondary.copy(alpha = 0.72f),
                                        fontSize = 15.sp
                                    )
                                } else {
                                    topEvents.forEach { ev ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.CalendarToday,
                                                null,
                                                tint = MonochromeIconTint,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = ev.title,
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (ev.isAllDay) "All Day" else ev.startTime,
                                                color = palette.textSecondary.copy(alpha = 0.75f),
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    topReminders.forEach { rem ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.CheckCircle,
                                                null,
                                                tint = MonochromeIconTint,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = rem.title,
                                                color = Color(0xE6FFFFFF),
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8) CLASSIC FORECAST (RIGHT)
        LayoutStyle.CLASSIC_RIGHT -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    UnifiedTopPills(
                        profile = profile,
                        repo = repo,
                        palette = palette,
                        onOpenControlCenter = onOpenControlCenter,
                        onOpenInputs = onOpenInputs
                    )

                    if (profile.showGreeting) {
                        Text(
                            text = greeting,
                            color = palette.textPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-0.5).sp
                        )
                    }

                    PinnedNotePill(profile, palette)

                    if (profile.showAgendaWidget) {
                        AgendaGlassCard(
                            profile = profile,
                            events = events,
                            reminders = reminders,
                            contacts = contacts,
                            palette = palette,
                            modifier = Modifier.width(380.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (profile.showClock) {
                        Text(
                            text = timeText,
                            color = palette.textPrimary,
                            fontSize = scaledClockSize(64f, profile.clockSize),
                            fontWeight = clockWeight,
                            fontFamily = clockFamily,
                            letterSpacing = (-1).sp
                        )
                    }
                    Text(
                        text = dateText,
                        color = palette.textSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal
                    )
                    if (profile.showWeatherComplication) {
                        Text(
                            text = "${weather.currentTemp}°  ${weather.conditionText}",
                            color = palette.textPrimary.copy(alpha = 0.92f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Normal
                        )
                        if (profile.show7DayForecast && weather.daily.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FiveDayForecastCard(profile, weather, palette)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedNotePill(profile: UserProfile, palette: AceGlassPalette) {
    val note = profile.integrations.pinnedNote.trim()
    if (note.isBlank()) return
    ProfileGlassCard(
        profile = profile,
        palette = palette,
        cornerRadius = 50.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.StickyNote2,
                contentDescription = null,
                tint = MonochromeIconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = note,
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RowScope.ComplicationPill(
    profile: UserProfile,
    palette: AceGlassPalette,
    icon: ImageVector,
    label: String,
    value: String,
    subValue: String
) {
    ProfileGlassCard(
        profile = profile,
        palette = palette,
        cornerRadius = 20.dp,
        modifier = Modifier.weight(1f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MonochromeIconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = palette.textSecondary.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subValue,
                    color = palette.textSecondary.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun UnifiedTopPills(
    profile: UserProfile,
    repo: ProfileRepository,
    palette: AceGlassPalette,
    onOpenControlCenter: () -> Unit,
    onOpenInputs: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal ghost icon button for Profile / Control Center
        TvFocusableCircleButton(
            palette = palette,
            size = 46.dp,
            onClick = onOpenControlCenter
        ) {
            ProfileAvatarCircle(profile = profile, repo = repo, size = 34.dp)
        }

        // Minimal ghost icon button for HDMI Inputs side panel
        if (profile.showInputsBar) {
            TvFocusableCircleButton(
                palette = palette,
                size = 46.dp,
                onClick = onOpenInputs
            ) {
                Icon(
                    imageVector = Icons.Outlined.SettingsInputHdmi,
                    contentDescription = "Inputs",
                    tint = MonochromeIconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun FiveDayForecastCard(profile: UserProfile, weather: WeatherData, palette: AceGlassPalette) {
    val fiveDays = weather.daily.take(5)
    if (fiveDays.isEmpty()) return

    ProfileGlassCard(
        profile = profile,
        palette = palette,
        cornerRadius = 16.dp,
        modifier = Modifier.width(256.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                fiveDays.forEach { day ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = day.dayName,
                            color = palette.textSecondary.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal
                        )
                        Icon(
                            imageVector = weatherLineIcon(day.weatherCode),
                            contentDescription = null,
                            tint = MonochromeIconTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${day.maxTemp}°",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${day.minTemp}°",
                            color = palette.textSecondary.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
            Text(
                text = weather.city,
                color = palette.textSecondary.copy(alpha = 0.75f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun AgendaGlassCard(
    profile: UserProfile,
    events: List<CalendarEvent>,
    reminders: List<ReminderItem>,
    contacts: List<ContactItem>,
    palette: AceGlassPalette,
    modifier: Modifier = Modifier
) {
    val nextEvent = events.firstOrNull()
    val nextReminder = if (nextEvent == null && profile.showRemindersComplication) {
        reminders.firstOrNull { !it.completed }
    } else null
    val birthday = contacts.firstOrNull { it.birthday.isNotBlank() }

    if (nextEvent == null && nextReminder == null && birthday == null) return

    ProfileGlassCard(
        profile = profile,
        palette = palette,
        cornerRadius = 18.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Up Next · ${profile.name}",
                color = Color(0x99FFFFFF),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            nextEvent?.let { ev ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.CalendarToday,
                        null,
                        tint = MonochromeIconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ev.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (ev.isAllDay) "${ev.startTime} · All Day" else ev.startTime,
                            color = palette.textSecondary.copy(alpha = 0.8f),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            nextReminder?.let { rem ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        null,
                        tint = MonochromeIconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = rem.title,
                        color = Color.White,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (nextEvent == null && nextReminder == null && birthday != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.Cake,
                        null,
                        tint = MonochromeIconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${birthday.fullName} · ${birthday.birthday}",
                        color = Color.White,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
