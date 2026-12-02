package com.stayfocused.app.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.data.local.entities.FailsafeLogEntity
import com.stayfocused.app.domain.FailsafeLogFormatter
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme

/**
 * Read-only Compose card rendering the append-only audit trail of all
 * anti-tamper failsafe interactions.
 * Intentionally contains zero edit or delete actions.
 */
@Composable
fun FailsafeLogCard(
    logs: List<FailsafeLogEntity>,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val formatter = remember { FailsafeLogFormatter() }

    MonkSurfaceCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Failsafe Audit Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text
                )
                Text(
                    text = "Immutable trail of failsafe interactions",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.cardAlt)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${logs.size} event${if (logs.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.muted
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.cardAlt)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No failsafe events recorded. All anti-tamper protections remain untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                logs.forEachIndexed { index, log ->
                    FailsafeLogRow(log = log, formatter = formatter)
                    if (index < logs.size - 1) {
                        HorizontalDivider(
                            color = colors.line.copy(alpha = 0.6f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FailsafeLogRow(
    log: FailsafeLogEntity,
    formatter: FailsafeLogFormatter
) {
    val colors = MonkTheme.colors
    val statusColor = if (log.success) colors.sage else colors.danger
    val statusBg = if (log.success) colors.sageDim else colors.dangerDim
    val statusLabel = formatter.getStatusLabel(log)
    val displayName = formatter.getEventDisplayName(log.eventType)
    val dateText = formatter.formatTimestamp(log.timestamp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .background(statusColor, CircleShape)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text
                    )
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted, fontSize = 11.sp)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = log.details,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.text.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            )
        }
    }
}
