package com.stayfocused.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.breaks.BreakDecisionEngine
import com.stayfocused.app.data.local.entities.BreakSessionEntity
import com.stayfocused.app.ui.TimeFormatter
import com.stayfocused.app.ui.designsystem.MonkCardTone
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun TakeABreakCard(
    activeBreak: BreakSessionEntity?,
    isStrictModeActive: Boolean = false,
    onStartBreak: (Int, String) -> Unit,
    onEndBreak: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val breakEngine = remember { BreakDecisionEngine() }
    var currentTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedDurationMinutes by remember { mutableStateOf<Int?>(null) }
    var reasonInput by remember { mutableStateOf("") }

    LaunchedEffect(activeBreak) {
        if (activeBreak != null && activeBreak.isActive && System.currentTimeMillis() < activeBreak.endTime) {
            while (isActive && System.currentTimeMillis() < activeBreak.endTime) {
                currentTimeMs = System.currentTimeMillis()
                delay(1000L)
            }
            currentTimeMs = System.currentTimeMillis()
        }
    }

    val isBreakActive = breakEngine.isBreakActive(
        currentTimeMs = currentTimeMs,
        breakSession = activeBreak,
        isStrictModeActive = isStrictModeActive
    )
    val remainingSeconds = breakEngine.calculateRemainingSeconds(
        currentTimeMs = currentTimeMs,
        breakSession = activeBreak
    )
    val remainingMs = remainingSeconds * 1000L

    MonkSurfaceCard(
        modifier = modifier,
        tone = if (isBreakActive) MonkCardTone.Ember else MonkCardTone.Default
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isBreakActive -> "Break Active"
                        isStrictModeActive -> "Breaks Locked"
                        else -> "Mindful Break"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        isBreakActive -> "App & website blocks paused temporarily."
                        isStrictModeActive -> "Unavailable while Strict Mode is armed."
                        else -> "Pause blocks briefly with a stated intention."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }

            if (isBreakActive) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = TimeFormatter.formatRemainingTime(remainingMs),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.ember,
                        fontFeatureSettings = "tnum"
                    )
                )
            } else if (isStrictModeActive) {
                Spacer(modifier = Modifier.width(8.dp))
                MonkStatusPill(
                    text = "Strict",
                    accentColor = colors.danger,
                    containerColor = colors.dangerDim
                )
            }
        }

        if (isBreakActive && !activeBreak?.reason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Intention: ${activeBreak?.reason}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.ember,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val uiState = when {
            isBreakActive -> 0
            isStrictModeActive -> 1
            selectedDurationMinutes != null -> 2
            else -> 3
        }

        AnimatedContent(
            targetState = uiState,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "breakCardState"
        ) { state ->
            when (state) {
                0 -> {
                    Button(
                        onClick = onEndBreak,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.danger,
                            contentColor = colors.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text("End Break & Re-Arm Shields", fontWeight = FontWeight.SemiBold)
                    }
                }
                1 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardAlt, RoundedCornerShape(12.dp))
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = colors.muted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Breaks are locked during active Strict Mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                }
                2 -> {
                    val duration = selectedDurationMinutes ?: 5
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardAlt, RoundedCornerShape(14.dp))
                            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Why do you need a ${duration}-minute break?",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Naming your reason helps prevent impulse scrolling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = reasonInput,
                            onValueChange = { reasonInput = it },
                            placeholder = {
                                Text("e.g. Reply to urgent message", color = colors.muted, fontSize = 13.sp)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.ember,
                                unfocusedBorderColor = colors.line,
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                cursorColor = colors.ember,
                                focusedContainerColor = colors.card,
                                unfocusedContainerColor = colors.card
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedDurationMinutes = null
                                    reasonInput = ""
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.line),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.muted)
                            ) {
                                Text("Cancel", fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    if (reasonInput.isNotBlank()) {
                                        onStartBreak(duration, reasonInput.trim())
                                        selectedDurationMinutes = null
                                        reasonInput = ""
                                    }
                                },
                                enabled = reasonInput.isNotBlank(),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.ember,
                                    contentColor = colors.onAccent,
                                    disabledContainerColor = colors.ember.copy(alpha = 0.3f),
                                    disabledContentColor = colors.onAccent.copy(alpha = 0.5f)
                                )
                            ) {
                                Text("Start Break", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickBreakButton(
                            label = "5 min",
                            modifier = Modifier.weight(1f),
                            onClick = { selectedDurationMinutes = 5 }
                        )
                        QuickBreakButton(
                            label = "10 min",
                            modifier = Modifier.weight(1f),
                            onClick = { selectedDurationMinutes = 10 }
                        )
                        QuickBreakButton(
                            label = "15 min",
                            modifier = Modifier.weight(1f),
                            onClick = { selectedDurationMinutes = 15 }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TakeABreakCard(
    activeBreak: BreakSessionEntity?,
    isStrictModeActive: Boolean,
    onStartBreak: (Int) -> Unit,
    onEndBreak: () -> Unit,
    modifier: Modifier = Modifier
) {
    TakeABreakCard(
        activeBreak = activeBreak,
        isStrictModeActive = isStrictModeActive,
        onStartBreak = { duration, _ -> onStartBreak(duration) },
        onEndBreak = onEndBreak,
        modifier = modifier
    )
}

@Composable
fun TakeABreakCard(
    activeBreak: BreakSessionEntity?,
    onStartBreak: (Int) -> Unit,
    onEndBreak: () -> Unit,
    modifier: Modifier = Modifier
) {
    TakeABreakCard(
        activeBreak = activeBreak,
        isStrictModeActive = false,
        onStartBreak = { duration, _ -> onStartBreak(duration) },
        onEndBreak = onEndBreak,
        modifier = modifier
    )
}

@Composable
private fun QuickBreakButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MonkTheme.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.cardAlt,
            contentColor = colors.text
        ),
        border = BorderStroke(1.dp, colors.line)
    ) {
        Text(text = label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}
