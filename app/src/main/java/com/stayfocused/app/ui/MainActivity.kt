package com.stayfocused.app.ui

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.strict.FailsafeManager
import com.stayfocused.app.ui.screens.AppLimitsScreen
import com.stayfocused.app.ui.screens.DashboardScreen
import com.stayfocused.app.ui.screens.NotificationVaultScreen
import com.stayfocused.app.ui.screens.PomodoroSoundscapeScreen
import com.stayfocused.app.ui.screens.StrictLockScreen
import com.stayfocused.app.ui.screens.WebBlockerScreen
import com.stayfocused.app.ui.theme.MonkModeTheme
import com.stayfocused.app.ui.theme.MonkTheme
import com.stayfocused.app.vpn.DnsVpnService
import com.stayfocused.app.worker.WatchdogWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NavTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Home", Icons.Filled.Home, Icons.Outlined.Home),
    POMODORO("Focus", Icons.Filled.Timer, Icons.Outlined.Timer),
    APP_LIMITS("Apps", Icons.Filled.Apps, Icons.Outlined.Apps),
    WEB_BLOCKER("Web", Icons.Filled.Public, Icons.Outlined.Public),
    VAULT("Vault", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    STRICT("Strict", Icons.Filled.Lock, Icons.Outlined.Lock)
}

class MainActivity : ComponentActivity() {

    private lateinit var database: StayFocusedDatabase
    private lateinit var failsafeManager: FailsafeManager

    private var vpnStatusState = mutableStateOf(false)

    private val vpnPrepareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startDnsVpnService()
        } else {
            Toast.makeText(this, "VPN permission required for website filtering", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        database = StayFocusedDatabase.getInstance(applicationContext)
        failsafeManager = FailsafeManager(
            recoveryCodeDao = database.recoveryCodeDao(),
            strictSessionDao = database.strictSessionDao(),
            failsafeLogDao = database.failsafeLogDao()
        )

        // Ensure 15-minute periodic background watchdog is scheduled
        WatchdogWorker.enqueuePeriodicWatchdog(applicationContext)
        com.stayfocused.app.worker.WeeklyReflectionScheduler.scheduleWeeklyReflection(applicationContext)

        // Ensure persistent Focus Shield Foreground Service is active to survive task removal from Recents
        com.stayfocused.app.service.FocusShieldService.start(applicationContext)

        // Pre-seed default profiles if database is empty
        lifecycleScope.launch(Dispatchers.IO) {
            val profileDao = database.focusProfileDao()
            if (profileDao.getAllProfilesSync().isEmpty()) {
                profileDao.upsertProfile(
                    com.stayfocused.app.data.local.entities.FocusProfileEntity(
                        name = "Deep Work",
                        isActive = true,
                        isStrictMode = true,
                        activeDaysMask = 127
                    )
                )
                profileDao.upsertProfile(
                    com.stayfocused.app.data.local.entities.FocusProfileEntity(
                        name = "Personal",
                        isActive = false,
                        isStrictMode = false,
                        activeDaysMask = 127
                    )
                )
            }
            val ruleDao = database.shortFormRuleDao()
            if (ruleDao.getAllRules().isEmpty()) {
                ruleDao.insertDefaultRules(StayFocusedDatabase.DEFAULT_SHORT_FORM_RULES)
            }
        }

        setContent {
            MonkModeTheme {
                val colors = MonkTheme.colors
                SideEffect {
                    @Suppress("DEPRECATION")
                    window.statusBarColor = colors.canvas.toArgb()
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = colors.panel.toArgb()
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !colors.isDark
                        isAppearanceLightNavigationBars = !colors.isDark
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainNavigationHost(
                        database = database,
                        failsafeManager = failsafeManager,
                        isVpnRunning = vpnStatusState.value,
                        onToggleVpn = { toggleVpn() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vpnStatusState.value = DnsVpnService.isVpnRunning
    }

    private fun toggleVpn() {
        if (DnsVpnService.isVpnRunning) {
            lifecycleScope.launch(Dispatchers.IO) {
                val activeStrictSession = database.strictSessionDao().getActiveStrictSessionSync()
                if (activeStrictSession != null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@MainActivity,
                            "Cannot disable Web Blocker while Strict Mode is active.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    val stopIntent = Intent(this@MainActivity, DnsVpnService::class.java).apply {
                        action = DnsVpnService.ACTION_STOP
                    }
                    startService(stopIntent)
                    vpnStatusState.value = false
                    Toast.makeText(this@MainActivity, "Website Blocker Stopped", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            val vpnIntent = VpnService.prepare(this)
            if (vpnIntent != null) {
                vpnPrepareLauncher.launch(vpnIntent)
            } else {
                startDnsVpnService()
            }
        }
    }

    private fun startDnsVpnService() {
        val startIntent = Intent(this, DnsVpnService::class.java).apply {
            action = DnsVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(this, startIntent)
        vpnStatusState.value = true
        Toast.makeText(this, "Website blocker active", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun MainNavigationHost(
    database: StayFocusedDatabase,
    failsafeManager: FailsafeManager,
    isVpnRunning: Boolean,
    onToggleVpn: () -> Unit
) {
    val colors = MonkTheme.colors
    var selectedTab by rememberSaveable { mutableStateOf(NavTab.DASHBOARD) }
    val unviewedCount by database.suppressedNotificationDao().getUnviewedCount().collectAsState(initial = 0)

    Scaffold(
        bottomBar = {
            Column {
                HorizontalDivider(color = colors.line, thickness = 1.dp)
                NavigationBar(
                    containerColor = colors.panel,
                    contentColor = colors.muted,
                    tonalElevation = 0.dp
                ) {
                    NavTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val iconVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { selectedTab = tab },
                            icon = {
                                if (tab == NavTab.VAULT && unviewedCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = colors.ember,
                                                contentColor = colors.onAccent
                                            ) {
                                                Text(
                                                    text = if (unviewedCount > 99) "99+" else "$unviewedCount",
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(iconVector, contentDescription = tab.title)
                                    }
                                } else {
                                    Icon(iconVector, contentDescription = tab.title)
                                }
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.ember,
                                selectedTextColor = colors.ember,
                                indicatorColor = colors.emberDim,
                                unselectedIconColor = colors.muted,
                                unselectedTextColor = colors.muted
                            )
                        )
                    }
                }
            }
        },
        containerColor = colors.canvas
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 160),
                label = "mainTabTransition"
            ) { tab ->
                when (tab) {
                    NavTab.DASHBOARD -> DashboardScreen(
                        database = database,
                        onNavigateToFocus = { selectedTab = NavTab.POMODORO }
                    )
                    NavTab.POMODORO -> PomodoroSoundscapeScreen(database = database)
                    NavTab.APP_LIMITS -> AppLimitsScreen(database = database)
                    NavTab.WEB_BLOCKER -> WebBlockerScreen(
                        database = database,
                        isVpnRunning = isVpnRunning,
                        onToggleVpn = onToggleVpn
                    )
                    NavTab.VAULT -> NotificationVaultScreen(database = database)
                    NavTab.STRICT -> StrictLockScreen(
                        database = database,
                        failsafeManager = failsafeManager
                    )
                }
            }
        }
    }
}
