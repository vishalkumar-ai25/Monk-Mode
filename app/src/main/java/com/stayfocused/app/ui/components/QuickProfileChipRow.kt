package com.stayfocused.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stayfocused.app.data.local.entities.FocusProfileEntity
import com.stayfocused.app.ui.theme.MonkTheme

/**
 * Horizontal pill row displaying available Focus Profiles with live activation states.
 */
@Composable
fun QuickProfileChipRow(
    profiles: List<FocusProfileEntity>,
    onProfileClick: (FocusProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, colors.line, RoundedCornerShape(14.dp))
                    .background(colors.card)
                    .padding(14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "No focus profiles configured yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted
                )
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 0.dp)
            ) {
                items(profiles, key = { it.id }) { profile ->
                    ProfileChipItem(
                        profile = profile,
                        onClick = { onProfileClick(profile) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileChipItem(
    profile: FocusProfileEntity,
    onClick: () -> Unit
) {
    val colors = MonkTheme.colors
    val isActive = profile.isActive
    val shape = RoundedCornerShape(999.dp)

    val borderColor by animateColorAsState(
        targetValue = if (isActive) colors.ember else colors.line,
        animationSpec = tween(180),
        label = "profileBorder"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isActive) colors.emberDim else colors.card,
        animationSpec = tween(180),
        label = "profileBg"
    )

    Row(
        modifier = Modifier
            .clip(shape)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                stateDescription = if (isActive) "Active" else "Inactive"
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(colors.ember, CircleShape)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }

        Text(
            text = profile.name,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) colors.text else colors.muted
            )
        )

        if (profile.isStrictMode) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Strict Mode",
                tint = if (isActive) colors.ember else colors.muted,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * Dialog displayed when profile switching is blocked because Strict Mode is actively running.
 */
@Composable
fun StrictLockBlockedDialog(
    targetProfile: FocusProfileEntity,
    onDismiss: () -> Unit
) {
    val colors = MonkTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Profile Switch Locked",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.text
            )
        },
        text = {
            Text(
                text = "Strict Mode is currently active. Switching to \"${targetProfile.name}\" is locked until your strict session finishes or is disarmed from the Strict tab.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.ember,
                    contentColor = colors.onAccent
                )
            ) {
                Text("Understood", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
