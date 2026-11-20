package com.acetv.os.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

    when (profile.layoutStyle) {
        LayoutStyle.LOCKSCREEN_LEFT -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = greeting,
                        color = palette.textPrimary.copy(alpha = 0.92f),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = dateText,
                        color = palette.textSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        text = timeText.replace(" am", "").replace(" pm", ""),
                        color = palette.textPrimary,
                        fontSize = 82.sp,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = (-2).sp,
                        lineHeight = 84.sp
                    )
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
                            events = events,
                            reminders = reminders,
                            contacts = contacts,
                            palette = palette,
                            modifier = Modifier.width(380.dp)
                        )
                    }
                }
            }
        }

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
                    Text(
                        text = greeting,
                        color = palette.textPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = timeText,
                        color = palette.textPrimary,
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.5).sp
                    )
                    Text(
                        text = "$dateText  ·  ${weather.currentTemp}° ${weather.conditionText}",
                        color = palette.textSecondary,
                        fontSize = 20.sp
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AgendaGlassCard(
                        events = events,
                        reminders = reminders,
                        contacts = contacts,
                        palette = palette,
                        modifier = Modifier.width(380.dp)
                    )
                    if (profile.show7DayForecast && weather.daily.isNotEmpty()) {
                        FiveDayForecastCard(weather, palette)
                    }
                }
            }
        }

        LayoutStyle.DEPTH_CENTER -> {
            // Apple Depth-Effect Center Clock: monumental centered clock rendered
            // behind the real extracted foreground layer of the active wallpaper!
            Box(modifier = Modifier.fillMaxWidth()) {
                UnifiedTopPills(
                    profile = profile,
                    repo = repo,
                    palette = palette,
                    onOpenControlCenter = onOpenControlCenter,
                    onOpenInputs = onOpenInputs
                )

                Text(
                    text = greeting,
                    color = palette.textSecondary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.align(Alignment.TopEnd)
                )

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

                    Text(
                        text = timeText.replace(" am", "").replace(" pm", ""),
                        color = Color(0xF5FFFFFF),
                        fontSize = 156.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-4).sp,
                        lineHeight = 156.sp
                    )
                }
            }
        }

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

                    Text(
                        text = greeting,
                        color = palette.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.5).sp
                    )

                    if (profile.showAgendaWidget) {
                        AgendaGlassCard(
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
                    Text(
                        text = timeText,
                        color = palette.textPrimary,
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1).sp
                    )
                    Text(
                        text = dateText,
                        color = palette.textSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Text(
                        text = "${weather.currentTemp}°  ${weather.conditionText}",
                        color = palette.textPrimary.copy(alpha = 0.92f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Normal
                    )
                    if (profile.show7DayForecast && weather.daily.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        FiveDayForecastCard(weather, palette)
                    }
                }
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

/**
 * Clean, borderless/clear 5-day forecast with zero internal rectangle shadow artifact.
 */
@Composable
fun FiveDayForecastCard(weather: WeatherData, palette: AceGlassPalette) {
    val fiveDays = weather.daily.take(5)
    if (fiveDays.isEmpty()) return

    LiquidGlassSurface(
        palette = palette,
        cornerRadius = 16.dp,
        clearStyle = true,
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
    events: List<CalendarEvent>,
    reminders: List<ReminderItem>,
    contacts: List<ContactItem>,
    palette: AceGlassPalette,
    modifier: Modifier = Modifier
) {
    val nextEvent = events.firstOrNull()
    val nextReminder = if (nextEvent == null) reminders.firstOrNull { !it.completed } else null
    val birthday = contacts.firstOrNull { it.birthday.isNotBlank() }

    if (nextEvent == null && nextReminder == null && birthday == null) return

    LiquidGlassSurface(
        palette = palette,
        cornerRadius = 18.dp,
        clearStyle = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Up Next",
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
