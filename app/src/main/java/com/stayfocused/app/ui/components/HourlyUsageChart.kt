package com.stayfocused.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.data.local.entities.HourlyAppTelemetryEntity
import com.stayfocused.app.data.local.entities.HourlyDeviceTelemetryEntity
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.ceil

enum class ChartMetricMode {
    SCREEN_TIME,
    PICKUPS
}

/**
 * Full-day 24-hour bar chart fitting all 24 hours on screen at once (no horizontal scrolling),
 * with Y-axis scale lines, tap-and-scrub hour selection, and per-hour app breakdown.
 */
@Composable
fun HourlyUsageChart(
    deviceTelemetry: List<HourlyDeviceTelemetryEntity>,
    appTelemetry: List<HourlyAppTelemetryEntity>,
    modifier: Modifier = Modifier,
    initialSelectedHour: Int = ZonedDateTime.now().hour
) {
    val colors = MonkTheme.colors
    var selectedMetric by remember { mutableStateOf(ChartMetricMode.SCREEN_TIME) }
    var selectedHour by remember { mutableIntStateOf(initialSelectedHour.coerceIn(0, 23)) }

    val context = LocalContext.current
    val pm = remember(context) { context.packageManager }

    val deviceByHour = remember(deviceTelemetry) {
        (0..23).associateWith { hour ->
            deviceTelemetry.find { it.hourOfDay == hour }
        }
    }

    val appUsageByHour = remember(appTelemetry) {
        (0..23).associateWith { h ->
            appTelemetry.filter { it.hourOfDay == h }.sumOf { it.foregroundMs }
        }
    }

    val screenMinsByHour = remember(deviceByHour, appUsageByHour) {
        (0..23).map { hour ->
            val deviceMs = deviceByHour[hour]?.totalScreenTimeMs ?: 0L
            val appMs = appUsageByHour[hour] ?: 0L
            (maxOf(deviceMs, appMs) / 60_000L).toInt().coerceAtMost(60)
        }
    }

    val pickupsByHour = remember(deviceByHour) {
        (0..23).map { hour -> deviceByHour[hour]?.pickupCount ?: 0 }
    }

    // Nice rounded ceiling for Y-axis readability
    val yAxisMaxTime = remember(screenMinsByHour) {
        val rawMax = screenMinsByHour.maxOrNull() ?: 0
        when {
            rawMax <= 15 -> 15
            rawMax <= 30 -> 30
            rawMax <= 45 -> 45
            else -> 60
        }
    }

    val yAxisMaxPickups = remember(pickupsByHour) {
        val rawMax = pickupsByHour.maxOrNull() ?: 0
        when {
            rawMax <= 4 -> 4
            rawMax <= 10 -> 10
            rawMax <= 20 -> 20
            else -> (ceil(rawMax / 10.0).toInt() * 10)
        }
    }

    val yAxisMax = if (selectedMetric == ChartMetricMode.SCREEN_TIME) yAxisMaxTime else yAxisMaxPickups
    val yAxisMid = yAxisMax / 2
    val activeAccent = if (selectedMetric == ChartMetricMode.SCREEN_TIME) colors.ember else colors.sage
    val activeAccentDim = if (selectedMetric == ChartMetricMode.SCREEN_TIME) colors.emberDim else colors.sageDim

    val totalDayPickups = remember(pickupsByHour) { pickupsByHour.sum() }
    val peakHour = remember(screenMinsByHour, pickupsByHour, selectedMetric) {
        val values = if (selectedMetric == ChartMetricMode.SCREEN_TIME) screenMinsByHour else pickupsByHour
        val maxVal = values.maxOrNull() ?: 0
        if (maxVal > 0) values.indexOfFirst { it == maxVal } else -1
    }

    MonkSurfaceCard(modifier = modifier) {
        Column(modifier = Modifier.animateContentSize()) {
            // Header Row with Metric Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "24-Hour Activity",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.text
                    )
                    val subtitleText = if (selectedMetric == ChartMetricMode.SCREEN_TIME) {
                        if (peakHour >= 0) {
                            String.format(
                                Locale.getDefault(),
                                "Peak %02d:00 (%dm) · Tap or drag to inspect",
                                peakHour,
                                screenMinsByHour[peakHour]
                            )
                        } else {
                            "Screen time across all 24 hours"
                        }
                    } else {
                        val pickupWord = if (totalDayPickups == 1) "pickup" else "pickups"
                        "$totalDayPickups $pickupWord today · Tap or drag to inspect"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardAlt)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .padding(3.dp)
                ) {
                    val isTime = selectedMetric == ChartMetricMode.SCREEN_TIME
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isTime) colors.card else Color.Transparent)
                            .clickable { selectedMetric = ChartMetricMode.SCREEN_TIME }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Time",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isTime) colors.ember else colors.muted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (!isTime) colors.card else Color.Transparent)
                            .clickable { selectedMetric = ChartMetricMode.PICKUPS }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Pickups",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!isTime) colors.sage else colors.muted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Full 24-Hour Chart (all 24 bars visible at once + Y-axis labels + touch scrub)
            val chartHeight = 132.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                // Interactive 24-bar canvas + bars area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(chartHeight)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                val hour = ((offset.x / widthPx) * 24f).toInt().coerceIn(0, 23)
                                selectedHour = hour
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                                val hour = ((change.position.x / widthPx) * 24f).toInt().coerceIn(0, 23)
                                selectedHour = hour
                            }
                        }
                ) {
                    // Subtle dashed horizontal gridlines + 6-hour vertical guide lines
                    val gridColor = colors.line
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        // Top (max), Mid (50%), Bottom (0)
                        drawLine(
                            color = gridColor.copy(alpha = 0.7f),
                            start = Offset(0f, 1f),
                            end = Offset(size.width, 1f),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                        drawLine(
                            color = gridColor.copy(alpha = 0.7f),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, size.height - 1f),
                            end = Offset(size.width, size.height - 1f),
                            strokeWidth = 1.dp.toPx()
                        )
                        // Subtle vertical quarter-day markers at 06, 12, 18
                        listOf(6, 12, 18).forEach { markHour ->
                            val x = size.width * (markHour / 24f)
                            drawLine(
                                color = gridColor.copy(alpha = 0.45f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dash
                            )
                        }
                    }

                    // All 24 bars evenly distributed
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 1.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        for (hour in 0..23) {
                            val value = if (selectedMetric == ChartMetricMode.SCREEN_TIME) {
                                screenMinsByHour[hour]
                            } else {
                                pickupsByHour[hour]
                            }
                            val hasData = value > 0
                            val targetFraction = if (hasData) {
                                (value.toFloat() / yAxisMax.toFloat()).coerceIn(0.06f, 1f)
                            } else {
                                0f
                            }
                            val animatedFraction by animateFloatAsState(
                                targetValue = targetFraction,
                                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                                label = "barHeight_$hour"
                            )

                            val isSelected = hour == selectedHour

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (isSelected) activeAccentDim else Color.Transparent),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (hasData) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(animatedFraction)
                                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                            .background(
                                                if (isSelected) activeAccent else activeAccent.copy(alpha = 0.55f)
                                            )
                                    )
                                } else if (isSelected) {
                                    // Subtle bottom marker so selected empty hour is clearly visible
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(activeAccent.copy(alpha = 0.45f))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right-aligned Y-Axis Scale Labels
                Column(
                    modifier = Modifier
                        .height(chartHeight)
                        .width(30.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    val unit = if (selectedMetric == ChartMetricMode.SCREEN_TIME) "m" else ""
                    Text(
                        text = "$yAxisMax$unit",
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "$yAxisMid$unit",
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "0$unit",
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // X-Axis Time Landmarks aligned with the 24-bar area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 38.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("12a", "6a", "12p", "6p", "11p").forEach { label ->
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        color = colors.muted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.line.copy(alpha = 0.7f), thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(10.dp))

            // Selected Hour Inspector with Previous/Next Hour Steppers
            val activeDevice = deviceByHour[selectedHour]
            val activeAppsThisHour = appTelemetry
                .filter { it.hourOfDay == selectedHour && it.foregroundMs > 0 }
                .sortedByDescending { it.foregroundMs }

            val totalHourMins = screenMinsByHour[selectedHour]
            val totalPickups = activeDevice?.pickupCount ?: 0
            val totalShortsBlocked = activeAppsThisHour.sumOf { it.shortsBlockedCount }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { selectedHour = (selectedHour - 1 + 24) % 24 },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.cardAlt)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous hour",
                            tint = colors.text,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = String.format(Locale.getDefault(), "%02d:00 – %02d:59", selectedHour, selectedHour),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.text
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { selectedHour = (selectedHour + 1) % 24 },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.cardAlt)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next hour",
                            tint = colors.text,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${totalHourMins}m",
                        color = colors.ember,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Text("·", color = colors.muted, fontSize = 12.sp)
                    val pickupLabel = if (totalPickups == 1) "1 pickup" else "$totalPickups pickups"
                    Text(
                        text = pickupLabel,
                        color = colors.sage,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    if (totalShortsBlocked > 0) {
                        Text("·", color = colors.muted, fontSize = 12.sp)
                        Text(
                            text = "$totalShortsBlocked shorts",
                            color = colors.danger,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (activeAppsThisHour.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.cardAlt)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No app activity recorded during this hour.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    activeAppsThisHour.take(5).forEach { appItem ->
                        val mins = appItem.foregroundMs / 60_000L
                        val secs = (appItem.foregroundMs % 60_000L) / 1000L
                        val displayTime = if (mins > 0) "${mins}m ${secs}s" else "${secs}s"

                        val appLabel = remember(appItem.packageName) {
                            try {
                                val appInfo = pm.getApplicationInfo(appItem.packageName, 0)
                                pm.getApplicationLabel(appInfo).toString()
                            } catch (_: Exception) {
                                val lastSegment = appItem.packageName.substringAfterLast('.')
                                if (lastSegment.equals("android", ignoreCase = true) && appItem.packageName.contains('.')) {
                                    val parts = appItem.packageName.split('.')
                                    if (parts.size >= 2) parts[parts.size - 2].replaceFirstChar { it.uppercase() }
                                    else lastSegment.replaceFirstChar { it.uppercase() }
                                } else {
                                    lastSegment.replaceFirstChar { it.uppercase() }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardAlt)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                AppIconImage(packageName = appItem.packageName, size = 24)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = appLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.text
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (appItem.shortsBlockedCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .background(colors.dangerDim, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "${appItem.shortsBlockedCount} blocked",
                                            fontSize = 9.sp,
                                            color = colors.danger,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Text(
                                text = displayTime,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.ember,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
