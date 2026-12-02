package com.stayfocused.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.stayfocused.app.data.local.StayFocusedDatabase
import com.stayfocused.app.data.local.entities.SuppressedNotificationEntity
import com.stayfocused.app.ui.TimeFormatter
import com.stayfocused.app.ui.designsystem.MonkCardTone
import com.stayfocused.app.ui.designsystem.MonkEmptyState
import com.stayfocused.app.ui.designsystem.MonkScreenHeader
import com.stayfocused.app.ui.designsystem.MonkSearchField
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.theme.MonkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NotificationVaultScreen(
    database: StayFocusedDatabase,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val notifications by database.suppressedNotificationDao().getAll().collectAsState(initial = emptyList())
    val unviewedCount by database.suppressedNotificationDao().getUnviewedCount().collectAsState(initial = 0)
    var searchQuery by remember { mutableStateOf("") }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isNotificationAccessGranted by remember { mutableStateOf(checkNotificationAccess(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isNotificationAccessGranted = checkNotificationAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val filteredNotifications = remember(notifications, searchQuery) {
        if (searchQuery.isBlank()) {
            notifications
        } else {
            val q = searchQuery.trim().lowercase()
            notifications.filter {
                it.packageName.lowercase().contains(q) ||
                    it.appName.lowercase().contains(q) ||
                    (it.title?.lowercase()?.contains(q) == true) ||
                    (it.contentSnippet?.lowercase()?.contains(q) == true)
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MonkScreenHeader(
                title = "Vault",
                subtitle = "Silenced notifications saved safely for later review",
                trailing = if (unviewedCount > 0) {
                    {
                        MonkStatusPill(
                            text = "$unviewedCount new",
                            accentColor = colors.ember,
                            containerColor = colors.emberDim
                        )
                    }
                } else null
            )
        }

        if (!isNotificationAccessGranted) {
            item {
                MonkSurfaceCard(tone = MonkCardTone.Ember) {
                    Text(
                        text = "Notification Access Required",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.text
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Allow Notification Access so Monk Mode can silence distracting alerts and store them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.ember,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text("Enable Access", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            database.suppressedNotificationDao().markAllAsViewed()
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Marked all as read", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    enabled = unviewedCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.ember,
                        contentColor = colors.onAccent,
                        disabledContainerColor = colors.cardAlt,
                        disabledContentColor = colors.muted
                    )
                ) {
                    Text("Mark All Read", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            database.suppressedNotificationDao().clearAll()
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Vault cleared", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (notifications.isNotEmpty()) colors.danger.copy(alpha = 0.45f) else colors.line),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                    enabled = notifications.isNotEmpty()
                ) {
                    Text("Clear All", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            MonkSearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = "Filter by app, title, or message..."
            )
        }

        if (filteredNotifications.isEmpty()) {
            item {
                MonkEmptyState(
                    icon = Icons.Default.NotificationsNone,
                    title = if (searchQuery.isNotBlank()) "No matching notifications" else "Vault is clean",
                    subtitle = if (searchQuery.isNotBlank()) {
                        "Try searching for a different keyword or app name."
                    } else {
                        "Distracting notifications intercepted during active focus sessions will be safely preserved here."
                    }
                )
            }
        } else {
            items(filteredNotifications, key = { it.id }) { notification ->
                SuppressedNotificationItemCard(notification = notification)
            }
        }
    }
}

@Composable
fun SuppressedNotificationItemCard(
    notification: SuppressedNotificationEntity
) {
    val colors = MonkTheme.colors
    MonkSurfaceCard(
        tone = if (!notification.isViewed) MonkCardTone.Default else MonkCardTone.Tonal,
        cornerRadius = 16.dp,
        contentPadding = 14.dp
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
                if (!notification.isViewed) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(colors.ember, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = notification.appName.ifBlank { notification.packageName.substringAfterLast(".") },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ember
                    )
                )
            }

            Text(
                text = TimeFormatter.formatTimeAgo(notification.postTimestamp),
                style = MaterialTheme.typography.bodySmall.copy(color = colors.muted, fontSize = 11.sp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (!notification.title.isNullOrBlank()) {
            Text(
                text = notification.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.text
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        if (!notification.contentSnippet.isNullOrBlank()) {
            Text(
                text = notification.contentSnippet,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 2
            )
        }
    }
}

private fun checkNotificationAccess(context: android.content.Context): Boolean {
    val flat = android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
    return flat != null && flat.contains(context.packageName)
}
