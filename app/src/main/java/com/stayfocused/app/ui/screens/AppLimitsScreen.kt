package com.stayfocused.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.data.local.entities.AppLimitEntity
import com.stayfocused.app.data.local.entities.ShortFormRuleEntity
import com.stayfocused.app.domain.GoalDependencyValidator
import com.stayfocused.app.domain.GoalValidationResult
import com.stayfocused.app.domain.RatchetValidationResult
import com.stayfocused.app.ui.components.AppIconImage
import com.stayfocused.app.ui.designsystem.MonkEmptyState
import com.stayfocused.app.ui.designsystem.MonkScreenHeader
import com.stayfocused.app.ui.designsystem.MonkSearchField
import com.stayfocused.app.ui.designsystem.MonkSectionHeader
import com.stayfocused.app.ui.designsystem.MonkSegmentedControl
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LimitSegment(val label: String) {
    APPS("Apps"),
    FEEDS("Reels & Shorts")
}

data class InstalledAppItem(
    val packageName: String,
    val appName: String
)

data class AppLimitConfigTarget(
    val packageName: String,
    val appName: String,
    val initialMinutes: Int = 15,
    val initialIsBlocked: Boolean = false,
    val initialLaunches: Int = 0,
    val initialSessionAllowanceMinutes: Int = 0,
    val initialCooldownDurationMinutes: Int = 0,
    val initialGoalPackageName: String? = null,
    val initialGoalDurationMinutes: Int = 0
)

private fun AppLimitEntity?.toConfigTarget(
    packageName: String,
    appName: String,
    defaultMinutes: Int = 15
): AppLimitConfigTarget {
    return AppLimitConfigTarget(
        packageName = packageName,
        appName = this?.appName ?: appName,
        initialMinutes = this?.dailyTimeLimitMinutes ?: defaultMinutes,
        initialIsBlocked = this?.isBlocked ?: false,
        initialLaunches = this?.dailyLaunchLimit ?: 0,
        initialSessionAllowanceMinutes = this?.sessionAllowanceMinutes ?: 0,
        initialCooldownDurationMinutes = this?.cooldownDurationMinutes ?: 0,
        initialGoalPackageName = this?.goalPackageName,
        initialGoalDurationMinutes = this?.goalDurationMinutes ?: 0
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitsScreen(
    database: StayFocusedDatabase,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedSegment by remember { mutableStateOf(LimitSegment.APPS) }
    val appLimits by database.appLimitDao().getAllAppLimits().collectAsState(initial = emptyList())
    val shortFormRules by database.shortFormRuleDao().getAllRulesFlow().collectAsState(initial = emptyList())
    val activeStrictSession by database.strictSessionDao().getActiveStrictSession().collectAsState(initial = null)

    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var editingTarget by remember { mutableStateOf<AppLimitConfigTarget?>(null) }

    LaunchedEffect(Unit) {
        val pm = context.packageManager
        val items = withContext(Dispatchers.IO) {
            val mainIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            resolveInfos.mapNotNull { resolveInfo ->
                val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = resolveInfo.loadLabel(pm).toString()
                InstalledAppItem(packageName = pkg, appName = label)
            }.distinctBy { it.packageName }.sortedBy { it.appName.lowercase() }
        }
        installedApps = items
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MonkScreenHeader(
                    title = when (selectedSegment) {
                        LimitSegment.APPS -> "App Limits"
                        LimitSegment.FEEDS -> "Reels & Shorts"
                    },
                    subtitle = when (selectedSegment) {
                        LimitSegment.APPS -> "Daily time limits, launch caps, cooldowns, and app blocks"
                        LimitSegment.FEEDS -> "Block short-form feeds while keeping videos and chats open"
                    }
                )

                MonkSegmentedControl(
                    options = LimitSegment.entries.map { it.label },
                    selectedIndex = selectedSegment.ordinal,
                    onSelect = { selectedSegment = LimitSegment.entries[it] },
                    icons = listOf(Icons.Default.Apps, Icons.Default.PlayCircleOutline)
                )
            }
        }

        if (selectedSegment == LimitSegment.APPS) {
            // Search Bar
            item {
                MonkSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search installed apps (e.g. YouTube, Instagram)"
                )
            }

            // Search Results (when typing)
            if (searchQuery.isNotBlank()) {
                val filteredApps = installedApps.filter {
                    it.appName.contains(searchQuery, ignoreCase = true) ||
                        it.packageName.contains(searchQuery, ignoreCase = true)
                }.take(12)

                if (filteredApps.isEmpty()) {
                    item {
                        MonkEmptyState(
                            title = "No matching apps",
                            subtitle = "Try another app name or package."
                        )
                    }
                } else {
                    items(filteredApps, key = { "search_${it.packageName}" }) { appItem ->
                        val existing = appLimits.find { it.packageName.equals(appItem.packageName, ignoreCase = true) }
                        InstalledAppRow(
                            appItem = appItem,
                            existingLimit = existing,
                            onConfigure = {
                                editingTarget = existing.toConfigTarget(
                                    packageName = appItem.packageName,
                                    appName = appItem.appName,
                                    defaultMinutes = 15
                                )
                            }
                        )
                    }
                }
            } else {
                // Quick Presets Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quick Presets",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.muted
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val popularPresets = listOf(
                                Triple("YouTube", "com.google.android.youtube", 15),
                                Triple("Instagram", "com.instagram.android", 15),
                                Triple("WhatsApp", "com.whatsapp", 30),
                                Triple("Chrome", "com.android.chrome", 30),
                                Triple("Reddit", "com.reddit.frontpage", 15)
                            )
                            popularPresets.forEach { (name, pkg, defaultMins) ->
                                val existing = appLimits.find { it.packageName == pkg }
                                PresetButton(
                                    text = name,
                                    isConfigured = existing != null,
                                    onClick = {
                                        editingTarget = existing.toConfigTarget(
                                            packageName = pkg,
                                            appName = name,
                                            defaultMinutes = defaultMins
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Configured Limits
                item {
                    MonkSectionHeader(
                        title = "Configured Limits",
                        trailing = {
                            Text(
                                text = "${appLimits.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted
                            )
                        }
                    )
                }

                if (appLimits.isEmpty()) {
                    item {
                        MonkEmptyState(
                            icon = Icons.Default.Apps,
                            title = "No app limits yet",
                            subtitle = "Tap a quick preset above or choose any installed app below to set a daily limit."
                        )
                    }
                } else {
                    items(appLimits, key = { it.packageName }) { appLimit ->
                        AppLimitItemCard(
                            entity = appLimit,
                            onToggleBlocked = { isBlocked ->
                                scope.launch(Dispatchers.IO) {
                                    val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                    if (!isBlocked && activeStrict != null && activeStrict.isActive) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Unshielding apps is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                        }
                                        return@launch
                                    }
                                    database.appLimitDao().upsertAppLimit(appLimit.copy(isBlocked = isBlocked))
                                }
                            },
                            onEditLimits = {
                                editingTarget = appLimit.toConfigTarget(
                                    packageName = appLimit.packageName,
                                    appName = appLimit.appName
                                )
                            },
                            onTestLaunch = {
                                val launchIntent = context.packageManager.getLaunchIntentForPackage(appLimit.packageName)
                                if (launchIntent != null) {
                                    try {
                                        context.startActivity(launchIntent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Could not launch: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "App is not launchable directly", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDelete = {
                                scope.launch(Dispatchers.IO) {
                                    val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                    if (activeStrict != null && activeStrict.isActive) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Removing app limits is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                        }
                                        return@launch
                                    }
                                    database.appLimitDao().deleteAppLimit(appLimit.packageName)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Removed ${appLimit.appName}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }

                // All Installed Apps
                if (installedApps.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        MonkSectionHeader(
                            title = "Installed Apps",
                            trailing = {
                                Text(
                                    text = "${installedApps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted
                                )
                            }
                        )
                    }

                    items(installedApps, key = { "installed_${it.packageName}" }) { appItem ->
                        val existing = appLimits.find { it.packageName.equals(appItem.packageName, ignoreCase = true) }
                        InstalledAppRow(
                            appItem = appItem,
                            existingLimit = existing,
                            onConfigure = {
                                editingTarget = existing.toConfigTarget(
                                    packageName = appItem.packageName,
                                    appName = appItem.appName,
                                    defaultMinutes = 15
                                )
                            }
                        )
                    }
                }
            }
        } else {
            // SHORT-FORM FEEDS SEGMENT
            item {
                MonkSurfaceCard {
                    Text(
                        text = "Short-Form Feed Protection",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Blocks addictive vertical feeds (Shorts, Reels, Stories, Spotlight) while keeping regular videos, search, and chats open.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                }
            }

            if (shortFormRules.isEmpty()) {
                item {
                    MonkEmptyState(
                        title = "No feed targets found",
                        subtitle = "Supported short-form feeds will appear here automatically."
                    )
                }
            } else {
                items(shortFormRules, key = { "feed_${it.id}" }) { rule ->
                    ShortFormRuleRow(
                        rule = rule,
                        isLockedInStrict = activeStrictSession != null && rule.isBlocked,
                        onToggleBlocked = { newBlocked ->
                            scope.launch(Dispatchers.IO) {
                                val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                if (!newBlocked && activeStrict != null && activeStrict.isActive) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Unshielding feeds is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    }
                                    return@launch
                                }
                                database.shortFormRuleDao().setBlocked(rule.id, newBlocked)
                            }
                        },
                        onUpdateScrollLimit = { limit ->
                            scope.launch(Dispatchers.IO) {
                                val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                if (activeStrict != null && activeStrict.isActive && rule.isBlocked && limit > rule.dailyScrollLimit) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Increasing scroll allowance is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    }
                                    return@launch
                                }
                                database.shortFormRuleDao().setDailyScrollLimit(rule.id, limit)
                            }
                        }
                    )
                }
            }
        }
    }

    // Spacious ModalBottomSheet for App Limit Configuration
    if (editingTarget != null) {
        val target = editingTarget!!
        var isAlwaysBlocked by remember(target.packageName) { mutableStateOf(target.initialIsBlocked) }
        var minutesLimit by remember(target.packageName) { mutableFloatStateOf(target.initialMinutes.toFloat()) }
        var launchLimit by remember(target.packageName) { mutableFloatStateOf(target.initialLaunches.toFloat()) }
        var sessionAllowance by remember(target.packageName) { mutableFloatStateOf(target.initialSessionAllowanceMinutes.toFloat()) }
        var cooldownDuration by remember(target.packageName) { mutableFloatStateOf((if (target.initialCooldownDurationMinutes > 0) target.initialCooldownDurationMinutes else 15).toFloat()) }
        var selectedGoalPackage by remember(target.packageName) { mutableStateOf(target.initialGoalPackageName) }
        var goalDuration by remember(target.packageName) { mutableFloatStateOf((if (target.initialGoalDurationMinutes > 0) target.initialGoalDurationMinutes else 15).toFloat()) }
        var showGoalPicker by remember(target.packageName) { mutableStateOf(false) }

        if (showGoalPicker) {
            val candidateGoalApps = remember(installedApps, target.packageName) {
                installedApps.filter {
                    it.packageName != target.packageName && it.packageName != context.packageName
                }
            }
            var goalAppSearch by remember { mutableStateOf("") }
            val filteredGoalApps = remember(candidateGoalApps, goalAppSearch) {
                if (goalAppSearch.isBlank()) candidateGoalApps
                else candidateGoalApps.filter {
                    it.appName.contains(goalAppSearch, ignoreCase = true) || it.packageName.contains(goalAppSearch, ignoreCase = true)
                }
            }

            AlertDialog(
                onDismissRequest = { showGoalPicker = false },
                containerColor = colors.card,
                shape = RoundedCornerShape(22.dp),
                title = {
                    Text("Select Goal App", style = MaterialTheme.typography.headlineSmall, color = colors.text)
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        MonkSearchField(
                            value = goalAppSearch,
                            onValueChange = { goalAppSearch = it },
                            placeholder = "Search apps..."
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selectedGoalPackage == null) colors.emberDim else colors.cardAlt)
                                        .border(1.dp, if (selectedGoalPackage == null) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedGoalPackage = null
                                            showGoalPicker = false
                                        }
                                        .padding(11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "None (No Goal App Required)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selectedGoalPackage == null) colors.ember else colors.text
                                    )
                                }
                            }

                            items(filteredGoalApps, key = { "goal_${it.packageName}" }) { item ->
                                val isSelected = selectedGoalPackage == item.packageName
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) colors.emberDim else colors.cardAlt)
                                        .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedGoalPackage = item.packageName
                                            showGoalPicker = false
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconImage(packageName = item.packageName, size = 28)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = item.appName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) colors.ember else colors.text
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showGoalPicker = false }) {
                        Text("Close", color = colors.ember)
                    }
                }
            )
        }

        ModalBottomSheet(
            onDismissRequest = { editingTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
            contentColor = colors.text,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(packageName = target.packageName, size = 40)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.text
                        )
                        val existing = appLimits.find { it.packageName == target.packageName }
                        if (activeStrictSession != null && existing != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = colors.ember,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Strict Mode: limits can only be tightened",
                                    color = colors.ember,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            Text(
                                text = "Configure daily time, launches, cooldown, or goal",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.line)

                // Daily Screen Time
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Screen Time", style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Text(
                            text = when {
                                isAlwaysBlocked -> "Blocked"
                                minutesLimit.toInt() == 0 -> "No Time Cap"
                                else -> "${minutesLimit.toInt()} min"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isAlwaysBlocked) colors.danger else colors.ember
                        )
                    }

                    val minutePresets = listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h", 0 to "Block")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        minutePresets.forEach { (mins, label) ->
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
                                    .padding(vertical = 8.dp),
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

                HorizontalDivider(color = colors.line)

                // Daily Launches
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Daily Launches", style = MaterialTheme.typography.titleSmall, color = colors.text)
                        Text(
                            text = if (launchLimit.toInt() == 0) "Unlimited" else "${launchLimit.toInt()} opens",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (launchLimit.toInt() > 0) colors.ember else colors.muted
                        )
                    }
                    Slider(
                        value = launchLimit,
                        onValueChange = { launchLimit = it },
                        valueRange = 0f..30f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.ember,
                            activeTrackColor = colors.ember,
                            inactiveTrackColor = colors.cardAlt
                        )
                    )
                }

                HorizontalDivider(color = colors.line)

                // Session Allowance & Cooldown
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Continuous Session & Cooldown", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    val sessionPresets = listOf(0 to "Off", 5 to "5m", 10 to "10m", 15 to "15m", 20 to "20m", 30 to "30m")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sessionPresets.forEach { (mins, label) ->
                            val isSelected = sessionAllowance.toInt() == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.ember else colors.cardAlt)
                                    .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                    .clickable { sessionAllowance = mins.toFloat() }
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

                    if (sessionAllowance.toInt() > 0) {
                        Text(
                            text = "Cooldown: ${cooldownDuration.toInt()}m break required after ${sessionAllowance.toInt()}m continuous use",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        val cooldownPresets = listOf(5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "60m")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            cooldownPresets.forEach { (mins, label) ->
                                val isSelected = cooldownDuration.toInt() == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) colors.ember else colors.cardAlt)
                                        .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                        .clickable { cooldownDuration = mins.toFloat() }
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
                    }
                }

                HorizontalDivider(color = colors.line)

                // Prerequisite Goal App
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Prerequisite Goal App", style = MaterialTheme.typography.titleSmall, color = colors.text)
                    val goalAppLabel = remember(selectedGoalPackage, installedApps) {
                        if (selectedGoalPackage == null) "None (No Goal App)"
                        else installedApps.find { it.packageName == selectedGoalPackage }?.appName ?: selectedGoalPackage
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.cardAlt)
                            .border(1.dp, if (selectedGoalPackage != null) colors.ember else colors.line, RoundedCornerShape(12.dp))
                            .clickable { showGoalPicker = true }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            if (selectedGoalPackage != null) {
                                AppIconImage(packageName = selectedGoalPackage!!, size = 26)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = goalAppLabel ?: "None",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedGoalPackage != null) colors.ember else colors.text
                            )
                        }
                        Text(
                            text = if (selectedGoalPackage == null) "Select" else "Change",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ember
                        )
                    }

                    if (selectedGoalPackage != null) {
                        Text(
                            text = "Spend ${goalDuration.toInt()}m in $goalAppLabel before unlocking ${target.appName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        val goalPresets = listOf(5 to "5m", 10 to "10m", 15 to "15m", 20 to "20m", 30 to "30m", 45 to "45m")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            goalPresets.forEach { (mins, label) ->
                                val isSelected = goalDuration.toInt() == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) colors.ember else colors.cardAlt)
                                        .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                                        .clickable { goalDuration = mins.toFloat() }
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
                    }
                }

                // Sheet Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { editingTarget = null },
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
                                val existing = appLimits.find { it.packageName == target.packageName }
                                val mins = if (isAlwaysBlocked) 0 else minutesLimit.toInt()
                                val launches = launchLimit.toInt()
                                val sessionMins = sessionAllowance.toInt()
                                val cooldownMins = if (sessionMins > 0) maxOf(cooldownDuration.toInt(), 5) else 0
                                val goalPkg = selectedGoalPackage?.takeIf { it.isNotBlank() }
                                val goalMins = if (goalPkg != null) maxOf(goalDuration.toInt(), 5) else 0

                                val goalValidation = GoalDependencyValidator.validateGoalConfig(
                                    targetPackage = target.packageName,
                                    goalPackage = goalPkg,
                                    goalDurationMinutes = goalMins,
                                    existingLimits = appLimits
                                )
                                if (goalValidation is GoalValidationResult.Invalid) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, goalValidation.reason, Toast.LENGTH_LONG).show()
                                    }
                                    return@launch
                                }

                                val initialUsageMs = existing?.currentDayUsageMs
                                    ?: com.stayfocused.app.tracker.UsageStatsTracker(context).queryPackageUsageToday(target.packageName)

                                val entityToSave = AppLimitEntity(
                                    packageName = target.packageName,
                                    appName = target.appName,
                                    dailyTimeLimitMinutes = mins,
                                    dailyLaunchLimit = launches,
                                    isBlocked = isAlwaysBlocked,
                                    currentDayUsageMs = initialUsageMs,
                                    currentDayLaunches = existing?.currentDayLaunches ?: 0,
                                    lastResetTimestamp = existing?.lastResetTimestamp ?: System.currentTimeMillis(),
                                    sessionAllowanceMinutes = sessionMins,
                                    cooldownDurationMinutes = cooldownMins,
                                    cooldownStartElapsedRealtime = existing?.cooldownStartElapsedRealtime ?: 0L,
                                    cooldownActiveUntilWallMs = existing?.cooldownActiveUntilWallMs ?: 0L,
                                    cooldownBootCount = existing?.cooldownBootCount ?: -1,
                                    goalPackageName = goalPkg,
                                    goalDurationMinutes = goalMins
                                )

                                val activeStrict = database.strictSessionDao().getActiveStrictSessionSync()
                                if (activeStrict != null && activeStrict.isActive && existing != null) {
                                    val ratchetResult = GoalDependencyValidator.validateStrictModeRatchet(existing, entityToSave)
                                    if (ratchetResult is RatchetValidationResult.Violation) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, ratchetResult.reason, Toast.LENGTH_LONG).show()
                                        }
                                        return@launch
                                    }
                                }

                                database.appLimitDao().upsertAppLimit(entityToSave)
                                withContext(Dispatchers.Main) {
                                    editingTarget = null
                                    val msg = if (isAlwaysBlocked)
                                        "Blocked ${target.appName}"
                                    else if (mins > 0)
                                        "Saved ${mins}m daily limit for ${target.appName}"
                                    else
                                        "Saved limits for ${target.appName}"
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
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
}

@Composable
fun AppLimitItemCard(
    entity: AppLimitEntity,
    onToggleBlocked: (Boolean) -> Unit,
    onEditLimits: () -> Unit,
    onTestLaunch: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MonkTheme.colors
    val isLimitExceeded = entity.isBlocked ||
        (entity.dailyTimeLimitMinutes > 0 && entity.currentDayUsageMs >= entity.dailyTimeLimitMinutes * 60_000L) ||
        (entity.dailyLaunchLimit > 0 && entity.currentDayLaunches >= entity.dailyLaunchLimit)

    MonkSurfaceCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(packageName = entity.packageName, size = 40)
            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.appName.ifBlank { entity.packageName },
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val usedMin = entity.currentDayUsageMs / (60 * 1000L)
                val limitText = when {
                    entity.isBlocked -> "Blocked"
                    entity.dailyTimeLimitMinutes > 0 -> "${usedMin}m / ${entity.dailyTimeLimitMinutes}m today"
                    entity.dailyLaunchLimit > 0 -> "${entity.currentDayLaunches} / ${entity.dailyLaunchLimit} opens today"
                    else -> "Active rules"
                }
                Text(
                    text = limitText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (isLimitExceeded) colors.danger else colors.ember,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (entity.sessionAllowanceMinutes > 0) {
                    Text(
                        text = "Session ${entity.sessionAllowanceMinutes}m · Cooldown ${entity.cooldownDurationMinutes}m",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.muted, fontSize = 11.sp)
                    )
                }
                if (!entity.goalPackageName.isNullOrBlank() && entity.goalDurationMinutes > 0) {
                    Text(
                        text = "Goal prerequisite: ${entity.goalDurationMinutes}m required",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.muted, fontSize = 11.sp)
                    )
                }
            }

            Switch(
                checked = entity.isBlocked,
                onCheckedChange = onToggleBlocked,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.ember,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.cardAlt
                )
            )
        }

        if (entity.dailyTimeLimitMinutes > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            val limitMs = entity.dailyTimeLimitMinutes * 60 * 1000L
            val fraction = (entity.currentDayUsageMs.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.cardAlt)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = fraction)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (entity.currentDayUsageMs >= limitMs) colors.danger else colors.ember)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Opens: ${entity.currentDayLaunches}${if (entity.dailyLaunchLimit > 0) "/${entity.dailyLaunchLimit}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onTestLaunch,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.muted)
                ) {
                    Text("Test", fontSize = 12.sp)
                }
                TextButton(
                    onClick = onEditLimits,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.ember)
                ) {
                    Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.muted)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove limit",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun InstalledAppRow(
    appItem: InstalledAppItem,
    existingLimit: AppLimitEntity?,
    onConfigure: () -> Unit
) {
    val colors = MonkTheme.colors
    MonkSurfaceCard(
        cornerRadius = 14.dp,
        contentPadding = 12.dp,
        onClick = onConfigure
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AppIconImage(packageName = appItem.packageName, size = 36)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = appItem.appName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = colors.text
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (existingLimit != null) {
                            when {
                                existingLimit.isBlocked -> "Blocked"
                                existingLimit.dailyTimeLimitMinutes > 0 -> "${existingLimit.dailyTimeLimitMinutes}m daily limit"
                                existingLimit.dailyLaunchLimit > 0 -> "${existingLimit.dailyLaunchLimit} daily opens"
                                else -> "Configured"
                            }
                        } else {
                            "No limit set"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (existingLimit != null) colors.ember else colors.muted
                    )
                }
            }

            OutlinedButton(
                onClick = onConfigure,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, if (existingLimit != null) colors.ember else colors.line),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (existingLimit != null) colors.ember else colors.text)
            ) {
                Text(if (existingLimit != null) "Edit" else "Set", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PresetButton(
    text: String,
    isConfigured: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MonkTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (isConfigured) colors.emberDim else colors.card)
            .border(1.dp, if (isConfigured) colors.ember else colors.line, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isConfigured) colors.ember else colors.text,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun ShortFormRuleRow(
    rule: ShortFormRuleEntity,
    isLockedInStrict: Boolean,
    onToggleBlocked: (Boolean) -> Unit,
    onUpdateScrollLimit: (Int) -> Unit
) {
    val colors = MonkTheme.colors
    MonkSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = rule.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text
                    )
                    if (isLockedInStrict) {
                        Spacer(modifier = Modifier.width(8.dp))
                        MonkStatusPill(
                            text = "Locked",
                            accentColor = colors.muted,
                            containerColor = colors.cardAlt
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (rule.isBlocked) {
                        if (rule.dailyScrollLimit == 0) {
                            "Blocked on open · Blocked ${rule.currentDayScrolls} times today"
                        } else {
                            "${rule.currentDayScrolls}/${rule.dailyScrollLimit} scrolls used today"
                        }
                    } else {
                        "Unrestricted"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (rule.isBlocked) colors.ember else colors.muted
                )
            }

            Switch(
                checked = rule.isBlocked,
                onCheckedChange = { onToggleBlocked(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.ember,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.cardAlt
                )
            )
        }

        if (rule.isBlocked) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = colors.line, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Daily Allowance",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val limits = listOf(0 to "Instant", 5 to "5", 10 to "10", 20 to "20")
                limits.forEach { (limitValue, label) ->
                    val isSelected = rule.dailyScrollLimit == limitValue
                    val isLockedOption = isLockedInStrict && limitValue > rule.dailyScrollLimit
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) colors.emberDim else colors.cardAlt)
                            .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(10.dp))
                            .clickable { onUpdateScrollLimit(limitValue) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) colors.ember else if (isLockedOption) colors.muted.copy(alpha = 0.4f) else colors.muted
                        )
                    }
                }
            }
        }
    }
}
