package com.acetv.os.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acetv.os.model.*
import kotlinx.coroutines.delay

private enum class SettingsSection(val label: String, val icon: ImageVector) {
    APPEARANCE("Appearance", Icons.Outlined.Palette),
    SCREENSAVER("Screensaver", Icons.Outlined.AutoAwesome),
    AIRPLAY_SPEAKER("AirPlay Speaker", Icons.Outlined.Speaker),
    COMPANION("Companion & Pairing", Icons.Outlined.QrCode2),
    APPLE_CLOUD("Apple iCloud", Icons.Outlined.Cloud),
    ABOUT("System & About", Icons.Outlined.Info)
}

private val SettingsIconTint = Color(0xE6FFFFFF)
private val SettingsSurface = Color(0xE00A0E19)
private val SettingsBorder = Color(0x28FFFFFF)

@Composable
fun SettingsOverlay(
    profile: UserProfile,
    companionUrl: String,
    companionPaired: Boolean,
    deviceModel: String,
    eventsCount: Int,
    remindersCount: Int,
    contactsCount: Int,
    airPlaySpeakerEnabled: Boolean,
    airPlaySpeakerName: String,
    airPlaySpeakerStatus: String,
    onToggleAirPlaySpeaker: () -> Unit,
    onCycleAirPlaySpeakerName: () -> Unit,
    onUpdateProfile: (UserProfile) -> Unit,
    onStartScreensaver: () -> Unit,
    onSyncApple: () -> Unit,
    onResetPairing: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onFactoryReset: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onClose: () -> Unit
) {
    var selectedSection by remember { mutableStateOf(SettingsSection.APPEARANCE) }
    val firstNavFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstNavFocus.requestFocus() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8050812))
            .clickable(onClick = onClose)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.86f)
                .clip(RoundedCornerShape(30.dp))
                .background(SettingsSurface)
                .border(1.dp, SettingsBorder, RoundedCornerShape(30.dp))
                .clickable(enabled = false) {}
                .padding(30.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                // Header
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
                            Icons.Outlined.Settings,
                            contentDescription = null,
                            tint = SettingsIconTint,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Settings",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    SettingsPillButton(label = "Done", onClick = onClose)
                }

                // Split Pane: Left Navigation + Right Content
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    // Left Category List
                    Column(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsSection.entries.forEachIndexed { idx, section ->
                            val isSelected = selectedSection == section
                            SettingsNavRow(
                                icon = section.icon,
                                label = section.label,
                                selected = isSelected,
                                focusRequester = if (idx == 0) firstNavFocus else null,
                                onClick = { selectedSection = section }
                            )
                        }
                    }

                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(SettingsBorder)
                    )

                    // Right Detail Pane
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (selectedSection) {
                            SettingsSection.APPEARANCE -> {
                                SettingsSectionTitle("Home Screen · ${profile.name}")

                                SettingsActionRow(
                                    title = "Layout Style",
                                    value = when (profile.layoutStyle) {
                                        LayoutStyle.MINIMAL_ZEN -> "Minimal Zen"
                                        LayoutStyle.CINEMA_GALLERY -> "Cinema Gallery"
                                        LayoutStyle.CLASSIC_RIGHT -> "Classic Forecast"
                                        LayoutStyle.LOCKSCREEN_LEFT -> "Apple Lock Screen"
                                        LayoutStyle.DEPTH_CENTER -> "Apple Depth Clock"
                                        LayoutStyle.AMBIENT_SPLIT -> "Smart Home Split"
                                        LayoutStyle.COMPLICATIONS_DASH -> "Complications Hub"
                                        LayoutStyle.BENTO_COMMAND -> "Bento Command Center"
                                    },
                                    onClick = {
                                        val list = LayoutStyle.entries
                                        val next = list[(list.indexOf(profile.layoutStyle) + 1) % list.size]
                                        onUpdateProfile(profile.copy(layoutStyle = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Glass Theme",
                                    value = profile.themePreset.name
                                        .lowercase()
                                        .split("_")
                                        .joinToString(" ") { it.replaceFirstChar(Char::uppercase) },
                                    onClick = {
                                        val list = ThemePreset.entries
                                        val next = list[(list.indexOf(profile.themePreset) + 1) % list.size]
                                        onUpdateProfile(profile.copy(themePreset = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Glass Style",
                                    value = when (profile.glassIntensity) {
                                        GlassIntensity.CLEAR -> "Clear Glass"
                                        GlassIntensity.FROSTED -> "Frosted Liquid"
                                        GlassIntensity.SOLID_DARK -> "Solid Dark"
                                    },
                                    onClick = {
                                        val list = GlassIntensity.entries
                                        val next = list[(list.indexOf(profile.glassIntensity) + 1) % list.size]
                                        onUpdateProfile(profile.copy(glassIntensity = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Clock Typography",
                                    value = when (profile.clockStyle) {
                                        ClockStyle.ULTRA_LIGHT -> "Ultra Light"
                                        ClockStyle.CLASSIC -> "Classic"
                                        ClockStyle.BOLD_MODERN -> "Bold Modern"
                                        ClockStyle.ROUNDED_DIGITAL -> "Digital Mono"
                                    },
                                    onClick = {
                                        val list = ClockStyle.entries
                                        val next = list[(list.indexOf(profile.clockStyle) + 1) % list.size]
                                        onUpdateProfile(profile.copy(clockStyle = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Clock Size",
                                    value = when (profile.clockSize) {
                                        ClockSize.COMPACT -> "Compact"
                                        ClockSize.MEDIUM -> "Medium"
                                        ClockSize.LARGE -> "Large"
                                    },
                                    onClick = {
                                        val list = ClockSize.entries
                                        val next = list[(list.indexOf(profile.clockSize) + 1) % list.size]
                                        onUpdateProfile(profile.copy(clockSize = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Clock Format",
                                    value = if (profile.use24HourClock) "24-Hour" else "12-Hour",
                                    onClick = {
                                        onUpdateProfile(profile.copy(use24HourClock = !profile.use24HourClock))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Show Clock",
                                    value = if (profile.showClock) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showClock = !profile.showClock))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Personal Greeting",
                                    value = if (profile.showGreeting) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showGreeting = !profile.showGreeting))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Weather Complication",
                                    value = if (profile.showWeatherComplication) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showWeatherComplication = !profile.showWeatherComplication))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Temperature Unit",
                                    value = if (profile.temperatureUnit == "F") "Fahrenheit (°F)" else "Celsius (°C)",
                                    onClick = {
                                        val next = if (profile.temperatureUnit == "F") "C" else "F"
                                        onUpdateProfile(profile.copy(temperatureUnit = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "5-Day Weather Forecast",
                                    value = if (profile.show7DayForecast) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(show7DayForecast = !profile.show7DayForecast))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Up Next Calendar Card",
                                    value = if (profile.showAgendaWidget) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showAgendaWidget = !profile.showAgendaWidget))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Reminders Complication",
                                    value = if (profile.showRemindersComplication) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showRemindersComplication = !profile.showRemindersComplication))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Favourites Row Size",
                                    value = "${profile.favouritesColumns.coerceIn(4, 6)} apps",
                                    onClick = {
                                        val next = when (profile.favouritesColumns) {
                                            4 -> 5
                                            5 -> 6
                                            else -> 4
                                        }
                                        onUpdateProfile(profile.copy(favouritesColumns = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Continue Watching Row",
                                    value = if (profile.showContinueWatching) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(showContinueWatching = !profile.showContinueWatching))
                                    }
                                )
                            }

                            SettingsSection.SCREENSAVER -> {
                                SettingsSectionTitle("Ambient Screensaver")

                                SettingsActionRow(
                                    title = "Start After Idle",
                                    value = if (profile.screensaverTimeoutMinutes == 0) {
                                        "Off"
                                    } else {
                                        "${profile.screensaverTimeoutMinutes} min"
                                    },
                                    onClick = {
                                        val steps = listOf(0, 1, 3, 5, 10, 15)
                                        val next = steps[(steps.indexOf(profile.screensaverTimeoutMinutes) + 1) % steps.size]
                                        onUpdateProfile(profile.copy(screensaverTimeoutMinutes = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Photo Interval",
                                    value = "${profile.screensaverIntervalSeconds} sec",
                                    onClick = {
                                        val steps = listOf(10, 20, 30, 60)
                                        val next = steps[(steps.indexOf(profile.screensaverIntervalSeconds) + 1) % steps.size]
                                        onUpdateProfile(profile.copy(screensaverIntervalSeconds = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Ken Burns Motion",
                                    value = if (profile.screensaverKenBurns) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(screensaverKenBurns = !profile.screensaverKenBurns))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Show Clock & Weather",
                                    value = if (profile.screensaverShowClock) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(screensaverShowClock = !profile.screensaverShowClock))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Music Now Playing Style",
                                    value = when (profile.nowPlayingStyle) {
                                        NowPlayingStyle.MINIMAL_TEXT -> "Minimalist Text"
                                        NowPlayingStyle.COMPACT_PILL -> "Compact Pill"
                                        NowPlayingStyle.FLOATING_CARD -> "Glass Card"
                                        NowPlayingStyle.VINYL_ART -> "Album Showcase"
                                        NowPlayingStyle.HIDDEN -> "Hidden"
                                    },
                                    onClick = {
                                        val list = NowPlayingStyle.entries
                                        val next = list[(list.indexOf(profile.nowPlayingStyle) + 1) % list.size]
                                        onUpdateProfile(profile.copy(nowPlayingStyle = next))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Auto-Slideshow on Music",
                                    value = if (profile.autoSlideshowOnMusic) "On" else "Off",
                                    onClick = {
                                        onUpdateProfile(profile.copy(autoSlideshowOnMusic = !profile.autoSlideshowOnMusic))
                                    }
                                )

                                SettingsActionRow(
                                    title = "Preview Screensaver Now",
                                    value = "Start",
                                    onClick = onStartScreensaver
                                )
                            }

                            SettingsSection.AIRPLAY_SPEAKER -> {
                                SettingsSectionTitle("AirPlay Home Speaker")

                                SettingsActionRow(
                                    title = "Appear as Home Speaker",
                                    value = if (airPlaySpeakerEnabled) "On" else "Off",
                                    onClick = onToggleAirPlaySpeaker
                                )

                                SettingsActionRow(
                                    title = "Speaker Name",
                                    value = airPlaySpeakerName,
                                    onClick = onCycleAirPlaySpeakerName
                                )

                                SettingsInfoRow("Receiver Status", airPlaySpeakerStatus)
                                SettingsInfoRow("Supported Senders", "iPhone, iPad & Mac (AirPlay Audio)")

                                Text(
                                    text = "When enabled, ACE TV OS advertises itself on your local Wi-Fi as an AirPlay Home Speaker. Audio routes through your TV and eARC speakers while ACE TV stays on screen with live track info and album artwork.",
                                    color = Color(0x99FFFFFF),
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }

                            SettingsSection.COMPANION -> {
                                SettingsSectionTitle("Companion Web App (PWA)")

                                val qrUrl = "$companionUrl/?profile=${profile.id}&session=acetv"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0x16FFFFFF))
                                        .border(1.dp, SettingsBorder, RoundedCornerShape(18.dp))
                                        .padding(18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    QrCodeImage(content = qrUrl, sizeDp = 124.dp)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "Scan to open ${profile.name}'s session",
                                            color = Color.White,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Upload 4K screensaver photos, profile pictures, reorder favourites, and configure Apple iCloud from your phone.",
                                            color = Color(0xB8FFFFFF),
                                            fontSize = 15.sp
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = companionUrl,
                                            color = Color(0xFF7DD3FC),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                if (companionPaired) {
                                    SettingsActionRow(
                                        title = "Control Center QR Card",
                                        value = "Show Again",
                                        onClick = onResetPairing
                                    )
                                }
                            }

                            SettingsSection.APPLE_CLOUD -> {
                                SettingsSectionTitle("Apple Calendar, Reminders & Contacts")

                                SettingsInfoRow("Sync Status", profile.appleCloud.lastSyncStatus.ifBlank { "Not configured" })
                                SettingsInfoRow("Synced Items", "$eventsCount events · $remindersCount reminders · $contactsCount contacts")

                                SettingsActionRow(
                                    title = "Sync Apple iCloud Now",
                                    value = "Refresh",
                                    onClick = onSyncApple
                                )

                                Text(
                                    text = "Configure your Apple ID App-Specific Password or public WebCal (.ics) URL in the Companion Web App.",
                                    color = Color(0x99FFFFFF),
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }

                            SettingsSection.ABOUT -> {
                                SettingsSectionTitle("System & About")

                                SettingsInfoRow("ACE TV OS", "Version 1.0.0")
                                SettingsInfoRow("Device", deviceModel)
                                SettingsInfoRow("Weather Provider", "Open-Meteo")
                                SettingsInfoRow("Remote Shortcuts", "Hold OK: Favourite · Menu / C: Control Center · Input / I: HDMI")

                                Spacer(Modifier.height(6.dp))
                                SettingsActionRow(
                                    title = "Replay TV Setup Wizard",
                                    value = "Start",
                                    onClick = onReplayOnboarding
                                )
                                SettingsActionRow(
                                    title = "Factory Reset ACE TV",
                                    value = "Reset All",
                                    onClick = onFactoryReset
                                )
                                SettingsActionRow(
                                    title = "Open Android TV System Settings",
                                    value = "Open",
                                    onClick = onOpenAndroidSettings
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        color = Color(0x99FFFFFF),
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.03f else 1f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "navScale"
    )
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .scale(scale)
            .clip(shape)
            .background(
                when {
                    focused -> Color(0x38FFFFFF)
                    selected -> Color(0x22FFFFFF)
                    else -> Color.Transparent
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else if (selected) SettingsBorder else Color.Transparent,
                shape = shape
            )
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = SettingsIconTint, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.02f else 1f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "settingRowScale"
    )
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(scale)
            .clip(shape)
            .background(if (focused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else SettingsBorder, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        Text(value, color = Color(0xCCFFFFFF), fontSize = 17.sp)
    }
}

@Composable
private fun SettingsInfoRow(title: String, value: String) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0x10FFFFFF))
            .border(1.dp, SettingsBorder, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color(0xB8FFFFFF), fontSize = 16.sp)
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SettingsPillButton(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (focused) Color(0x38FFFFFF) else Color(0x1AFFFFFF))
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else SettingsBorder, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}
