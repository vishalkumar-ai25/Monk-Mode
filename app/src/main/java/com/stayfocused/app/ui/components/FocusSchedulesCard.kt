package com.stayfocused.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.data.local.entities.FocusProfileEntity
import com.stayfocused.app.data.local.entities.StrictScheduleEntity
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import java.util.Locale

/**
 * Card displaying and managing recurring focus schedules with anti-tamper lock enforcement.
 */
@Composable
fun FocusSchedulesCard(
    schedules: List<StrictScheduleEntity>,
    profiles: List<FocusProfileEntity>,
    isStrictModeActive: Boolean,
    onToggleSchedule: (scheduleId: Long, isEnabled: Boolean) -> Unit,
    onAddScheduleClick: () -> Unit,
    onEditScheduleClick: (StrictScheduleEntity) -> Unit,
    onDeleteScheduleClick: (scheduleId: Long) -> Unit,
    onLockedActionAttempt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")

    MonkSurfaceCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Recurring Focus Schedules",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Automatically arms Strict Mode during routine focus hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }

            if (isStrictModeActive) {
                MonkStatusPill(
                    text = "Locked",
                    accentColor = colors.danger,
                    containerColor = colors.dangerDim
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (schedules.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardAlt)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No schedules yet. Add a daily routine to stay consistent automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                schedules.forEach { schedule ->
                    val profileName = profiles.find { it.id == schedule.profileId }?.name ?: "Profile"
                    val startH = schedule.startMinuteOfDay / 60
                    val startM = schedule.startMinuteOfDay % 60
                    val endH = schedule.endMinuteOfDay / 60
                    val endM = schedule.endMinuteOfDay % 60
                    val timeStr = String.format(Locale.getDefault(), "%02d:%02d – %02d:%02d", startH, startM, endH, endM)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.cardAlt)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = schedule.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.text
                                )
                                Text(
                                    text = "$timeStr · $profileName",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = colors.muted
                                )
                            }

                            Switch(
                                checked = schedule.isEnabled,
                                onCheckedChange = { isChecked ->
                                    if (isStrictModeActive) {
                                        onLockedActionAttempt()
                                    } else {
                                        onToggleSchedule(schedule.id, isChecked)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.onAccent,
                                    checkedTrackColor = colors.sage,
                                    checkedBorderColor = colors.sage,
                                    uncheckedThumbColor = colors.muted,
                                    uncheckedTrackColor = colors.card,
                                    uncheckedBorderColor = colors.line
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            dayLetters.forEachIndexed { idx, letter ->
                                val isActive = (schedule.daysOfWeekMask and (1 shl idx)) != 0
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(
                                            if (isActive) colors.sageDim else Color.Transparent,
                                            CircleShape
                                        )
                                        .border(
                                            1.dp,
                                            if (isActive) colors.sage else colors.line,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = letter,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActive) colors.sage else colors.muted
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val challengeTag = when (schedule.deactivationChallenge) {
                            "RANDOM_TEXT" -> "Quote Challenge"
                            "COOL_DOWN" -> "24h Delay"
                            else -> "Timer Only"
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(colors.emberDim, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = challengeTag,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.ember
                                )
                            }

                            if (!isStrictModeActive) {
                                Row {
                                    TextButton(onClick = { onEditScheduleClick(schedule) }) {
                                        Text("Edit", fontSize = 12.sp, color = colors.ember)
                                    }
                                    TextButton(onClick = { onDeleteScheduleClick(schedule.id) }) {
                                        Text("Delete", fontSize = 12.sp, color = colors.danger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = {
                if (isStrictModeActive) {
                    onLockedActionAttempt()
                } else {
                    onAddScheduleClick()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isStrictModeActive) colors.cardAlt else colors.sage,
                contentColor = if (isStrictModeActive) colors.muted else colors.onAccent
            )
        ) {
            Text(
                text = if (isStrictModeActive) "Schedules Locked in Strict Mode" else "+ Add Focus Schedule",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
