package com.stayfocused.app.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stayfocused.app.domain.model.BlockReason
import com.stayfocused.app.domain.model.LimitType
import com.stayfocused.app.ui.theme.MonkModeTheme
import com.stayfocused.app.ui.theme.MonkTheme

@Composable
fun BlockOverlayContent(
    reason: BlockReason,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier,
    quote: String = remember { BlockOverlayQuotes.getRandomQuote() }
) {
    MonkModeTheme {
        val colors = MonkTheme.colors
        Surface(
            modifier = modifier.fillMaxSize(),
            color = colors.canvas
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .background(color = colors.dangerDim, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = getBlockTitle(reason),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.text,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = getBlockDetail(reason),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "“$quote”",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    color = colors.text.copy(alpha = 0.9f)
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(36.dp))

                    Button(
                        onClick = onReturnHome,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ember,
                            contentColor = colors.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "Return to Home",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

private fun getBlockTitle(reason: BlockReason): String {
    return when (reason) {
        is BlockReason.LimitReached -> {
            when (reason.limitType) {
                LimitType.TIME_LIMIT -> "Time Limit Reached"
                LimitType.LAUNCH_LIMIT -> "Launch Limit Reached"
            }
        }
        is BlockReason.ProfileActive -> "Focus Session Active"
        is BlockReason.SettingsTamper -> "Settings Protected"
        is BlockReason.ManuallyBlocked -> "App Blocked"
        is BlockReason.WebBlocked -> "Website Restricted"
        is BlockReason.SessionCooldown -> "Cooldown in Progress"
        is BlockReason.GoalNotMet -> "Prerequisite Goal Incomplete"
        is BlockReason.MultiWindowBlocked -> if (reason.isPictureInPicture) "Picture-in-Picture Restricted" else "Split-Screen Restricted"
    }
}

private fun getBlockDetail(reason: BlockReason): String {
    return when (reason) {
        is BlockReason.LimitReached -> {
            when (reason.limitType) {
                LimitType.TIME_LIMIT -> {
                    val minutes = reason.limit / 60000L
                    "${reason.appName} has reached your daily allowance of ${minutes}m."
                }
                LimitType.LAUNCH_LIMIT -> {
                    "${reason.appName} has reached your daily launch limit of ${reason.limit} times."
                }
            }
        }
        is BlockReason.ProfileActive -> {
            "\"${reason.profileName}\" is currently active. Stay focused on your goals."
        }
        is BlockReason.SettingsTamper -> {
            reason.message
        }
        is BlockReason.ManuallyBlocked -> {
            "${reason.appName} is manually blocked to protect your attention."
        }
        is BlockReason.WebBlocked -> {
            "Access to \"${reason.target}\" is blocked by your ${reason.matchType.lowercase()} rule (${reason.matchedRule})."
        }
        is BlockReason.SessionCooldown -> {
            val remainingMin = (reason.remainingCooldownMs / 60000L).coerceAtLeast(1)
            "${reason.appName} is cooling down to prevent binge scrolling. Take a breather — cooldown active for another ${remainingMin}m."
        }
        is BlockReason.GoalNotMet -> {
            val currentMin = reason.currentGoalUsageMs / 60000L
            val targetMin = reason.targetGoalUsageMs / 60000L
            "Spend at least ${targetMin}m on ${reason.goalAppName} today before unlocking ${reason.appName} (Current: ${currentMin}m / ${targetMin}m)."
        }
        is BlockReason.MultiWindowBlocked -> {
            val modeStr = if (reason.isPictureInPicture) "Picture-in-Picture mode" else "split-screen or floating windows"
            "${reason.appName} cannot run in $modeStr alongside allowed apps while focus rules are active."
        }
    }
}
