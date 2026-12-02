package com.stayfocused.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.stayfocused.app.breaks.BreakDecisionEngine
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.data.local.entities.AppLimitEntity
import com.stayfocused.app.data.local.entities.FocusProfileEntity
import com.stayfocused.app.domain.FocusSummaryShareManager
import com.stayfocused.app.domain.ProfileSwitchManager
import com.stayfocused.app.domain.ProtectionHealthChecker
import com.stayfocused.app.domain.SettingsBackupManager
import com.stayfocused.app.domain.model.DailyFocusSummaryData
import com.stayfocused.app.domain.model.PomodoroPhase
import com.stayfocused.app.domain.model.ProfileSwitchDecision
import com.stayfocused.app.domain.model.ProtectionCheckType
import com.stayfocused.app.domain.model.ProtectionOverallStatus
import com.stayfocused.app.domain.model.SettingsImportResult
import com.stayfocused.app.oem.OemSurvivalHelper
import com.stayfocused.app.receiver.StayFocusedDeviceAdminReceiver
import com.stayfocused.app.service.FocusSoundService
import com.stayfocused.app.tracker.AppUsageInfo
import com.stayfocused.app.tracker.UsageStatsTracker
import com.stayfocused.app.ui.TimeFormatter
import com.stayfocused.app.ui.components.AppIconImage
import com.stayfocused.app.ui.components.DailyUsageDial
import com.stayfocused.app.ui.components.ExportPasswordDialog
import com.stayfocused.app.ui.components.HourlyUsageChart
import com.stayfocused.app.ui.components.ImportPasswordDialog
import com.stayfocused.app.ui.components.ProtectionStatusCard
import com.stayfocused.app.ui.components.QuickProfileChipRow
import com.stayfocused.app.ui.components.SettingsBackupCard
import com.stayfocused.app.ui.components.StrictLockBlockedDialog
import com.stayfocused.app.ui.components.TakeABreakCard
import com.stayfocused.app.ui.designsystem.MonkCardTone
import com.stayfocused.app.ui.designsystem.MonkScreenHeader
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import com.stayfocused.app.vpn.DnsVpnService
import com.stayfocused.app.widget.FocusGlanceWidgetReceiver
import com.stayfocused.app.worker.WatchdogWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    database: StayFocusedDatabase,
    onNavigateToFocus: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val pomodoroState by FocusSoundService.pomodoroStateFlow.collectAsState()
    val isSoundActive by FocusSoundService.isSoundscapeActiveFlow.collectAsState()

    val appLimits by database.appLimitDao().getAllAppLimits().collectAsState(initial = emptyList())
    val activeBreak by database.breakSessionDao().getActiveBreak().collectAsState(initial = null)
    val profiles by database.focusProfileDao().getAllProfiles().collectAsState(initial = emptyList())
    val activeProfile = remember(profiles) { profiles.firstOrNull { it.isActive } }
    val activeStrictSession by database.strictSessionDao().getActiveStrictSession().collectAsState(initial = null)
    val blockedDomains by database.blockedDomainDao().getAllBlockedDomains().collectAsState(initial = emptyList())
    val hasBlockedDomains = remember(blockedDomains) { blockedDomains.any { it.isBlocked } }

    val switchManager = remember(database) { ProfileSwitchManager(database) }
    var blockedStrictProfile by remember { mutableStateOf<FocusProfileEntity?>(null) }

    var showSystemSheet by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var selectedExportUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImportUri by remember { mutableStateOf<Uri?>(null) }
    var isSharing by remember { mutableStateOf(false) }

    val usageTracker = remember(context) { UsageStatsTracker(context) }
    var hasUsagePermission by remember { mutableStateOf(usageTracker.hasUsageStatsPermission()) }
    var totalDeviceScreenTimeMs by remember { mutableLongStateOf(0L) }
    var topUsedApps by remember { mutableStateOf<List<AppUsageInfo>>(emptyList()) }
    var appToConfigureLimit by remember { mutableStateOf<AppUsageInfo?>(null) }

    var todayEpochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val hourlyDeviceTelemetry by remember(todayEpochDay) {
        database.hourlyTelemetryDao().getHourlyDeviceTelemetryForDay(todayEpochDay)
    }.collectAsState(initial = emptyList())
    val hourlyAppTelemetry by remember(todayEpochDay) {
        database.hourlyTelemetryDao().getHourlyAppTelemetryForDay(todayEpochDay)
    }.collectAsState(initial = emptyList())

    val healthChecker = remember(context, database) { ProtectionHealthChecker(context, database) }
    var protectionSnapshot by remember { mutableStateOf(healthChecker.checkAll(hasBlockedDomains)) }
    val autostartIntent = remember { OemSurvivalHelper.findResolvableAutostartIntent(context) }

    fun refreshUsageAndHealth() {
        todayEpochDay = LocalDate.now().toEpochDay()
        hasUsagePermission = usageTracker.hasUsageStatsPermission()
        protectionSnapshot = healthChecker.checkAll(hasBlockedDomains)
        if (hasUsagePermission) {
            scope.launch(Dispatchers.IO) {
                try {
                    usageTracker.syncUsageWithDatabase(database.appLimitDao())
                    usageTracker.syncHourlyTelemetry(database)
                    val totalMs = usageTracker.queryTotalDeviceScreenTimeMs()
                    val top = usageTracker.queryTopUsedApps(limit = 6)
                    withContext(Dispatchers.Main) {
                        totalDeviceScreenTimeMs = totalMs
                        topUsedApps = top
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    LaunchedEffect(hasBlockedDomains) {
        refreshUsageAndHealth()
    }

    DisposableEffect(lifecycleOwner, hasBlockedDomains) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshUsageAndHealth()
                FocusGlanceWidgetReceiver.triggerUpdateAsync(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val totalUsedMinutes = if (hasUsagePermission && totalDeviceScreenTimeMs > 0L) {
        (totalDeviceScreenTimeMs / (60 * 1000L)).toInt()
    } else {
        (appLimits.sumOf { it.currentDayUsageMs } / (60 * 1000L)).toInt()
    }
    val dailyTargetMinutes = 120

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            selectedExportUri = uri
            showExportDialog = true
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedImportUri = uri
            showImportDialog = true
        }
    }

    val vpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val serviceIntent = Intent(context, DnsVpnService::class.java).apply {
                action = DnsVpnService.ACTION_START
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        }
        refreshUsageAndHealth()
    }

    val handleFixCheck: (ProtectionCheckType) -> Unit = { checkType ->
        when (checkType) {
            ProtectionCheckType.ACCESSIBILITY -> {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
            }
            ProtectionCheckType.VPN -> {
                val prepareIntent = VpnService.prepare(context)
                if (prepareIntent != null) {
                    vpnLauncher.launch(prepareIntent)
                } else {
                    val serviceIntent = Intent(context, DnsVpnService::class.java).apply {
                        action = DnsVpnService.ACTION_START
                    }
                    ContextCompat.startForegroundService(context, serviceIntent)
                    refreshUsageAndHealth()
                }
            }
            ProtectionCheckType.BATTERY_OPTIMIZATION -> {
                context.startActivity(OemSurvivalHelper.createBatteryOptimizationIntent(context))
            }
            ProtectionCheckType.WATCHDOG -> {
                val request = OneTimeWorkRequestBuilder<WatchdogWorker>().build()
                WorkManager.getInstance(context).enqueue(request)
                Toast.makeText(context, "System watchdog triggered", Toast.LENGTH_SHORT).show()
                refreshUsageAndHealth()
            }
            ProtectionCheckType.USAGE_ACCESS -> {
                try {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                } catch (_: Exception) {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                }
            }
            ProtectionCheckType.DEVICE_ADMIN -> {
                try {
                    context.startActivity(StayFocusedDeviceAdminReceiver.createAddDeviceAdminIntent(context).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open Device Admin settings", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val (shieldLabel, shieldAccent, shieldBg) = when (protectionSnapshot.overallStatus) {
        ProtectionOverallStatus.GREEN -> Triple("Protected", colors.sage, colors.sageDim)
        ProtectionOverallStatus.AMBER -> Triple("Check", colors.ember, colors.emberDim)
        ProtectionOverallStatus.RED -> Triple("Shields Off", colors.danger, colors.dangerDim)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Header + Shield Pill + System Controls
        item {
            val todayLabel = remember(todayEpochDay) {
                LocalDate.ofEpochDay(todayEpochDay).format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
            }
            val contextSubtitle = if (activeProfile != null) {
                "$todayLabel · ${activeProfile.name}"
            } else {
                todayLabel
            }

            MonkScreenHeader(
                title = "Monk Mode",
                subtitle = contextSubtitle,
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonkStatusPill(
                            text = shieldLabel,
                            accentColor = shieldAccent,
                            containerColor = shieldBg,
                            onClick = { showSystemSheet = true }
                        )
                        IconButton(
                            onClick = { showSystemSheet = true },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.cardAlt)
                                .border(1.dp, colors.line, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Shield & Backup Settings",
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )
        }

        // Critical Permission Banner (only when Usage Access missing)
        if (!hasUsagePermission) {
            item {
                MonkSurfaceCard(tone = MonkCardTone.Ember) {
                    Text(
                        text = "Usage Access Required",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Grant Usage Access so Monk Mode can measure screen time and enforce daily app limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { handleFixCheck(ProtectionCheckType.USAGE_ACCESS) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Grant Access", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Quick Focus Profile Switcher
        item {
            QuickProfileChipRow(
                profiles = profiles,
                onProfileClick = { targetProfile ->
                    scope.launch(Dispatchers.IO) {
                        val decision = switchManager.switchProfileAtomically(targetProfile)
                        withContext(Dispatchers.Main) {
                            when (decision) {
                                is ProfileSwitchDecision.AlreadyActive -> Unit
                                is ProfileSwitchDecision.BlockedByStrictMode -> {
                                    blockedStrictProfile = decision.targetProfile
                                }
                                is ProfileSwitchDecision.ImmediateSwitch -> {
                                    Toast.makeText(context, "Switched to ${targetProfile.name}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            )
        }

        // Hero Screen Time Card
        item {
            MonkSurfaceCard(contentPadding = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Today's Screen Time",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Text(
                            text = "${appLimits.size} app limit${if (appLimits.size == 1) "" else "s"} active",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }

                    IconButton(
                        onClick = {
                            if (isSharing) return@IconButton
                            isSharing = true
                            scope.launch {
                                try {
                                    val shareManager = FocusSummaryShareManager(context)
                                    val startOfToday = UsageStatsTracker(context).getStartOfToday()
                                    val blockedDistractions = database.suppressedNotificationDao().getSuppressedCountSince(startOfToday)
                                    val dateFormatted = LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                                    val summaryData = DailyFocusSummaryData(
                                        dateText = dateFormatted,
                                        usedMinutes = totalUsedMinutes,
                                        targetMinutes = dailyTargetMinutes,
                                        activeLimitsCount = appLimits.size,
                                        blockedDistractionsCount = blockedDistractions,
                                        activeProfileName = activeProfile?.name
                                    )
                                    shareManager.shareDailySummary(summaryData)
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Could not share summary: ${e.message ?: "Unknown error"}", Toast.LENGTH_SHORT).show()
                                    }
                                } finally {
                                    isSharing = false
                                }
                            }
                        },
                        enabled = !isSharing,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.cardAlt)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share daily summary",
                            tint = if (isSharing) colors.muted else colors.ember,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    DailyUsageDial(
                        usedMinutes = totalUsedMinutes,
                        targetMinutes = dailyTargetMinutes,
                        size = 188.dp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Compact summary strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.cardAlt)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasUsagePermission) "Total device screen time" else "Tracked app usage",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Text(
                        text = if (hasUsagePermission) {
                            TimeFormatter.formatUsageDuration(totalDeviceScreenTimeMs)
                        } else {
                            "${totalUsedMinutes}m"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = colors.text,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        // Focus Sanctuary Quick Banner
        item {
            MonkSurfaceCard(
                tone = if (pomodoroState.isRunning) MonkCardTone.Ember else MonkCardTone.Default,
                contentPadding = 16.dp,
                onClick = onNavigateToFocus
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (pomodoroState.isRunning) colors.ember else colors.cardAlt),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSoundActive) Icons.Default.GraphicEq else Icons.Default.Timer,
                            contentDescription = null,
                            tint = if (pomodoroState.isRunning) colors.onAccent else colors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (pomodoroState.phase) {
                                PomodoroPhase.WORK -> "Focus Interval · ${pomodoroState.formattedRemainingTime}"
                                PomodoroPhase.SHORT_BREAK -> "Short Break · ${pomodoroState.formattedRemainingTime}"
                                PomodoroPhase.LONG_BREAK -> "Long Break · ${pomodoroState.formattedRemainingTime}"
                                PomodoroPhase.PAUSED -> "Timer Paused"
                                PomodoroPhase.IDLE -> if (isSoundActive) "Soundscape Playing" else "Focus Sanctuary"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (pomodoroState.isRunning) colors.ember else colors.text,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Text(
                            text = when {
                                pomodoroState.isRunning -> "Cycle ${pomodoroState.currentCycle} of ${pomodoroState.totalCycles} · Tap to open"
                                isSoundActive -> "Offline ambient mixer active · Tap to adjust"
                                else -> "Pomodoro timer & offline ambient soundscapes"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Focus Sanctuary",
                        tint = if (pomodoroState.isRunning) colors.ember else colors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Top Apps Today
        if (hasUsagePermission && topUsedApps.isNotEmpty()) {
            item {
                MonkSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Top Apps Today",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Text(
                            text = "Tap to set limit",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val maxUsage = topUsedApps.maxOfOrNull { it.foregroundTimeMs }?.coerceAtLeast(1L) ?: 1L

                    topUsedApps.forEachIndexed { index, app ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        val matchingLimit = appLimits.find { it.packageName == app.packageName }
                        val isShielded = matchingLimit != null && matchingLimit.isBlocked
                        val isLimitActive = matchingLimit != null && matchingLimit.dailyTimeLimitMinutes > 0 && !matchingLimit.isBlocked

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (activeStrictSession != null && activeStrictSession!!.isActive) {
                                        Toast.makeText(
                                            context,
                                            "Modifying limits is prohibited while Strict Mode is active.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        appToConfigureLimit = app
                                    }
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconImage(packageName = app.packageName, size = 40)
                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Text(
                                            text = app.appName.ifBlank { app.packageName },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.text
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isLimitActive) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(colors.emberDim)
                                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = "${matchingLimit!!.dailyTimeLimitMinutes}m",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ember
                                                )
                                            }
                                        } else if (isShielded) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(colors.dangerDim)
                                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                                            ) {
                                                Text(
                                                    text = "Blocked",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.danger
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text(
                                        text = TimeFormatter.formatUsageDuration(app.foregroundTimeMs),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = colors.muted,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                val fraction = (app.foregroundTimeMs.toFloat() / maxUsage.toFloat()).coerceIn(0.03f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.cardAlt)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (isShielded) colors.danger else colors.ember)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 24-Hour Telemetry Histogram
        if (hasUsagePermission) {
            item {
                HourlyUsageChart(
                    deviceTelemetry = hourlyDeviceTelemetry,
                    appTelemetry = hourlyAppTelemetry
                )
            }
        }

        // Mindful Break Card
        item {
            val isStrictActive = activeStrictSession != null && activeStrictSession!!.isActive
            TakeABreakCard(
                activeBreak = activeBreak,
                isStrictModeActive = isStrictActive,
                onStartBreak = { durationMinutes, reason ->
                    scope.launch(Dispatchers.IO) {
                        val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                        val isStrictNow = activeStrict != null && activeStrict.isActive
                        val breakEngine = BreakDecisionEngine()

                        if (!breakEngine.canStartBreak(reason, isStrictModeActive = isStrictNow)) {
                            withContext(Dispatchers.Main) {
                                val msg = if (isStrictNow) {
                                    "Breaks are not permitted while Strict Mode is active."
                                } else {
                                    "A valid non-empty reason is required to take a break."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                            return@launch
                        }

                        val session = breakEngine.createBreakSession(
                            currentTimeMs = System.currentTimeMillis(),
                            durationMinutes = durationMinutes,
                            reason = reason
                        )
                        database.breakSessionDao().upsertBreak(session)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "$durationMinutes minute break started", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onEndBreak = {
                    scope.launch(Dispatchers.IO) {
                        database.breakSessionDao().deactivateBreak()
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Break ended. Shields re-armed.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }

    // Shield Health & System Backup Bottom Sheet
    if (showSystemSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSystemSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.canvas,
            contentColor = colors.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Shield Health & Backup",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.text
                )

                ProtectionStatusCard(
                    snapshot = protectionSnapshot,
                    onFixCheck = handleFixCheck
                )

                SettingsBackupCard(
                    onExportClick = {
                        showSystemSheet = false
                        createDocumentLauncher.launch("monk_mode_backup.json")
                    },
                    onImportClick = {
                        showSystemSheet = false
                        openDocumentLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                    }
                )

                if (autostartIntent != null) {
                    OutlinedButton(
                        onClick = { context.startActivity(autostartIntent) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.ember)
                    ) {
                        Text(text = "Open Realme / OEM Autostart Settings", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Quick App Limit Bottom Sheet (from Top Apps Today)
    appToConfigureLimit?.let { app ->
        val existingLimit = appLimits.find { it.packageName == app.packageName }
        var isAlwaysBlocked by remember(app.packageName) {
            mutableStateOf(existingLimit?.isBlocked == true)
        }
        var minutesLimit by remember(app.packageName) {
            mutableFloatStateOf(
                if (existingLimit?.isBlocked == true) 0f
                else existingLimit?.dailyTimeLimitMinutes?.toFloat() ?: 60f
            )
        }

        ModalBottomSheet(
            onDismissRequest = { appToConfigureLimit = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
            contentColor = colors.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(packageName = app.packageName, size = 40)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text
                        )
                        Text(
                            text = "Set daily screen time limit",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                    }
                }

                HorizontalDivider(color = colors.line)

                val presets = listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 0 to "Block")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        val isSelected = if (mins == 0) {
                            isAlwaysBlocked
                        } else {
                            !isAlwaysBlocked && minutesLimit.toInt() == mins
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) colors.ember else colors.cardAlt)
                                .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                .clickable {
                                    if (mins == 0) {
                                        isAlwaysBlocked = true
                                        minutesLimit = 0f
                                    } else {
                                        isAlwaysBlocked = false
                                        minutesLimit = mins.toFloat()
                                    }
                                }
                                .padding(vertical = 9.dp),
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

                Column {
                    Text(
                        text = when {
                            isAlwaysBlocked -> "Immediate Block"
                            minutesLimit.toInt() == 0 -> "No Time Cap (0 min)"
                            else -> "Daily Limit: ${minutesLimit.toInt()} minutes"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isAlwaysBlocked) colors.danger else colors.ember
                    )
                    Text(
                        text = when {
                            isAlwaysBlocked -> "App will be blocked whenever opened."
                            minutesLimit.toInt() == 0 -> "No daily minute cap enforced (other rules still apply)."
                            else -> "App locks automatically once ${minutesLimit.toInt()}m is reached."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Slider(
                        value = if (isAlwaysBlocked) 0f else minutesLimit,
                        onValueChange = { newVal ->
                            minutesLimit = newVal
                            isAlwaysBlocked = false
                        },
                        valueRange = 0f..180f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.ember,
                            activeTrackColor = colors.ember,
                            inactiveTrackColor = colors.cardAlt
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { appToConfigureLimit = null },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.line),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.muted)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val mins = if (isAlwaysBlocked) 0 else minutesLimit.toInt()
                                val updated = existingLimit?.copy(
                                    dailyTimeLimitMinutes = mins,
                                    isBlocked = isAlwaysBlocked
                                ) ?: AppLimitEntity(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    dailyTimeLimitMinutes = mins,
                                    isBlocked = isAlwaysBlocked,
                                    currentDayUsageMs = app.foregroundTimeMs
                                )

                                val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                if (activeStrict != null && activeStrict.isActive && existingLimit != null) {
                                    val ratchetResult = com.stayfocused.app.domain.GoalDependencyValidator.validateStrictModeRatchet(existingLimit, updated)
                                    if (ratchetResult is com.stayfocused.app.domain.RatchetValidationResult.Violation) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, ratchetResult.reason, Toast.LENGTH_LONG).show()
                                        }
                                        return@launch
                                    }
                                }

                                database.appLimitDao().upsertAppLimit(updated)
                                withContext(Dispatchers.Main) {
                                    val msg = when {
                                        isAlwaysBlocked -> "Blocked ${app.appName}"
                                        mins > 0 -> "Saved ${mins}m daily limit for ${app.appName}"
                                        else -> "Removed time cap for ${app.appName}"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    appToConfigureLimit = null
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                    ) {
                        Text("Save Limit", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showExportDialog && selectedExportUri != null) {
        ExportPasswordDialog(
            onDismiss = {
                showExportDialog = false
                selectedExportUri = null
            },
            onConfirm = { password ->
                val uri = selectedExportUri
                showExportDialog = false
                selectedExportUri = null
                if (uri != null) {
                    scope.launch(Dispatchers.IO) {
                        try {
                            val backupManager = SettingsBackupManager(database)
                            val encryptedJson = backupManager.exportEncryptedBackup(password)
                            val outputStream = context.contentResolver.openOutputStream(uri)
                                ?: throw java.io.IOException("Unable to open destination file")
                            outputStream.use { stream ->
                                stream.bufferedWriter().use { it.write(encryptedJson) }
                            }
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Encrypted settings exported successfully", Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        )
    }

    if (showImportDialog && selectedImportUri != null) {
        ImportPasswordDialog(
            onDismiss = {
                showImportDialog = false
                selectedImportUri = null
            },
            onConfirm = { password ->
                val uri = selectedImportUri
                showImportDialog = false
                selectedImportUri = null
                if (uri != null) {
                    scope.launch(Dispatchers.IO) {
                        try {
                            val maxSizeBytes = 2 * 1024 * 1024
                            val content = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                                val buffer = ByteArray(8192)
                                val outputStream = java.io.ByteArrayOutputStream()
                                var bytesRead: Int
                                var totalBytes = 0
                                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                                    totalBytes += bytesRead
                                    if (totalBytes > maxSizeBytes) {
                                        throw IllegalArgumentException("Backup file exceeds maximum allowed size (2 MB)")
                                    }
                                    outputStream.write(buffer, 0, bytesRead)
                                }
                                outputStream.toString(Charsets.UTF_8.name())
                            } ?: ""
                            val backupManager = SettingsBackupManager(database)
                            val result = backupManager.importEncryptedBackup(content, password)
                            withContext(Dispatchers.Main) {
                                when (result) {
                                    is SettingsImportResult.Success -> {
                                        Toast.makeText(
                                            context,
                                            "Restored ${result.limitsImported} limits, ${result.domainsImported} domains, ${result.profilesImported} profiles",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    is SettingsImportResult.BlockedByStrictMode -> {
                                        Toast.makeText(
                                            context,
                                            "Import rejected: Cannot modify settings while Strict Mode is active",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    is SettingsImportResult.DecryptionFailed -> {
                                        Toast.makeText(
                                            context,
                                            "Decryption failed: Incorrect passphrase or corrupted backup",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    is SettingsImportResult.InvalidPayload -> {
                                        Toast.makeText(
                                            context,
                                            "Invalid backup file: ${result.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        )
    }

    blockedStrictProfile?.let { target ->
        StrictLockBlockedDialog(
            targetProfile = target,
            onDismiss = { blockedStrictProfile = null }
        )
    }
}
