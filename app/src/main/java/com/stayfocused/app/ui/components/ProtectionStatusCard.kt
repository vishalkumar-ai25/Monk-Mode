package com.stayfocused.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.domain.model.ProtectionCheckResult
import com.stayfocused.app.domain.model.ProtectionCheckStatus
import com.stayfocused.app.domain.model.ProtectionCheckType
import com.stayfocused.app.domain.model.ProtectionOverallStatus
import com.stayfocused.app.domain.model.ProtectionStatusSnapshot
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme

/**
 * Displays the health of core enforcement subsystems with an aggregate status pill
 * and one-tap fix actions for any degraded or failing checks.
 */
@Composable
fun ProtectionStatusCard(
    snapshot: ProtectionStatusSnapshot,
    onFixCheck: (ProtectionCheckType) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val overallStatus = snapshot.overallStatus

    val (badgeText, badgeColor, badgeBg, descriptionText) = when (overallStatus) {
        ProtectionOverallStatus.GREEN -> Quadruple(
            "All systems armed",
            colors.sage,
            colors.sageDim,
            "All background enforcement shields are actively protecting your focus."
        )
        ProtectionOverallStatus.AMBER -> Quadruple(
            "Needs attention",
            colors.ember,
            colors.emberDim,
            "Protection is active, but reliability may be reduced by system settings."
        )
        ProtectionOverallStatus.RED -> Quadruple(
            "Shields down",
            colors.danger,
            colors.dangerDim,
            "One or more core shields are inactive. Focus rules cannot be fully enforced."
        )
    }

    MonkSurfaceCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Protection Health",
                style = MaterialTheme.typography.titleMedium,
                color = colors.text
            )
            MonkStatusPill(
                text = badgeText,
                accentColor = badgeColor,
                containerColor = badgeBg
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = descriptionText,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted
        )

        Spacer(modifier = Modifier.height(14.dp))

        snapshot.checks.forEachIndexed { index, check ->
            ProtectionCheckRow(
                check = check,
                onFix = { onFixCheck(check.type) }
            )
            if (index < snapshot.checks.lastIndex) {
                HorizontalDivider(
                    color = colors.line.copy(alpha = 0.6f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun ProtectionCheckRow(
    check: ProtectionCheckResult,
    onFix: () -> Unit
) {
    val colors = MonkTheme.colors
    val (statusIcon, color, bg) = when (check.status) {
        ProtectionCheckStatus.PASS -> Triple(Icons.Default.Check, colors.sage, colors.sageDim)
        ProtectionCheckStatus.WARN -> Triple(Icons.Default.PriorityHigh, colors.ember, colors.emberDim)
        ProtectionCheckStatus.FAIL -> Triple(Icons.Default.Close, colors.danger, colors.dangerDim)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(color = bg, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = check.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = colors.text
                )
            )
            Text(
                text = check.summary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }

        if (check.status != ProtectionCheckStatus.PASS && check.actionLabel != null) {
            Spacer(modifier = Modifier.width(8.dp))
            val btnBg = if (check.status == ProtectionCheckStatus.FAIL) colors.danger else colors.ember

            Button(
                onClick = onFix,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = btnBg,
                    contentColor = colors.onAccent
                )
            ) {
                Text(
                    text = check.actionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
