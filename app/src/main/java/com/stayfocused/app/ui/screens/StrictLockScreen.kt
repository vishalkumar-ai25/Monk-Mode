package com.stayfocused.app.ui.screens

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.data.local.entities.FailsafeLogEntity
import com.stayfocused.app.data.local.entities.FocusProfileEntity
import com.stayfocused.app.data.local.entities.StrictScheduleEntity
import com.stayfocused.app.data.local.entities.StrictSessionEntity
import com.stayfocused.app.domain.ChallengeQuote
import com.stayfocused.app.domain.RandomTextChallengeEngine
import com.stayfocused.app.receiver.StayFocusedDeviceAdminReceiver
import com.stayfocused.app.strict.FailsafeManager
import com.stayfocused.app.strict.StrictScheduleScheduler
import com.stayfocused.app.ui.TimeFormatter
import com.stayfocused.app.ui.components.ArmStrictSessionDialog
import com.stayfocused.app.ui.components.FocusSchedulesCard
import com.stayfocused.app.ui.components.RandomTextChallengeDialog
import com.stayfocused.app.ui.components.ScheduleConfigDialog
import com.stayfocused.app.ui.designsystem.MonkCardTone
import com.stayfocused.app.ui.designsystem.MonkScreenHeader
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import com.stayfocused.app.util.ProtectionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StrictLockScreen(
    database: StayFocusedDatabase,
    failsafeManager: FailsafeManager,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeStrictSession by database.strictSessionDao().getActiveStrictSession().collectAsState(initial = null)
    val schedules by database.strictScheduleDao().getAllSchedules().collectAsState(initial = emptyList())
    val profiles by database.focusProfileDao().getAllProfiles().collectAsState(initial = emptyList())
    val currentSession = activeStrictSession
    val isStrictActive = currentSession != null && currentSession.isActive

    var showArmDialog by remember { mutableStateOf(false) }
    var showDeviceAdminWarningDialog by remember { mutableStateOf(false) }
    var showScheduleConfigDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<StrictScheduleEntity?>(null) }
    var activeChallengeQuote by remember { mutableStateOf<ChallengeQuote?>(null) }
    val protectionPrefs = remember { ProtectionPreferences(context) }
    var isBlockPowerOffEnabled by remember { mutableStateOf(protectionPrefs.isBlockPowerOffEnabled) }
    var showBlockPowerOffDisclaimerDialog by remember { mutableStateOf(false) }

    var isDeviceAdminActive by remember {
        mutableStateOf(StayFocusedDeviceAdminReceiver.isDeviceAdminActive(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDeviceAdminActive = StayFocusedDeviceAdminReceiver.isDeviceAdminActive(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val randomTextEngine = remember { RandomTextChallengeEngine() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MonkScreenHeader(
                title = "Strict Mode",
                subtitle = "Lock limits and schedule automatic focus windows",
                trailing = {
                    MonkStatusPill(
                        text = if (isStrictActive) "Armed" else "Off",
                        accentColor = if (isStrictActive) colors.danger else colors.sage,
                        containerColor = if (isStrictActive) colors.dangerDim else colors.sageDim
                    )
                }
            )
        }

        // Hero Strict Session Card
        item {
            MonkSurfaceCard(
                tone = if (isStrictActive) MonkCardTone.Danger else MonkCardTone.Default
            ) {
                Text(
                    text = if (isStrictActive) "Strict Mode Armed" else "Ready to Lock In",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isStrictActive) colors.danger else colors.text
                )
                Spacer(modifier = Modifier.height(4.dp))
                val subtext = if (isStrictActive) {
                    val now = System.currentTimeMillis()
                    val target = currentSession.targetEndTime
                    val remainingMs = maxOf(0L, target - now)
                    "${TimeFormatter.formatRemainingTime(remainingMs)} remaining · Ends ${TimeFormatter.formatExactDateTime(target)}"
                } else {
                    "Locks app limits, web filters, and settings for your chosen commitment."
                }
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (isStrictActive) {
                    val challengeType = currentSession.deactivationChallenge

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Deactivation Rule",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.muted
                            )
                            val badge = when (challengeType) {
                                "RANDOM_TEXT" -> "Stoic Quote Challenge"
                                "COOL_DOWN" -> "24h Delayed Unlock"
                                else -> "Locked Until Expiration"
                            }
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.ember
                            )
                        }

                        if (challengeType == "RANDOM_TEXT") {
                            Button(
                                onClick = { activeChallengeQuote = randomTextEngine.getRandomQuote() },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.ember,
                                    contentColor = colors.onAccent
                                )
                            ) {
                                Text("Type Challenge", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            if (!isDeviceAdminActive) {
                                showDeviceAdminWarningDialog = true
                            } else {
                                showArmDialog = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ember,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text("Arm Strict Mode", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Focus Schedules Card
        item {
            FocusSchedulesCard(
                schedules = schedules,
                profiles = profiles,
                isStrictModeActive = isStrictActive,
                onToggleSchedule = { scheduleId, isEnabled ->
                    scope.launch(Dispatchers.IO) {
                        database.strictScheduleDao().setScheduleEnabled(scheduleId, isEnabled)
                        StrictScheduleScheduler.scheduleNextBoundaryAsync(context)
                    }
                },
                onAddScheduleClick = {
                    editingSchedule = null
                    showScheduleConfigDialog = true
                },
                onEditScheduleClick = { schedule ->
                    editingSchedule = schedule
                    showScheduleConfigDialog = true
                },
                onDeleteScheduleClick = { scheduleId ->
                    scope.launch(Dispatchers.IO) {
                        database.strictScheduleDao().deleteSchedule(scheduleId)
                        StrictScheduleScheduler.scheduleNextBoundaryAsync(context)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Schedule deleted", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onLockedActionAttempt = {
                    Toast.makeText(context, "Schedules cannot be modified while Strict Mode is active.", Toast.LENGTH_LONG).show()
                }
            )
        }

        // Hardware & OS Defenses Card (combines Anti-Uninstall & Block Power Off cleanly)
        item {
            MonkSurfaceCard {
                Text(
                    text = "Tamper Defenses",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Anti-Uninstall
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Anti-Uninstall (Device Admin)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isDeviceAdminActive) {
                                "Active. Prevents uninstalling Monk Mode while Strict Mode is running."
                            } else {
                                "Required to prevent uninstalling from the home screen."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    MonkStatusPill(
                        text = if (isDeviceAdminActive) "Active" else "Off",
                        accentColor = if (isDeviceAdminActive) colors.sage else colors.ember,
                        containerColor = if (isDeviceAdminActive) colors.sageDim else colors.emberDim
                    )
                }

                if (!isDeviceAdminActive) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            try {
                                context.startActivity(StayFocusedDeviceAdminReceiver.createAddDeviceAdminIntent(context))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Unable to launch Device Admin settings", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ember,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text("Activate Anti-Uninstall", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                HorizontalDivider(
                    color = colors.line,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                // Block Power Off
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Block Power Off Menu",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isBlockPowerOffEnabled) {
                                "Power menu is dismissed during active Strict Mode to prevent reboot bypasses."
                            } else {
                                "Intercept on-screen Power Off / Restart while Strict Mode is active."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Switch(
                        checked = isBlockPowerOffEnabled,
                        onCheckedChange = { checked ->
                            if (isStrictActive) {
                                Toast.makeText(context, "Cannot change protection settings while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                return@Switch
                            }
                            if (checked) {
                                showBlockPowerOffDisclaimerDialog = true
                            } else {
                                protectionPrefs.isBlockPowerOffEnabled = false
                                isBlockPowerOffEnabled = false
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.sage,
                            uncheckedThumbColor = colors.muted,
                            uncheckedTrackColor = colors.cardAlt
                        )
                    )
                }
            }
        }

        // Safety Overrides Card
        item {
            MonkSurfaceCard {
                Text(
                    text = "Safety Overrides",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Built-in override channels so you are never irreversibly locked out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )

                Spacer(modifier = Modifier.height(16.dp))

                FailsafeLayerRow(
                    numeral = "1",
                    title = "Time-Delayed Unlock",
                    description = "24-hour cooldown prevents impulsive disarming while ensuring a deliberate exit."
                ) {
                    val session = activeStrictSession
                    if (session != null && session.isActive) {
                        val isPending = failsafeManager.isUnlockPending(session)
                        if (isPending) {
                            val remainingMs = failsafeManager.getRemainingDelayMs(session)
                            val remainingHours = remainingMs / (1000 * 3600)
                            val remainingMinutes = (remainingMs % (1000 * 3600)) / (1000 * 60)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardAlt)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Unlock Pending",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.ember
                                )
                                Text(
                                    text = "Completes in ${remainingHours}h ${remainingMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                val success = failsafeManager.tryFinalizeDelayedUnlock(session.id)
                                                withContext(Dispatchers.Main) {
                                                    if (success) {
                                                        Toast.makeText(context, "Delayed unlock completed!", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Cooldown time has not elapsed yet.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                                    ) {
                                        Text("Finalize", fontSize = 12.sp)
                                    }

                                    Button(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                failsafeManager.cancelDelayedUnlock(session.id)
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, "Unlock request cancelled.", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.danger, contentColor = colors.onAccent)
                                    ) {
                                        Text("Cancel", fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        failsafeManager.requestDelayedUnlock(session.id)
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "24-hour delayed unlock initiated.", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.emberDim, contentColor = colors.ember)
                            ) {
                                Text("Request 24h Delayed Unlock", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Text(
                            text = "Arm a strict session to activate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.line)

                FailsafeLayerRow(
                    numeral = "2",
                    title = "Scoped Boot Grace Period",
                    description = "5-minute post-reboot grace window (only when no strict session was active at boot) to resolve startup issues."
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = colors.line)

                FailsafeLayerRow(
                    numeral = "3",
                    title = "Developer ADB Escape Hatch",
                    description = "Emergency override via USB debugging without root."
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.cardAlt)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "adb shell pm disable-user --user 0 com.stayfocused.app",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = colors.muted
                        )
                    }
                }
            }
        }
    }

    if (showDeviceAdminWarningDialog) {
        AlertDialog(
            onDismissRequest = { showDeviceAdminWarningDialog = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Anti-Uninstall Not Armed",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.text
                )
            },
            text = {
                Text(
                    text = "Device Administrator is not active. Without it, Android allows uninstalling the app from the launcher to bypass Strict Mode.\n\nActivate Anti-Uninstall Protection first?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeviceAdminWarningDialog = false
                        try {
                            context.startActivity(StayFocusedDeviceAdminReceiver.createAddDeviceAdminIntent(context))
                        } catch (_: Exception) {
                            Toast.makeText(context, "Unable to launch Device Admin settings", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                ) {
                    Text("Activate Protection", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeviceAdminWarningDialog = false
                        showArmDialog = true
                    }
                ) {
                    Text("Proceed Anyway", color = colors.muted)
                }
            }
        )
    }

    if (showArmDialog) {
        ArmStrictSessionDialog(
            profiles = profiles,
            onDismiss = { showArmDialog = false },
            onArm = { targetEndTimeMs, profileId, challenge ->
                scope.launch(Dispatchers.IO) {
                    val allProfiles = database.focusProfileDao().getAllProfilesSync()
                    val targetProfileId = if (allProfiles.none { it.id == profileId }) {
                        database.focusProfileDao().upsertProfile(
                            FocusProfileEntity(
                                name = "Deep Work",
                                isActive = true,
                                isStrictMode = true,
                                activeDaysMask = 127
                            )
                        )
                    } else {
                        profileId
                    }

                    val now = System.currentTimeMillis()
                    val targetEnd = maxOf(now + 60_000L, targetEndTimeMs)
                    val newSession = StrictSessionEntity(
                        profileId = targetProfileId,
                        startTime = now,
                        targetEndTime = targetEnd,
                        startElapsedRealtime = SystemClock.elapsedRealtime(),
                        deactivationChallenge = challenge,
                        isActive = true
                    )
                    database.strictSessionDao().insertSession(newSession)
                    database.focusProfileDao().switchToProfile(targetProfileId)

                    database.failsafeLogDao().insertLog(
                        FailsafeLogEntity(
                            timestamp = now,
                            eventType = "STRICT_SESSION_ARMED",
                            details = "User manually armed Strict Mode until ${TimeFormatter.formatExactDateTime(targetEnd)} with challenge $challenge",
                            success = true
                        )
                    )

                    withContext(Dispatchers.Main) {
                        showArmDialog = false
                        Toast.makeText(context, "Strict Mode armed until ${TimeFormatter.formatExactDateTime(targetEnd)}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (activeChallengeQuote != null) {
        RandomTextChallengeDialog(
            quote = activeChallengeQuote!!,
            onDismiss = { activeChallengeQuote = null },
            onSuccess = {
                scope.launch(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val nowZdt = java.time.ZonedDateTime.now(java.time.ZoneId.systemDefault())
                    val engine = com.stayfocused.app.domain.StrictScheduleEngine()
                    database.strictSessionDao().deactivateAllSessions()

                    val enabledSchedules = database.strictScheduleDao().getEnabledSchedulesSync()
                    val activeSchedules = engine.getActiveSchedules(enabledSchedules, nowZdt, now)
                    activeSchedules.forEach { schedule ->
                        val windowEnd = engine.calculateCurrentWindowEndTime(schedule, nowZdt)
                        database.strictScheduleDao().setDismissedUntil(schedule.id, windowEnd)
                    }

                    database.failsafeLogDao().insertLog(
                        FailsafeLogEntity(
                            timestamp = now,
                            eventType = "QUOTE_CHALLENGE_SOLVED",
                            details = "User accurately completed stoic quote challenge; Strict Mode disarmed",
                            success = true
                        )
                    )

                    withContext(Dispatchers.Main) {
                        activeChallengeQuote = null
                        Toast.makeText(context, "Stoic challenge verified! Strict Mode disarmed.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showScheduleConfigDialog) {
        ScheduleConfigDialog(
            initialSchedule = editingSchedule,
            profiles = profiles,
            onDismiss = { showScheduleConfigDialog = false },
            onSave = { entity ->
                scope.launch(Dispatchers.IO) {
                    val active = database.strictSessionDao().getActiveStrictSessionSync()
                    if (active != null && active.isActive) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Cannot save schedules while Strict Mode is active.", Toast.LENGTH_LONG).show()
                        }
                        return@launch
                    }

                    val allProfiles = database.focusProfileDao().getAllProfilesSync()
                    val targetProfileId = if (allProfiles.none { it.id == entity.profileId }) {
                        database.focusProfileDao().upsertProfile(
                            FocusProfileEntity(
                                name = "Deep Work",
                                isActive = true,
                                isStrictMode = true,
                                activeDaysMask = 127
                            )
                        )
                    } else {
                        entity.profileId
                    }
                    val toSave = entity.copy(profileId = targetProfileId)

                    if (toSave.id == 0L) {
                        database.strictScheduleDao().insertSchedule(toSave)
                    } else {
                        database.strictScheduleDao().updateSchedule(toSave)
                    }
                    StrictScheduleScheduler.scheduleNextBoundaryAsync(context)
                    withContext(Dispatchers.Main) {
                        showScheduleConfigDialog = false
                        Toast.makeText(context, "Focus schedule saved", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    if (showBlockPowerOffDisclaimerDialog) {
        AlertDialog(
            onDismissRequest = { showBlockPowerOffDisclaimerDialog = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Emergency Safety Notice",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.text
                )
            },
            text = {
                Text(
                    text = "Blocking the power menu disables on-screen Power Off and Restart while Strict Mode is active.\n\nYour phone's hardware Emergency SOS (pressing Power 5 times quickly) and emergency dialers remain fully functional.\n\nEnable Block Power Off defense?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        protectionPrefs.isBlockPowerOffEnabled = true
                        isBlockPowerOffEnabled = true
                        showBlockPowerOffDisclaimerDialog = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                ) {
                    Text("Enable Defense", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockPowerOffDisclaimerDialog = false }) {
                    Text("Cancel", color = colors.muted)
                }
            }
        )
    }
}

@Composable
private fun FailsafeLayerRow(
    numeral: String,
    title: String,
    description: String,
    content: (@Composable () -> Unit)? = null
) {
    val colors = MonkTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = numeral,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = colors.ember,
            modifier = Modifier
                .width(28.dp)
                .padding(top = 1.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
            if (content != null) {
                Spacer(modifier = Modifier.height(10.dp))
                content()
            }
        }
    }
}
