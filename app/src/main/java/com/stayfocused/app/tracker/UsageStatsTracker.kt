package com.stayfocused.app.tracker

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.room.withTransaction
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.data.local.dao.AppLimitDao
import com.stayfocused.app.domain.ReconstructedTelemetry
import com.stayfocused.app.domain.UsageEventsReconstructor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * High-performance tracker wrapping Android's UsageStatsManager.
 * Aggregates cumulative foreground app usage from midnight (00:00:00) to now
 * and maintains package launch counts in Room.
 */
class UsageStatsTracker(
    private val context: Context,
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager,
    private val appOpsChecker: (Context) -> Boolean = { ctx ->
        checkUsageStatsPermission(ctx)
    },
    private val usageStatsProvider: ((startTime: Long, endTime: Long) -> Map<String, Long>)? = null,
    private val eventStreamProvider: ((startTime: Long, endTime: Long) -> Sequence<UsageEventRecord>)? = null
) {

    /**
     * Defensively verifies whether the app has been granted PACKAGE_USAGE_STATS permission via AppOps.
     */
    fun hasUsageStatsPermission(): Boolean {
        return appOpsChecker(context)
    }

    /**
     * Calculates the epoch millisecond representing today's start at 00:00:00 in the given ZoneId.
     */
    fun getStartOfToday(
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zoneId)
        return zdt.toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    /**
     * Queries cumulative foreground time in milliseconds for each package from [startTime] to [endTime].
     * Returns a map of lowercase package names to foreground duration in milliseconds.
     */
    fun queryForegroundUsage(
        startTime: Long = getStartOfToday(),
        endTime: Long = System.currentTimeMillis()
    ): Map<String, Long> {
        if (!hasUsageStatsPermission()) {
            return emptyMap()
        }

        if (usageStatsProvider != null) {
            return usageStatsProvider.invoke(startTime, endTime)
        }

        if (eventStreamProvider != null) {
            val events = eventStreamProvider.invoke(startTime, endTime)
            return processEventStream(events, startTime, endTime)
        }

        val manager = usageStatsManager ?: return emptyMap()

        // Tier 1: Canonical UsageEvents reconstruction (exact millisecond precision, respects midnight).
        // If Tier 1 executes successfully, return its result directly (even if 0 ms at midnight).
        try {
            val eventUsage = queryUsageFromEvents(manager, startTime, endTime)
            if (eventUsage != null) {
                return eventUsage
            }
        } catch (e: Exception) {
            android.util.Log.w("UsageStatsTracker", "Tier 1 queryUsageFromEvents failed; falling back to Tier 2", e)
        }

        // Tier 2: Pre-aggregated system totals (fallback only if Tier 1 queryEvents threw or failed)
        try {
            val aggregated = manager.queryAndAggregateUsageStats(startTime, endTime)
            val result = aggregated.mapNotNull { (pkg, stats) ->
                if (stats.totalTimeInForeground > 0L) {
                    pkg.lowercase() to stats.totalTimeInForeground
                } else null
            }.toMap()
            if (result.isNotEmpty()) {
                return result
            }
        } catch (e: Exception) {
            android.util.Log.w("UsageStatsTracker", "Tier 2 queryAndAggregateUsageStats failed; falling back to Tier 3", e)
        }

        // Tier 3: Fallback using INTERVAL_DAILY
        try {
            val statsList = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
            if (!statsList.isNullOrEmpty()) {
                val result = aggregateUsageStats(statsList)
                if (result.isNotEmpty()) return result
            }
        } catch (e: Exception) {
            android.util.Log.w("UsageStatsTracker", "Tier 3 INTERVAL_DAILY queryUsageStats failed; falling back to Tier 4", e)
        }

        // Tier 4: Fallback using finest available interval (INTERVAL_BEST)
        return try {
            val statsList = manager.queryUsageStats(UsageStatsManager.INTERVAL_BEST, startTime, endTime)
            if (!statsList.isNullOrEmpty()) aggregateUsageStats(statsList) else emptyMap()
        } catch (e: Exception) {
            android.util.Log.w("UsageStatsTracker", "Tier 4 INTERVAL_BEST queryUsageStats failed; returning empty map", e)
            emptyMap()
        }
    }

    /**
     * Reconstructs exact foreground app usage from Android's raw UsageEvents stream in a single pass
     * with zero object allocations in the hot event iteration loop.
     * Returns null if queryEvents failed or returned null (signaling fallback to Tier 2).
     */
    fun queryUsageFromEvents(
        manager: UsageStatsManager,
        windowStart: Long,
        windowEnd: Long
    ): Map<String, Long>? {
        val searchStart = maxOf(0L, windowStart - 12 * 3600 * 1000L)
        val usageEvents = try {
            manager.queryEvents(searchStart, windowEnd)
        } catch (e: Exception) {
            return null
        } ?: return null

        val processor = UsageEventProcessor(windowStart, windowEnd)
        val outEvent = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(outEvent)
            processor.processEvent(
                packageName = outEvent.packageName,
                eventType = outEvent.eventType,
                timestamp = outEvent.timeStamp
            )
        }

        return processor.finish()
    }

    /**
     * Processes a sequence of UsageEventRecords and aggregates exact foreground time
     * for each package strictly clamped to [windowStart, windowEnd].
     */
    fun processEventStream(
        events: Sequence<UsageEventRecord>,
        windowStart: Long,
        windowEnd: Long
    ): Map<String, Long> {
        val processor = UsageEventProcessor(windowStart, windowEnd)
        for (event in events) {
            processor.processEvent(
                packageName = event.packageName,
                eventType = event.eventType,
                timestamp = event.timestamp
            )
        }
        return processor.finish()
    }

    private fun aggregateUsageStats(statsList: List<android.app.usage.UsageStats>): Map<String, Long> {
        return statsList.filter { it.totalTimeInForeground > 0L }
            .groupBy { it.packageName.lowercase() }
            .mapValues { (_, list) -> list.maxOf { it.totalTimeInForeground } }
    }

    /**
     * Calculates the aggregate foreground screen time across all packages for the given window.
     */
    fun queryTotalDeviceScreenTimeMs(
        startTime: Long = getStartOfToday(),
        endTime: Long = System.currentTimeMillis()
    ): Long {
        return queryForegroundUsage(startTime, endTime).values.sum()
    }

    /**
     * Queries the top used applications ordered by foreground time descending.
     */
    fun queryTopUsedApps(
        limit: Int = 10,
        startTime: Long = getStartOfToday(),
        endTime: Long = System.currentTimeMillis()
    ): List<AppUsageInfo> {
        val usageMap = queryForegroundUsage(startTime, endTime)
        if (usageMap.isEmpty()) return emptyList()

        val pm = context.packageManager
        return usageMap.entries
            .asSequence()
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .take(limit)
            .map { (pkg, usageMs) ->
                val label = try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (e: Exception) {
                    pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                }
                AppUsageInfo(
                    packageName = pkg,
                    appName = label,
                    foregroundTimeMs = usageMs
                )
            }
            .toList()
    }

    /**
     * Queries today's foreground duration in milliseconds for a single package.
     */
    fun queryPackageUsageToday(
        packageName: String,
        startTime: Long = getStartOfToday(),
        endTime: Long = System.currentTimeMillis()
    ): Long {
        return queryForegroundUsage(startTime, endTime)[packageName.lowercase()] ?: 0L
    }

    /**
     * Synchronizes today's usage statistics into Room DB for all registered AppLimitEntity records.
     * Includes automatic 12:00 AM midnight reset catch-up if exact alarm was suppressed by OEM.
     */
    suspend fun syncUsageWithDatabase(appLimitDao: AppLimitDao) {
        if (!hasUsageStatsPermission()) return

        val startOfToday = getStartOfToday()
        val usageMap = queryForegroundUsage(startTime = startOfToday)
        val trackedLimits = appLimitDao.getAllAppLimitsSync()

        for (limit in trackedLimits) {
            val actualUsageMs = usageMap[limit.packageName.lowercase()] ?: 0L
            val isNewDay = limit.lastResetTimestamp < startOfToday

            if (isNewDay) {
                // Opportunistic 12:00 AM reset catchup
                appLimitDao.updateUsageLaunchesAndReset(
                    packageName = limit.packageName,
                    usageMs = actualUsageMs,
                    launches = 0,
                    resetTimestamp = System.currentTimeMillis()
                )
            } else {
                val reconciledUsageMs = maxOf(limit.currentDayUsageMs, actualUsageMs)
                if (reconciledUsageMs != limit.currentDayUsageMs) {
                    appLimitDao.updateUsageAndLaunches(
                        packageName = limit.packageName,
                        usageMs = reconciledUsageMs,
                        launches = limit.currentDayLaunches
                    )
                }
            }
        }
    }

    /**
     * Increments the launch count for the given package if it is tracked in Room DB.
     * Resets usage count to 0 ms on a new day to prevent jank, leaving full usage sync to background.
     */
    suspend fun recordAppLaunch(packageName: String, appLimitDao: AppLimitDao) {
        val existing = appLimitDao.getAppLimitSync(packageName) ?: return
        val startOfToday = getStartOfToday()
        val isNewDay = existing.lastResetTimestamp < startOfToday
        val updatedLaunches = if (isNewDay) 1 else existing.currentDayLaunches + 1

        if (isNewDay) {
            appLimitDao.updateUsageLaunchesAndReset(
                packageName = existing.packageName,
                usageMs = 0L,
                launches = updatedLaunches,
                resetTimestamp = System.currentTimeMillis()
            )
        } else {
            appLimitDao.updateUsageAndLaunches(
                packageName = existing.packageName,
                usageMs = existing.currentDayUsageMs,
                launches = updatedLaunches
            )
        }
    }

    /**
     * Reconstructs 24-hour hourly telemetry (app slices and device pickups) for the specified [epochDay].
     */
    fun reconstructHourlyTelemetry(
        zoneId: ZoneId = ZoneId.systemDefault(),
        epochDay: Long = LocalDate.now(zoneId).toEpochDay()
    ): ReconstructedTelemetry {
        if (!hasUsageStatsPermission()) {
            return ReconstructedTelemetry(emptyList(), emptyList())
        }
        val manager = usageStatsManager ?: return ReconstructedTelemetry(emptyList(), emptyList())

        val dayLocalDate = LocalDate.ofEpochDay(epochDay)
        val windowStart = dayLocalDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val windowEnd = dayLocalDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val queryEnd = minOf(windowEnd, System.currentTimeMillis())

        val isKeyguardSecure = try {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isKeyguardSecure ?: true
        } catch (_: Exception) { true }

        val searchStart = maxOf(0L, windowStart - 12 * 3600 * 1000L)
        val usageEvents = try {
            manager.queryEvents(searchStart, queryEnd)
        } catch (_: Exception) {
            null
        } ?: return ReconstructedTelemetry(emptyList(), emptyList())

        val eventSequence = sequence {
            val outEvent = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(outEvent)
                yield(
                    UsageEventRecord(
                        packageName = outEvent.packageName,
                        className = outEvent.className,
                        eventType = outEvent.eventType,
                        timestamp = outEvent.timeStamp
                    )
                )
            }
        }

        val reconstructor = UsageEventsReconstructor(zoneId = zoneId, isKeyguardSecure = isKeyguardSecure)
        return reconstructor.reconstruct(eventSequence, windowStart, queryEnd)
    }

    /**
     * Synchronizes reconstructed hourly telemetry into Room database for today (and optionally yesterday).
     */
    suspend fun syncHourlyTelemetry(
        database: StayFocusedDatabase,
        zoneId: ZoneId = ZoneId.systemDefault(),
        targetEpochDay: Long = LocalDate.now(zoneId).toEpochDay()
    ) {
        if (!hasUsageStatsPermission()) return

        val telemetry = reconstructHourlyTelemetry(zoneId = zoneId, epochDay = targetEpochDay)
        val dao = database.hourlyTelemetryDao()

        database.withTransaction {
            // 1. Upsert device-level metrics (pickups & screen time)
            for (deviceMetric in telemetry.deviceMetrics) {
                dao.upsertDeviceTelemetry(
                    epochDay = deviceMetric.epochDay,
                    hourOfDay = deviceMetric.hourOfDay,
                    pickupCount = deviceMetric.pickupCount,
                    totalScreenTimeMs = deviceMetric.totalScreenTimeMs
                )
            }

            // 2. Upsert app-level foreground times (preserving shortsBlockedCount via atomic SQL)
            for (appSlice in telemetry.appSlices) {
                dao.upsertAppForegroundUsage(
                    epochDay = appSlice.epochDay,
                    hourOfDay = appSlice.hourOfDay,
                    packageName = appSlice.packageName,
                    foregroundMs = appSlice.durationMs
                )
            }
        }
    }

    companion object {
        const val EVENT_ACTIVITY_RESUMED = 1
        const val EVENT_ACTIVITY_PAUSED = 2
        const val EVENT_SCREEN_NON_INTERACTIVE = 16
        const val EVENT_KEYGUARD_SHOWN = 17
        const val EVENT_DEVICE_SHUTDOWN = 26

        fun checkUsageStatsPermission(context: Context): Boolean {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}

/**
 * Zero-allocation event processor state machine.
 */
class UsageEventProcessor(
    private val windowStart: Long,
    private val windowEnd: Long
) {
    companion object {
        private const val MAX_SINGLE_SESSION_MS = 12 * 3600 * 1000L // 12 hours safety clamp
    }

    private val usageMap = mutableMapOf<String, Long>()
    private var currentActivePkg: String? = null
    private var sessionStart: Long = 0L
    private var activeActivityCount: Int = 0

    fun processEvent(
        packageName: String?,
        eventType: Int,
        timestamp: Long
    ) {
        if (windowEnd <= windowStart) return

        when (eventType) {
            UsageStatsTracker.EVENT_ACTIVITY_RESUMED -> {
                val newPkg = packageName?.takeIf { it.isNotBlank() } ?: return

                if (currentActivePkg != null) {
                    if (newPkg.equals(currentActivePkg, ignoreCase = true)) {
                        // Intra-package activity switch (Feed -> Video): increment count and keep session continuous
                        activeActivityCount++
                        return
                    }
                    // Different package came to foreground: close previous session
                    creditCurrentSession(timestamp)
                }

                currentActivePkg = newPkg
                sessionStart = timestamp
                activeActivityCount = 1
            }

            UsageStatsTracker.EVENT_ACTIVITY_PAUSED -> {
                val pausedPkg = packageName
                if (currentActivePkg != null && (pausedPkg == null || pausedPkg.equals(currentActivePkg, ignoreCase = true))) {
                    activeActivityCount--
                    if (activeActivityCount <= 0) {
                        creditCurrentSession(timestamp)
                    }
                }
            }

            UsageStatsTracker.EVENT_SCREEN_NON_INTERACTIVE,
            UsageStatsTracker.EVENT_KEYGUARD_SHOWN,
            UsageStatsTracker.EVENT_DEVICE_SHUTDOWN -> {
                if (currentActivePkg != null) {
                    creditCurrentSession(timestamp)
                }
            }
        }
    }

    fun finish(): Map<String, Long> {
        if (currentActivePkg != null && sessionStart > 0L) {
            creditCurrentSession(windowEnd)
        }
        return usageMap.filterValues { it > 0L }
    }

    private fun creditCurrentSession(sessionEnd: Long) {
        val pkg = currentActivePkg ?: return
        if (sessionStart <= 0L) return

        if (sessionEnd > sessionStart) {
            val cappedEnd = minOf(sessionEnd, sessionStart + MAX_SINGLE_SESSION_MS)
            val effectiveStart = maxOf(sessionStart, windowStart)
            val effectiveEnd = minOf(cappedEnd, windowEnd)

            if (effectiveEnd > effectiveStart) {
                val duration = effectiveEnd - effectiveStart
                val lowerPkg = pkg.lowercase()
                usageMap[lowerPkg] = (usageMap[lowerPkg] ?: 0L) + duration
            }
        }
        currentActivePkg = null
        sessionStart = 0L
        activeActivityCount = 0
    }
}

data class UsageEventRecord(
    val packageName: String?,
    val className: String? = null,
    val eventType: Int,
    val timestamp: Long
)

data class AppUsageInfo(
    val packageName: String,
    val appName: String,
    val foregroundTimeMs: Long
)

