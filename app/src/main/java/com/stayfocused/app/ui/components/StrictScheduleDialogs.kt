package com.stayfocused.app.ui.components

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.stayfocused.app.data.local.entities.FocusProfileEntity
import com.stayfocused.app.data.local.entities.StrictScheduleEntity
import com.stayfocused.app.domain.ChallengeQuote
import com.stayfocused.app.domain.RandomTextChallengeEngine
import com.stayfocused.app.domain.RandomTextVerificationResult
import java.util.Locale
import com.stayfocused.app.ui.TimeFormatter
import com.stayfocused.app.ui.designsystem.MonkSegmentedControl
import com.stayfocused.app.ui.theme.MonkTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Dialog for interactive on-demand arming of Strict Mode with multi-day presets
 * and an exact expiration date & time picker.
 */
@Composable
fun ArmStrictSessionDialog(
    profiles: List<FocusProfileEntity>,
    onDismiss: () -> Unit,
    onArm: (targetEndTimeMs: Long, profileId: Long, challenge: String) -> Unit
) {
    val colors = MonkTheme.colors
    val zoneId = remember { ZoneId.systemDefault() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Presets, 1: Expiration Time

    val hourOptions = listOf(30L to "30m", 60L to "1h", 120L to "2h", 240L to "4h", 480L to "8h", 720L to "12h")
    val dayOptions = listOf(
        1L to "1 day",
        2L to "2 days",
        7L to "7 days",
        15L to "15 days",
        30L to "30 days",
        45L to "45 days",
        60L to "60 days",
        75L to "75 days",
        90L to "90 days"
    )

    var selectedPresetMinutes by remember { mutableLongStateOf(120L) }

    val currentZdt = remember { ZonedDateTime.now(zoneId) }
    var selectedDayOffset by remember { mutableIntStateOf(1) }
    var expirationHour by remember { mutableIntStateOf(currentZdt.hour) }
    var expirationMinute by remember { mutableIntStateOf((currentZdt.minute / 5) * 5) }

    val calculatedTargetEndTimeMs = remember(selectedTab, selectedPresetMinutes, selectedDayOffset, expirationHour, expirationMinute) {
        if (selectedTab == 0) {
            System.currentTimeMillis() + (selectedPresetMinutes * 60 * 1000L)
        } else {
            val targetDate = LocalDate.now(zoneId).plusDays(selectedDayOffset.toLong())
            val targetTime = LocalTime.of(
                expirationHour.coerceIn(0, 23),
                expirationMinute.coerceIn(0, 59)
            )
            val zdt = ZonedDateTime.of(targetDate, targetTime, zoneId)
            val computedMs = zdt.toInstant().toEpochMilli()
            if (computedMs <= System.currentTimeMillis()) {
                System.currentTimeMillis() + 15 * 60 * 1000L
            } else {
                computedMs
            }
        }
    }

    var selectedProfileId by remember { mutableLongStateOf(profiles.firstOrNull()?.id ?: 1L) }
    var selectedChallenge by remember { mutableStateOf("EXPIRATION_ONLY") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Arm Strict Mode",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MonkSegmentedControl(
                    options = listOf("Duration", "Exact End"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )

                if (selectedTab == 0) {
                    Text(
                        text = "Hours",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        hourOptions.forEach { (minutes, label) ->
                            val isSelected = selectedPresetMinutes == minutes
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.ember else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { selectedPresetMinutes = minutes }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }

                    Text(
                        text = "Multi-Day Commitments",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dayOptions.take(4).forEach { (days, label) ->
                            val minutes = days * 1440L
                            val isSelected = selectedPresetMinutes == minutes
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.sage else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.sage else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { selectedPresetMinutes = minutes }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dayOptions.drop(4).forEach { (days, _) ->
                            val minutes = days * 1440L
                            val isSelected = selectedPresetMinutes == minutes
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.sage else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.sage else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { selectedPresetMinutes = minutes }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${days}d",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Target Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )
                    val quickDates = listOf(
                        0 to "Today",
                        1 to "Tomorrow",
                        2 to "+2d",
                        7 to "+7d",
                        15 to "+15d",
                        30 to "+30d",
                        90 to "+90d"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickDates.take(4).forEach { (offset, label) ->
                            val isSelected = selectedDayOffset == offset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.ember else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { selectedDayOffset = offset }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickDates.drop(4).forEach { (offset, label) ->
                            val isSelected = selectedDayOffset == offset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.ember else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { selectedDayOffset = offset }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }

                    Text(
                        text = "Target Time (24h)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardAlt)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "−",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colors.ember,
                                modifier = Modifier.clickable { expirationHour = (expirationHour - 1 + 24) % 24 }
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%02d hr", expirationHour),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = colors.text
                            )
                            Text(
                                text = "+",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colors.ember,
                                modifier = Modifier.clickable { expirationHour = (expirationHour + 1) % 24 }
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardAlt)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "−",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colors.ember,
                                modifier = Modifier.clickable { expirationMinute = (expirationMinute - 5 + 60) % 60 }
                            )
                            Text(
                                text = String.format(Locale.getDefault(), "%02d min", expirationMinute),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = colors.text
                            )
                            Text(
                                text = "+",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = colors.ember,
                                modifier = Modifier.clickable { expirationMinute = (expirationMinute + 5) % 60 }
                            )
                        }
                    }
                }

                // Expiration Preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.emberDim)
                        .border(1.dp, colors.ember.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "Deactivates automatically at",
                        fontSize = 11.sp,
                        color = colors.muted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = TimeFormatter.formatExactDateTime(calculatedTargetEndTimeMs, zoneId),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ember
                    )
                    val remainingMs = maxOf(0L, calculatedTargetEndTimeMs - System.currentTimeMillis())
                    Text(
                        text = "${TimeFormatter.formatRemainingTime(remainingMs)} remaining",
                        fontSize = 11.sp,
                        color = colors.sage
                    )
                }

                if (profiles.isNotEmpty()) {
                    Text(
                        text = "Focus Profile to lock",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.text
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        profiles.forEach { profile ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedProfileId = profile.id },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedProfileId == profile.id,
                                    onClick = { selectedProfileId = profile.id },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = colors.ember,
                                        unselectedColor = colors.muted
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = profile.name, color = colors.text, fontSize = 13.sp)
                            }
                        }
                    }
                }

                Text(
                    text = "Deactivation Challenge",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text
                )

                val challenges = listOf(
                    "EXPIRATION_ONLY" to "Timer Only (Locked until time elapses)",
                    "COOL_DOWN" to "24h Delay Safety Valve",
                    "RANDOM_TEXT" to "Random Stoic Quote"
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    challenges.forEach { (type, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedChallenge = type },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedChallenge == type,
                                onClick = { selectedChallenge = type },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.ember,
                                    unselectedColor = colors.muted
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = label, color = colors.text, fontSize = 12.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onArm(calculatedTargetEndTimeMs, selectedProfileId, selectedChallenge) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.ember,
                    contentColor = colors.onAccent
                )
            ) {
                Text("Arm Strict Mode", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        }
    )
}

private class NoPasteTextToolbar(private val base: TextToolbar) : TextToolbar {
    override val status: TextToolbarStatus get() = base.status
    override fun hide() = base.hide()
    override fun showMenu(
        rect: androidx.compose.ui.geometry.Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        base.showMenu(rect, onCopyRequested, null, onCutRequested, onSelectAllRequested)
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Hardened Dialog for typing a Stoic quote challenge to disarm Strict Mode.
 * Protected with FLAG_SECURE, Compose semantics clearing, NoPasteTextToolbar,
 * shortcut key interception, and keystroke cadence telemetry.
 */
@Composable
fun RandomTextChallengeDialog(
    quote: ChallengeQuote,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val engine = remember { RandomTextChallengeEngine() }
    val startTimeMs = remember { System.currentTimeMillis() }
    var userInput by remember { mutableStateOf("") }
    var keystrokeCount by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window
        val originalFlags = window?.attributes?.flags ?: 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (originalFlags and WindowManager.LayoutParams.FLAG_SECURE == 0) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    val baseToolbar = LocalTextToolbar.current
    val noPasteToolbar = remember(baseToolbar) { NoPasteTextToolbar(baseToolbar) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        containerColor = colors.card,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Stoic Reflection Challenge",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Type the phrase verbatim to confirm intentional disarm:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardAlt)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        DisableSelection {
                            Text(
                                text = "\"${quote.text}\"",
                                fontFamily = FontFamily.Serif,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ember,
                                modifier = Modifier.clearAndSetSemantics { }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        DisableSelection {
                            Text(
                                text = "— ${quote.author}",
                                fontSize = 12.sp,
                                color = colors.muted,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .clearAndSetSemantics { }
                            )
                        }
                    }
                }

                CompositionLocalProvider(LocalTextToolbar provides noPasteToolbar) {
                    OutlinedTextField(
                        value = userInput,
                        onValueChange = { newValue ->
                            keystrokeCount++
                            userInput = newValue
                        },
                        label = { Text("Type quote here", color = colors.muted) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) {
                                    val isCtrlV = event.key == Key.V && event.isCtrlPressed
                                    val isShiftInsert = event.key == Key.Insert && event.isShiftPressed
                                    if (isCtrlV || isShiftInsert) {
                                        Toast.makeText(context, "Pasting is disabled. Please type the words mindfully.", Toast.LENGTH_SHORT).show()
                                        return@onPreviewKeyEvent true
                                    }
                                }
                                false
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.ember,
                            unfocusedBorderColor = colors.line,
                            focusedTextColor = colors.text,
                            unfocusedTextColor = colors.text,
                            cursorColor = colors.ember
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false,
                            capitalization = KeyboardCapitalization.None
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val duration = System.currentTimeMillis() - startTimeMs
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clipText = clipboard?.primaryClip?.let { clip ->
                        if (clip.itemCount > 0) clip.getItemAt(0)?.text?.toString() else null
                    }
                    val result = engine.verifyInput(
                        challengeText = quote.text,
                        userInput = userInput,
                        typingDurationMs = duration,
                        keystrokeCount = keystrokeCount,
                        clipboardText = clipText
                    )
                    when (result) {
                        is RandomTextVerificationResult.Success -> onSuccess()
                        is RandomTextVerificationResult.PasteDetected -> {
                            Toast.makeText(context, "Pasting or automated input detected! Please type the words mindfully.", Toast.LENGTH_SHORT).show()
                        }
                        is RandomTextVerificationResult.Mismatch -> {
                            Toast.makeText(context, "Quote does not match. Please verify spelling.", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.sage, contentColor = colors.onAccent)
            ) {
                Text("Verify & Disarm", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Strict Mode", color = colors.muted)
            }
        }
    )
}

/**
 * Dialog for adding or editing a recurring Focus Schedule.
 */
@Composable
fun ScheduleConfigDialog(
    initialSchedule: StrictScheduleEntity? = null,
    profiles: List<FocusProfileEntity>,
    onDismiss: () -> Unit,
    onSave: (StrictScheduleEntity) -> Unit
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    var name by remember { mutableStateOf(initialSchedule?.name ?: "Workday Focus") }
    var daysMask by remember { mutableIntStateOf(initialSchedule?.daysOfWeekMask ?: 31) }
    var startTimeText by remember {
        mutableStateOf(String.format(Locale.getDefault(), "%02d:%02d", (initialSchedule?.startMinuteOfDay ?: 540) / 60, (initialSchedule?.startMinuteOfDay ?: 540) % 60))
    }
    var endTimeText by remember {
        mutableStateOf(String.format(Locale.getDefault(), "%02d:%02d", (initialSchedule?.endMinuteOfDay ?: 1020) / 60, (initialSchedule?.endMinuteOfDay ?: 1020) % 60))
    }
    var profileId by remember { mutableLongStateOf(initialSchedule?.profileId ?: profiles.firstOrNull()?.id ?: 1L) }
    var deactivationChallenge by remember { mutableStateOf(initialSchedule?.deactivationChallenge ?: "EXPIRATION_ONLY") }

    val days = listOf("M", "T", "W", "T", "F", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (initialSchedule == null) "Add Focus Schedule" else "Edit Focus Schedule",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Schedule Name", color = colors.muted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.ember,
                        unfocusedBorderColor = colors.line,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        cursorColor = colors.ember
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Active Days",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    days.forEachIndexed { index, dayLetter ->
                        val bit = 1 shl index
                        val isSelected = (daysMask and bit) != 0

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.sage else colors.cardAlt)
                                .border(1.dp, if (isSelected) colors.sage else colors.line, CircleShape)
                                .clickable {
                                    daysMask = if (isSelected) daysMask and bit.inv() else daysMask or bit
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dayLetter,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isSelected) colors.onAccent else colors.muted
                            )
                        }
                    }
                }

                Text(
                    text = "Time Window",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Start (HH:MM)", fontSize = 11.sp, color = colors.muted)
                        OutlinedTextField(
                            value = startTimeText,
                            onValueChange = { startTimeText = it },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.ember,
                                unfocusedBorderColor = colors.line,
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text
                            )
                        )
                    }

                    Text("to", color = colors.muted, modifier = Modifier.padding(top = 16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text("End (HH:MM)", fontSize = 11.sp, color = colors.muted)
                        OutlinedTextField(
                            value = endTimeText,
                            onValueChange = { endTimeText = it },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.ember,
                                unfocusedBorderColor = colors.line,
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text
                            )
                        )
                    }
                }

                if (profiles.isNotEmpty()) {
                    Text(
                        text = "Focus Profile",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.text
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profiles.forEach { profile ->
                            val isSelected = profileId == profile.id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.ember else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { profileId = profile.id }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) colors.onAccent else colors.text
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Deactivation Challenge",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.text
                )

                val challenges = listOf(
                    "EXPIRATION_ONLY" to "Timer Only",
                    "COOL_DOWN" to "24h Delay",
                    "RANDOM_TEXT" to "Quote"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    challenges.forEach { (type, label) ->
                        val isSelected = deactivationChallenge == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) colors.ember else colors.cardAlt)
                                .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                .clickable { deactivationChallenge = type }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) colors.onAccent else colors.text
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (daysMask == 0) {
                        Toast.makeText(context, "Please select at least one active day", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val startParts = startTimeText.trim().split(":")
                    val endParts = endTimeText.trim().split(":")
                    if (startParts.size != 2 || endParts.size != 2) {
                        Toast.makeText(context, "Please enter valid times in HH:MM format", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val sH = startParts[0].toIntOrNull()
                    val sM = startParts[1].toIntOrNull()
                    val eH = endParts[0].toIntOrNull()
                    val eM = endParts[1].toIntOrNull()

                    if (sH == null || sM == null || sH !in 0..23 || sM !in 0..59 ||
                        eH == null || eM == null || eH !in 0..23 || eM !in 0..59
                    ) {
                        Toast.makeText(context, "Invalid time range. Hours 00..23, Mins 00..59", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val startMinTotal = sH * 60 + sM
                    val endMinTotal = eH * 60 + eM
                    if (startMinTotal == endMinTotal) {
                        Toast.makeText(context, "Start and end times cannot be identical", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val entity = StrictScheduleEntity(
                        id = initialSchedule?.id ?: 0L,
                        name = name.trim().ifEmpty { "Focus Schedule" },
                        daysOfWeekMask = daysMask,
                        startMinuteOfDay = startMinTotal,
                        endMinuteOfDay = endMinTotal,
                        profileId = profileId,
                        deactivationChallenge = deactivationChallenge,
                        isEnabled = initialSchedule?.isEnabled ?: true
                    )
                    onSave(entity)
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.sage, contentColor = colors.onAccent)
            ) {
                Text("Save Schedule", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        }
    )
}
