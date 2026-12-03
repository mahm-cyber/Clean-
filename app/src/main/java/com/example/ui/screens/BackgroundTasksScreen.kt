package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.ActivityTier
import com.example.data.system.InstalledAppTask
import com.example.ui.components.FormatUtils
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.PulseTheme
import com.example.ui.viewmodel.PulseUiState
import com.example.ui.viewmodel.TaskFilter

@Composable
fun BackgroundTasksScreen(
    uiState: PulseUiState,
    onRequestUsageAccess: () -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenManageApps: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onFilterChanged: (TaskFilter) -> Unit,
    onSearchChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = PulseTheme.extendedColors
    val ram = uiState.telemetry?.ram
    val anim = uiState.telemetry?.animationScale
    val apps = uiState.filteredBackgroundApps

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live RAM Pressure Card
            item {
                val ramAccent = when {
                    ram == null -> extended.info
                    ram.isLowMemory || ram.availablePercent < 15 -> extended.danger
                    ram.availablePercent < 25 -> extended.warning
                    else -> extended.healthy
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(ramAccent.copy(alpha = 0.14f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Memory,
                                        contentDescription = null,
                                        tint = ramAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Live Memory Pressure",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (ram?.isLowMemory == true) {
                                            "Low-memory threshold reached"
                                        } else {
                                            "Real-time ActivityManager telemetry"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = ram?.let { "${it.availablePercent}% Free" } ?: "—",
                                containerColor = ramAccent.copy(alpha = 0.15f),
                                contentColor = ramAccent
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = ram?.let { FormatUtils.formatBytes(it.usedBytes) } ?: "—",
                                style = MonoMetricLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = ram?.let {
                                    "Used of ${FormatUtils.formatBytes(it.totalBytes)} (${FormatUtils.formatBytes(it.availableBytes)} free)"
                                } ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        LinearProgressIndicator(
                            progress = { ram?.usedRatio ?: 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = ramAccent,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }

            // Android Speed Controls Shortcuts
            item {
                SectionHeader(
                    title = stringResource(R.string.system_shortcuts_title),
                    subtitle = anim?.let {
                        "Current animation scales: ${it.windowScale}x / ${it.transitionScale}x / ${it.animatorScale}x"
                    } ?: "Direct OS controls to reduce background lag"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpeedShortcutCard(
                        icon = Icons.Filled.BatteryAlert,
                        title = "Battery Limits",
                        subtitle = "Restrict drain",
                        accent = extended.warning,
                        onClick = onOpenBatterySettings,
                        testTag = "tasks_battery_settings_button",
                        modifier = Modifier.weight(1f)
                    )
                    SpeedShortcutCard(
                        icon = Icons.Filled.Apps,
                        title = "All Apps",
                        subtitle = "Force stop",
                        accent = extended.info,
                        onClick = onOpenManageApps,
                        testTag = "tasks_manage_apps_button",
                        modifier = Modifier.weight(1f)
                    )
                    SpeedShortcutCard(
                        icon = Icons.Filled.DisplaySettings,
                        title = "Display",
                        subtitle = "Refresh rate",
                        accent = extended.healthy,
                        onClick = onOpenDisplaySettings,
                        testTag = "tasks_display_settings_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Usage Access Grant Banner (when not yet granted)
            item {
                AnimatedVisibility(visible = !uiState.hasUsageAccess) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = extended.warningContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = extended.warning
                                )
                                Text(
                                    text = stringResource(R.string.usage_access_banner_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.usage_access_banner_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRequestUsageAccess,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("tasks_grant_usage_access_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(text = stringResource(R.string.grant_usage_access))
                            }
                        }
                    }
                }
            }

            // Installed Apps Audit Section
            item {
                SectionHeader(
                    title = "Installed App Audit (${apps.size})",
                    subtitle = "Tap Manage to Clear Cache, Force Stop, or Restrict Battery per app"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.taskSearchQuery,
                        onValueChange = onSearchChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tasks_search_input"),
                        placeholder = { Text("Search installed apps…") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskFilter.entries) { filter ->
                            val count = when (filter) {
                                TaskFilter.ALL -> uiState.backgroundApps.size
                                TaskFilter.ACTIVE -> uiState.activeApps24h
                                TaskFilter.HEAVY -> uiState.heavyAppsCount
                                TaskFilter.SECURITY -> uiState.reviewSecurityCount
                            }
                            FilterChip(
                                selected = uiState.taskFilter == filter,
                                onClick = { onFilterChanged(filter) },
                                label = { Text("${filter.label} ($count)") }
                            )
                        }
                    }
                }
            }

            if (uiState.isAuditingTasks && apps.isEmpty()) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } else if (apps.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No apps match this filter. Try switching back to All Apps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(items = apps, key = { it.packageName }) { app ->
                    AppTaskAuditRow(
                        app = app,
                        hasUsageAccess = uiState.hasUsageAccess,
                        onManageClick = { onOpenAppSettings(app.packageName) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SpeedShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val extended = PulseTheme.extendedColors
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppTaskAuditRow(
    app: InstalledAppTask,
    hasUsageAccess: Boolean,
    onManageClick: () -> Unit
) {
    val extended = PulseTheme.extendedColors
    val tierColor = when (app.activityTier) {
        ActivityTier.HEAVY -> extended.danger
        ActivityTier.ACTIVE -> extended.warning
        ActivityTier.IDLE -> extended.healthy
    }

    Surface(
        onClick = onManageClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = stringResource(R.string.cd_app_icon),
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = if (hasUsageAccess) {
                    val activeTime = FormatUtils.formatDurationShort(app.foregroundTime24hMillis)
                    val lastSeen = FormatUtils.formatRelativeTime(app.lastUsedTimestamp)
                    "24h: $activeTime • ${app.wakeEventCount24h} wakes • $lastSeen"
                } else {
                    val source = app.installerLabel.ifBlank {
                        if (app.isSystemApp) "Pre-installed" else "Installed"
                    }
                    "$source • v${app.versionName}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasUsageAccess || app.riskSignals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hasUsageAccess) {
                            StatusPill(
                                text = app.activityTier.label,
                                containerColor = tierColor.copy(alpha = 0.14f),
                                contentColor = tierColor
                            )
                        }
                        app.riskSignals.take(2).forEach { signal ->
                            StatusPill(
                                text = signal,
                                containerColor = extended.dangerContainer,
                                contentColor = extended.danger
                            )
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onManageClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.cd_open_app_settings),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(R.string.manage_app_action))
            }
        }
    }
}
