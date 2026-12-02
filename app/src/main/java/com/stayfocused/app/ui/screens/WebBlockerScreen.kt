package com.stayfocused.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.stayfocused.app.data.local.dao.BlockedDomainDao
import com.stayfocused.app.data.local.entities.BlockedDomainEntity
import com.stayfocused.app.data.local.entities.BlockedKeywordEntity
import com.stayfocused.app.data.local.entities.BlockedUrlPathEntity
import com.stayfocused.app.data.local.entities.BrowsingHistoryEntity
import com.stayfocused.app.domain.BrowserUrlBarRegistry
import com.stayfocused.app.ui.designsystem.MonkCardTone
import com.stayfocused.app.ui.designsystem.MonkEmptyState
import com.stayfocused.app.ui.designsystem.MonkScreenHeader
import com.stayfocused.app.ui.designsystem.MonkSectionHeader
import com.stayfocused.app.ui.designsystem.MonkStatusPill
import com.stayfocused.app.ui.designsystem.MonkSurfaceCard
import com.stayfocused.app.ui.onboarding.PrivateDnsNoticeHelper
import com.stayfocused.app.ui.theme.MonkTheme
import com.stayfocused.app.util.ProtectionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WebBlockerTab(val label: String) {
    DOMAINS("Domains"),
    PATHS("URL Paths"),
    KEYWORDS("Keywords"),
    ADULT("Adult Filter"),
    HISTORY("History")
}

@Composable
fun WebBlockerScreen(
    database: StayFocusedDatabase,
    isVpnRunning: Boolean,
    onToggleVpn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MonkTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ProtectionPreferences(context) }

    val blockedDomains by database.blockedDomainDao().getAllBlockedDomains().collectAsState(initial = emptyList())
    val blockedPaths by database.blockedUrlPathDao().getAllUrlPaths().collectAsState(initial = emptyList())
    val blockedKeywords by database.blockedKeywordDao().getAllKeywords().collectAsState(initial = emptyList())
    val browsingHistory by database.browsingHistoryDao().getRecentHistory(100).collectAsState(initial = emptyList())
    val activeStrictSession by database.strictSessionDao().getActiveStrictSession().collectAsState(initial = null)

    var selectedTab by remember { mutableStateOf(WebBlockerTab.DOMAINS) }
    var customDomainInput by remember { mutableStateOf("") }
    var customPathInput by remember { mutableStateOf("") }
    var customKeywordInput by remember { mutableStateOf("") }
    var isAdultBlockerEnabled by remember { mutableStateOf(prefs.isAdultBlockerEnabled) }

    val isStrictModeActive = activeStrictSession != null && activeStrictSession?.isActive == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MonkScreenHeader(
                title = "Web Blocker",
                subtitle = "Filter distracting domains, URL paths, and search keywords",
                trailing = {
                    MonkStatusPill(
                        text = if (isVpnRunning) "Active" else "Paused",
                        accentColor = if (isVpnRunning) colors.sage else colors.muted,
                        containerColor = if (isVpnRunning) colors.sageDim else colors.cardAlt
                    )
                }
            )
        }

        // VPN Engine Status Card
        item {
            MonkSurfaceCard(
                tone = if (isVpnRunning) MonkCardTone.Sage else MonkCardTone.Default,
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isVpnRunning) "Local DNS Shield Active" else "Local DNS Shield Paused",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isVpnRunning) "Filtering blocked domains across all browsers" else "Tap Start to enable on-device website blocking",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isVpnRunning) colors.sage else colors.muted
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = onToggleVpn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isVpnRunning) colors.danger else colors.ember,
                            contentColor = colors.onAccent
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (isVpnRunning) "Stop" else "Start", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Pill Tab Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WebBlockerTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val badgeCount = when (tab) {
                        WebBlockerTab.DOMAINS -> blockedDomains.size
                        WebBlockerTab.PATHS -> blockedPaths.size
                        WebBlockerTab.KEYWORDS -> blockedKeywords.size
                        WebBlockerTab.ADULT -> if (isAdultBlockerEnabled) 1 else 0
                        WebBlockerTab.HISTORY -> browsingHistory.size
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isSelected) colors.ember else colors.card)
                            .border(1.dp, if (isSelected) colors.ember else colors.line, RoundedCornerShape(999.dp))
                            .clickable { selectedTab = tab }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) colors.onAccent else colors.text
                            )
                        )
                        if (badgeCount > 0 && tab != WebBlockerTab.ADULT) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (isSelected) colors.onAccent.copy(alpha = 0.2f) else colors.cardAlt,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = badgeCount.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) colors.onAccent else colors.muted
                                )
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            WebBlockerTab.DOMAINS -> {
                item {
                    MonkSurfaceCard {
                        Text(
                            text = "Block a Domain",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Text(
                            text = "Blocks the domain across browsers and embedded WebViews.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customDomainInput,
                                onValueChange = { customDomainInput = it },
                                placeholder = { Text("e.g. reddit.com", color = colors.muted) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.ember,
                                    unfocusedBorderColor = colors.line,
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text,
                                    cursorColor = colors.ember
                                )
                            )
                            Button(
                                onClick = {
                                    val sanitized = sanitizeDomain(customDomainInput)
                                    if (BlockedDomainDao.isValidDomain(sanitized)) {
                                        addDomain(database, scope, context, sanitized)
                                        customDomainInput = ""
                                    } else {
                                        Toast.makeText(context, "Enter a valid domain (e.g. reddit.com)", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                            ) {
                                Text("Block", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Quick presets",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val websitePresets = listOf(
                                "youtube.com", "instagram.com", "reddit.com",
                                "x.com", "tiktok.com", "facebook.com", "netflix.com"
                            )
                            websitePresets.forEach { domain ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.cardAlt)
                                        .border(1.dp, colors.line, RoundedCornerShape(999.dp))
                                        .clickable { addDomain(database, scope, context, domain) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = domain,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.ember,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Private DNS Advisory
                item {
                    MonkSurfaceCard(tone = MonkCardTone.Tonal, contentPadding = 16.dp) {
                        Text(
                            text = "Private DNS Advisory",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Android Private DNS can bypass local DNS filtering. Set Private DNS to Off for reliable blocking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { context.startActivity(PrivateDnsNoticeHelper.createPrivateDnsSettingsIntent()) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.line),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.ember)
                        ) {
                            Text("Open Private DNS Settings", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                item {
                    MonkSectionHeader(
                        title = "Blocked Domains",
                        trailing = { Text("${blockedDomains.size}", style = MaterialTheme.typography.labelMedium, color = colors.muted) }
                    )
                }

                if (blockedDomains.isEmpty()) {
                    item {
                        MonkEmptyState(
                            icon = Icons.Default.Public,
                            title = "No websites blocked yet",
                            subtitle = "Add a domain above to block distracting websites."
                        )
                    }
                } else {
                    items(blockedDomains, key = { it.domain }) { domainEntity ->
                        BlockedDomainItemCard(
                            entity = domainEntity,
                            onToggleBlocked = { isBlocked ->
                                if (!isBlocked && isStrictModeActive) {
                                    Toast.makeText(context, "Unblocking websites is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedDomainItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedDomainDao().upsertBlockedDomain(domainEntity.copy(isBlocked = isBlocked))
                                }
                            },
                            onDelete = {
                                if (isStrictModeActive) {
                                    Toast.makeText(context, "Removing blocked domains is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedDomainItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedDomainDao().deleteBlockedDomain(domainEntity.domain)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Removed ${domainEntity.domain}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            WebBlockerTab.PATHS -> {
                item {
                    MonkSurfaceCard {
                        Text(
                            text = "URL Path Blocker",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Text(
                            text = "Blocks specific paths (e.g. reddit.com/r/all) while keeping the rest of the site open.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customPathInput,
                                onValueChange = { customPathInput = it },
                                placeholder = { Text("e.g. /r/all or site.com/feed", color = colors.muted) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.ember,
                                    unfocusedBorderColor = colors.line,
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text,
                                    cursorColor = colors.ember
                                )
                            )
                            Button(
                                onClick = {
                                    val trimmed = customPathInput.trim()
                                    if (trimmed.isNotEmpty()) {
                                        scope.launch(Dispatchers.IO) {
                                            database.blockedUrlPathDao().insertUrlPath(
                                                BlockedUrlPathEntity(pathPattern = trimmed, isBlocked = true)
                                            )
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Added path: $trimmed", Toast.LENGTH_SHORT).show()
                                                customPathInput = ""
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                            ) {
                                Text("Add", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                item {
                    MonkSectionHeader(
                        title = "Blocked URL Paths",
                        trailing = { Text("${blockedPaths.size}", style = MaterialTheme.typography.labelMedium, color = colors.muted) }
                    )
                }

                if (blockedPaths.isEmpty()) {
                    item {
                        MonkEmptyState(
                            title = "No URL paths blocked",
                            subtitle = "Add a subpath or specific page to block distracting sections."
                        )
                    }
                } else {
                    items(blockedPaths, key = { it.pathPattern }) { pathEntity ->
                        BlockedRuleItemCard(
                            title = pathEntity.pathPattern,
                            subtitle = if (pathEntity.isBlocked) "Blocked across supported browsers" else "Inactive",
                            isBlocked = pathEntity.isBlocked,
                            onToggleBlocked = { isBlocked ->
                                if (!isBlocked && isStrictModeActive) {
                                    Toast.makeText(context, "Unblocking URL paths is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedRuleItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedUrlPathDao().insertUrlPath(pathEntity.copy(isBlocked = isBlocked))
                                }
                            },
                            onDelete = {
                                if (isStrictModeActive) {
                                    Toast.makeText(context, "Removing blocked URL paths is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedRuleItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedUrlPathDao().deleteUrlPath(pathEntity.pathPattern)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Removed ${pathEntity.pathPattern}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            WebBlockerTab.KEYWORDS -> {
                item {
                    MonkSurfaceCard {
                        Text(
                            text = "Keyword Blocker",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.text
                        )
                        Text(
                            text = "Blocks browser searches containing restricted terms with word-boundary accuracy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customKeywordInput,
                                onValueChange = { customKeywordInput = it },
                                placeholder = { Text("e.g. casino, betting", color = colors.muted) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = colors.ember,
                                    unfocusedBorderColor = colors.line,
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text,
                                    cursorColor = colors.ember
                                )
                            )
                            Button(
                                onClick = {
                                    val trimmed = customKeywordInput.trim().lowercase()
                                    if (trimmed.isNotEmpty()) {
                                        scope.launch(Dispatchers.IO) {
                                            database.blockedKeywordDao().insertKeyword(
                                                BlockedKeywordEntity(keyword = trimmed, category = "CUSTOM", isBlocked = true)
                                            )
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Added keyword: $trimmed", Toast.LENGTH_SHORT).show()
                                                customKeywordInput = ""
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.ember, contentColor = colors.onAccent)
                            ) {
                                Text("Add", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                item {
                    MonkSectionHeader(
                        title = "Blocked Keywords",
                        trailing = { Text("${blockedKeywords.size}", style = MaterialTheme.typography.labelMedium, color = colors.muted) }
                    )
                }

                if (blockedKeywords.isEmpty()) {
                    item {
                        MonkEmptyState(
                            title = "No custom keywords yet",
                            subtitle = "Add keywords to block matching searches and URLs."
                        )
                    }
                } else {
                    items(blockedKeywords, key = { it.keyword }) { kwEntity ->
                        BlockedRuleItemCard(
                            title = kwEntity.keyword,
                            subtitle = if (kwEntity.isBlocked) "Active · Word-boundary filtered" else "Inactive",
                            isBlocked = kwEntity.isBlocked,
                            onToggleBlocked = { isBlocked ->
                                if (!isBlocked && isStrictModeActive) {
                                    Toast.makeText(context, "Unblocking keywords is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedRuleItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedKeywordDao().insertKeyword(kwEntity.copy(isBlocked = isBlocked))
                                }
                            },
                            onDelete = {
                                if (isStrictModeActive) {
                                    Toast.makeText(context, "Removing blocked keywords is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                    return@BlockedRuleItemCard
                                }
                                scope.launch(Dispatchers.IO) {
                                    database.blockedKeywordDao().deleteKeyword(kwEntity.keyword)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, "Removed ${kwEntity.keyword}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            WebBlockerTab.ADULT -> {
                item {
                    MonkSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Adult Content Blocker",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.text
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (isAdultBlockerEnabled) "Active · 100+ explicit terms & domains blocked" else "Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isAdultBlockerEnabled) colors.sage else colors.muted
                                )
                            }

                            Switch(
                                checked = isAdultBlockerEnabled,
                                onCheckedChange = { enabled ->
                                    if (!enabled && isStrictModeActive) {
                                        Toast.makeText(context, "Disabling Adult Content Blocker is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                        return@Switch
                                    }
                                    isAdultBlockerEnabled = enabled
                                    prefs.isAdultBlockerEnabled = enabled
                                    Toast.makeText(context, if (enabled) "Adult Blocker Enabled" else "Adult Blocker Disabled", Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.onAccent,
                                    checkedTrackColor = colors.ember,
                                    uncheckedThumbColor = colors.muted,
                                    uncheckedTrackColor = colors.cardAlt
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Protected surfaces",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.text
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        listOf(
                            "Major adult websites & explicit domains",
                            "Explicit search queries across Google, Bing, Yahoo, DuckDuckGo",
                            "Subreddits and forum paths dedicated to explicit media",
                            "Word-boundary protection (never false-triggers on normal words)"
                        ).forEach { itemText ->
                            Row(
                                modifier = Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.sage,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = itemText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted
                                )
                            }
                        }
                    }
                }
            }

            WebBlockerTab.HISTORY -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Browsing Log",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text
                            )
                            Text(
                                text = "Stored locally on device",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted
                            )
                        }

                        if (browsingHistory.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    if (isStrictModeActive) {
                                        Toast.makeText(context, "Clearing history is prohibited while Strict Mode is active.", Toast.LENGTH_LONG).show()
                                        return@TextButton
                                    }
                                    scope.launch(Dispatchers.IO) {
                                        database.browsingHistoryDao().clearAll()
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) {
                                Text("Clear", color = colors.muted, fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (browsingHistory.isEmpty()) {
                    item {
                        MonkEmptyState(
                            title = "No browsing history yet",
                            subtitle = "Visited and blocked pages across Chrome, Brave, and Firefox will appear here."
                        )
                    }
                } else {
                    items(browsingHistory, key = { it.id }) { historyEntry ->
                        BrowsingHistoryCard(historyEntry)
                    }
                }
            }
        }
    }
}

@Composable
fun BlockedDomainItemCard(
    entity: BlockedDomainEntity,
    onToggleBlocked: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    BlockedRuleItemCard(
        title = entity.domain,
        subtitle = if (entity.isBlocked) "Blocked" else "Inactive",
        isBlocked = entity.isBlocked,
        onToggleBlocked = onToggleBlocked,
        onDelete = onDelete
    )
}

@Composable
fun BlockedRuleItemCard(
    title: String,
    subtitle: String,
    isBlocked: Boolean,
    onToggleBlocked: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val colors = MonkTheme.colors
    MonkSurfaceCard(cornerRadius = 16.dp, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlocked) colors.danger else colors.muted
                )
            }

            Switch(
                checked = isBlocked,
                onCheckedChange = onToggleBlocked,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.ember,
                    uncheckedThumbColor = colors.muted,
                    uncheckedTrackColor = colors.cardAlt
                )
            )

            TextButton(
                onClick = onDelete,
                contentPadding = PaddingValues(horizontal = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.muted)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove rule",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun BrowsingHistoryCard(entry: BrowsingHistoryEntity) {
    val colors = MonkTheme.colors
    val browserName = BrowserUrlBarRegistry.getBrowserConfig(entry.browserPackage)?.browserName
        ?: entry.browserPackage.substringAfterLast('.')
    val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val timeString = timeFormatter.format(Date(entry.timestampMs))

    MonkSurfaceCard(cornerRadius = 16.dp, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.domain,
                style = MaterialTheme.typography.titleSmall,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (entry.wasBlocked) colors.dangerDim else colors.sageDim)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (entry.wasBlocked) "BLOCKED" else "VISITED",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.wasBlocked) colors.danger else colors.sage
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = entry.fullUrl,
            style = MaterialTheme.typography.bodySmall,
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$browserName · $timeString",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = colors.muted
            )

            Text(
                text = if (entry.wasBlocked) {
                    "Rule: ${entry.blockReason ?: "matched"}"
                } else {
                    "Dwell: ${formatDwellTime(entry.dwellTimeMs)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (entry.wasBlocked) colors.danger else colors.text
                )
            )
        }
    }
}

private fun formatDwellTime(dwellMs: Long): String {
    if (dwellMs < 1000L) return "<1s"
    val seconds = dwellMs / 1000
    if (seconds < 60) return "${seconds}s"
    val minutes = seconds / 60
    val remSec = seconds % 60
    return "${minutes}m ${remSec}s"
}

private fun sanitizeDomain(raw: String): String {
    return raw.trim()
        .lowercase()
        .removePrefix("https://")
        .removePrefix("http://")
        .removePrefix("www.")
        .substringBefore("/")
}

private fun addDomain(
    database: StayFocusedDatabase,
    scope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context,
    domain: String
) {
    scope.launch(Dispatchers.IO) {
        try {
            database.blockedDomainDao().upsertBlockedDomain(
                BlockedDomainEntity(domain = domain, isBlocked = true)
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Added $domain", Toast.LENGTH_SHORT).show()
            }
        } catch (e: IllegalArgumentException) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Enter a valid domain (e.g. reddit.com)", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
