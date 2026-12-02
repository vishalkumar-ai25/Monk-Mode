package com.stayfocused.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.ui.ProgressTier
import com.stayfocused.app.ui.UsageDialHelper
import com.stayfocused.app.ui.theme.MonkTheme

@Composable
fun DailyUsageDial(
    usedMinutes: Int,
    targetMinutes: Int,
    modifier: Modifier = Modifier,
    size: Dp = 184.dp,
    strokeWidth: Dp = 14.dp
) {
    val colors = MonkTheme.colors
    val progress = UsageDialHelper.calculateProgress(usedMinutes, targetMinutes)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "progressAnimation"
    )

    val tier = UsageDialHelper.getProgressTier(progress)
    val targetColor = when (tier) {
        ProgressTier.NORMAL -> colors.sage
        ProgressTier.WARNING -> colors.ember
        ProgressTier.CRITICAL -> colors.danger
    }

    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 350),
        label = "colorAnimation"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val canvasSize = size.toPx() - strokePx
            val topLeftOffset = strokePx / 2f

            // Track ring
            drawArc(
                color = colors.cardAlt,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(topLeftOffset, topLeftOffset),
                size = Size(canvasSize, canvasSize),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Progress arc
            if (animatedProgress > 0f) {
                drawArc(
                    color = animatedColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(topLeftOffset, topLeftOffset),
                    size = Size(canvasSize, canvasSize),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = UsageDialHelper.formatDuration(usedMinutes),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.text,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "of ${UsageDialHelper.formatDuration(targetMinutes)}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.muted,
                    fontSize = 12.sp
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${(progress * 100).toInt()}% of budget",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = animatedColor,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}
