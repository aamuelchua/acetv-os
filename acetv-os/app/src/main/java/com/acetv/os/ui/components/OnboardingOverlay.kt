package com.acetv.os.ui.components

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class OnboardingStepInfo(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val STEPS = listOf(
    OnboardingStepInfo("Create your profile", "Enter your name and upload a photo on your phone", Icons.Outlined.Person),
    OnboardingStepInfo("Choose layout & theme", "Pick your clock style and frosted glass theme", Icons.Outlined.Palette),
    OnboardingStepInfo("Name your HDMI inputs", "Label your PlayStation, Apple TV, or soundbar", Icons.Outlined.SettingsInputHdmi),
    OnboardingStepInfo("Weather & Apple Calendar", "Set your city and optionally connect iCloud", Icons.Outlined.CalendarToday)
)

@Composable
fun OnboardingOverlay(
    companionUrl: String,
    currentStep: Int,
    onSkip: () -> Unit
) {
    val qrUrl = "$companionUrl/?onboard=1&session=acetv"
    val skipFocus = remember { FocusRequester() }
    var skipFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { skipFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10192D), Color(0xFF060913))
                )
            )
            .padding(horizontal = 64.dp, vertical = 48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Column: Welcome + Live Step Progress synced from Phone
            Column(
                modifier = Modifier.weight(1.2f),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Welcome to ACE TV",
                        color = Color.White,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.2).sp
                    )
                    Text(
                        text = "Scan the code with your iPhone or Android to set up your TV in a minute.",
                        color = Color(0xB8FFFFFF),
                        fontSize = 20.sp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    STEPS.forEachIndexed { idx, step ->
                        val stepNum = idx + 1
                        val isDone = currentStep > stepNum
                        val isCurrent = currentStep == stepNum || (currentStep == 0 && idx == 0)
                        var stepFocused by remember { mutableStateOf(false) }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    when {
                                        stepFocused -> Color(0x30FFFFFF)
                                        isCurrent -> Color(0x1EFFFFFF)
                                        else -> Color(0x0BFFFFFF)
                                    }
                                )
                                .border(
                                    width = if (stepFocused) 2.dp else 1.dp,
                                    color = when {
                                        stepFocused -> Color.White
                                        isCurrent -> Color(0x55FFFFFF)
                                        else -> Color(0x18FFFFFF)
                                    },
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .onFocusChanged { stepFocused = it.isFocused }
                                .focusable()
                                .clickable(onClick = onSkip)
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isDone) Color.White else Color(0x22FFFFFF))
                            ) {
                                Icon(
                                    imageVector = if (isDone) Icons.Outlined.Check else step.icon,
                                    contentDescription = null,
                                    tint = if (isDone) Color(0xFF060913) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = step.title,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                                )
                                Text(
                                    text = step.subtitle,
                                    color = Color(0x99FFFFFF),
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // Right Column: Big Scannable QR Code Card + Skip Button
            Column(
                modifier = Modifier.weight(0.8f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0x16FFFFFF))
                        .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(30.dp))
                        .padding(28.dp)
                ) {
                    QrCodeImage(content = qrUrl, sizeDp = 210.dp)
                    Text(
                        text = if (currentStep > 0) "Setting up on your phone…" else "Scan with your phone",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = companionUrl,
                        color = Color(0x99FFFFFF),
                        fontSize = 14.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(if (skipFocused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
                        .border(
                            width = if (skipFocused) 2.dp else 1.dp,
                            color = if (skipFocused) Color.White else Color(0x2EFFFFFF),
                            shape = RoundedCornerShape(50.dp)
                        )
                        .focusRequester(skipFocus)
                        .onFocusChanged { skipFocused = it.isFocused }
                        .focusable()
                        .clickable(onClick = onSkip)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Skip Setup on TV",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
