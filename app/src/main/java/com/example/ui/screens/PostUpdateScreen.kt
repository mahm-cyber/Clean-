package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.OptimizationRecordEntity
import com.example.data.system.RecoveryStepAction
import com.example.data.system.RecoveryStepSpec
import com.example.data.system.UpdatedSystemApp
import com.example.ui.components.FormatUtils
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.PulseTheme
import com.example.ui.viewmodel.PulseUiState

@Composable
fun PostUpdateScreen(
    uiState: PulseUiState,
    onToggleStep: (String) -> Unit,
    onExecuteStepAction: (RecoveryStepSpec) -> Unit,
    onOpenSystemAppRollback: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = PulseTheme.extendedColors
    val osInfo = uiState.telemetry?.osInfo
    val totalSteps = uiState.recoverySteps.size.coerceAtLeast(1)
    val completedCount = uiState.completedStepIds.size
    val progress = (completedCount.toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)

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
            // Hero Banner with real OS Build Telemetry
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_update_boost_hero),
                                contentDescription = stringResource(R.string.cd_update_hero),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            ) {
                                StatusPill(
                                    text = osInfo?.let { "ANDROID ${it.androidVersion} • API ${it.sdkInt}" } ?: "OS INSPECTOR",
                                    containerColor = extended.healthyContainer,
                                    contentColor = extended.healthy
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.recovery_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OsInfoColumn(
                                    label = "SECURITY PATCH",
                                    value = osInfo?.securityPatch ?: "—"
                                )
                                OsInfoColumn(
                                    label = "UPTIME",
                                    value = osInfo?.let { FormatUtils.formatUptime(it.uptimeMillis) } ?: "—"
                                )
                                OsInfoColumn(
                                    label = "PLAYBOOK",
                                    value = "$completedCount / $totalSteps"
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                                color = extended.healthy,
                                trackColor = MaterialTheme.colorScheme.outlineVariant
                            )

                            Text(
                                text = "Build ${osInfo?.buildDisplay ?: "Unknown"} — Checklist resets automatically whenever your phone installs a new OS build.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Updated System Apps Rollback Section (Factory Version Restore)
            item {
                val totalUpdateBytes = uiState.updatedSystemApps.sumOf { it.updateApkBytes }
                SectionHeader(
                    title = "${stringResource(R.string.recovery_updated_system_title)} (${uiState.updatedSystemApps.size})",
                    subtitle = stringResource(R.string.recovery_updated_system_subtitle),
                    trailing = if (totalUpdateBytes > 0L) {
                        {
                            StatusPill(
                                text = FormatUtils.formatBytes(totalUpdateBytes),
                                containerColor = extended.warningContainer,
                                contentColor = extended.warning
                            )
                        }
                    } else {
                        null
                    }
                )
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.infoContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, extended.info.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = extended.info,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recovery_rollback_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (uiState.updatedSystemApps.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.recovery_updated_system_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = uiState.updatedSystemApps,
                    key = { "sys_upd_${it.packageName}" }
                ) { sysApp ->
                    UpdatedSystemAppCard(
                        app = sysApp,
                        onRollBackClick = { onOpenSystemAppRollback(sysApp.packageName) }
                    )
                }
            }

            // 6-Step Post-Update Playbook
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    title = stringResource(R.string.recovery_checklist_title),
                    subtitle = "Targets cache staleness, residual files, and post-update background load"
                )
            }

            items(items = uiState.recoverySteps, key = { it.id }) { step ->
                val isDone = step.id in uiState.completedStepIds
                RecoveryStepCard(
                    step = step,
                    isCompleted = isDone,
                    onToggle = { onToggleStep(step.id) },
                    onAction = { onExecuteStepAction(step) }
                )
            }

            // Room-Persisted Optimization Log
            item {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    title = stringResource(R.string.recovery_history_title),
                    subtitle = "Total space reclaimed: ${FormatUtils.formatBytes(uiState.totalBytesFreed)}",
                    trailing = {
                        if (uiState.optimizationHistory.isNotEmpty()) {
                            IconButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("recovery_clear_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Clear optimization log"
                                )
                            }
                        }
                    }
                )
            }

            if (uiState.optimizationHistory.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.recovery_history_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(items = uiState.optimizationHistory, key = { it.id }) { record ->
                    HistoryRecordCard(record = record)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun OsInfoColumn(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoMetricMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RecoveryStepCard(
    step: RecoveryStepSpec,
    isCompleted: Boolean,
    onToggle: () -> Unit,
    onAction: () -> Unit
) {
    val extended = PulseTheme.extendedColors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCompleted) extended.healthy.copy(alpha = 0.5f) else extended.subtleBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recovery_step_${step.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = isCompleted,
                    onCheckedChange = { onToggle() }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = step.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isCompleted) extended.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = if (isCompleted) "Completed" else "Pending",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCompleted) extended.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (step.action == RecoveryStepAction.UPTIME_CHECK && isCompleted) {
                            "Verified"
                        } else {
                            step.actionLabel
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRecordCard(record: OptimizationRecordEntity) {
    val extended = PulseTheme.extendedColors
    val (icon, accent) = when (record.actionType) {
        "RESIDUAL_SWEEP" -> Icons.Filled.FolderDelete to extended.warning
        "SPEED_BENCHMARK" -> Icons.Filled.Speed to extended.info
        else -> Icons.Filled.CleaningServices to extended.healthy
    }

    Surface(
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
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = record.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatTimestamp(record.timestamp)} • ${record.osVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (record.bytesFreed > 0L) {
                StatusPill(
                    text = "+${FormatUtils.formatBytes(record.bytesFreed)}",
                    containerColor = extended.healthyContainer,
                    contentColor = extended.healthy
                )
            }
        }
    }
}

@Composable
private fun UpdatedSystemAppCard(
    app: UpdatedSystemApp,
    onRollBackClick: () -> Unit
) {
    val extended = PulseTheme.extendedColors
    Surface(
        onClick = onRollBackClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("updated_system_app_${app.packageName}")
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
                val updatedRel = if (app.lastUpdatedTime > 0L) {
                    FormatUtils.formatRelativeTime(app.lastUpdatedTime)
                } else {
                    "Updated"
                }
                Text(
                    text = "v${app.versionName.ifBlank { "—" }} • $updatedRel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.updateApkBytes > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    StatusPill(
                        text = "Update APK: ${FormatUtils.formatBytes(app.updateApkBytes)}",
                        containerColor = extended.warningContainer,
                        contentColor = extended.warning
                    )
                }
            }

            FilledTonalButton(
                onClick = onRollBackClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = stringResource(R.string.cd_open_app_settings),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = stringResource(R.string.recovery_rollback_action))
            }
        }
    }
}
