package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.FolderDelete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.ThermalLevel
import com.example.ui.components.FormatUtils
import com.example.ui.components.ResponsivenessDial
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.PulseTheme
import com.example.ui.viewmodel.PulseUiState

@Composable
fun OverviewScreen(
    uiState: PulseUiState,
    onRunBenchmark: () -> Unit,
    onClearSystemCache: () -> Unit,
    onCleanAppCache: () -> Unit,
    onOpenResidualTab: () -> Unit,
    onOpenTasksTab: () -> Unit,
    onOpenUpdateLab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val telemetry = uiState.telemetry
    val extended = PulseTheme.extendedColors
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Responsiveness Telemetry Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            primaryGlow.copy(alpha = 0.14f),
                                            primaryGlow.copy(alpha = 0f)
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.32f),
                                        radius = size.maxDimension * 0.55f
                                    )
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            secondaryGlow.copy(alpha = 0.08f),
                                            secondaryGlow.copy(alpha = 0f)
                                        ),
                                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                                        radius = size.maxDimension * 0.4f
                                    )
                                )
                            }
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = telemetry?.osInfo?.deviceModel ?: "Android Device",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = telemetry?.let {
                                        "Android ${it.osInfo.androidVersion} • Patch ${it.osInfo.securityPatch}"
                                    } ?: "Reading hardware sensors…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (uiState.totalBytesFreed > 0L) {
                                StatusPill(
                                    text = "${FormatUtils.formatBytes(uiState.totalBytesFreed)} Freed",
                                    containerColor = extended.healthyContainer,
                                    contentColor = extended.healthy
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        ResponsivenessDial(
                            score = telemetry?.healthScore ?: 0,
                            statusLabel = telemetry?.statusHeadline ?: "Measuring…",
                            isBenchmarking = uiState.isBenchmarkRunning
                        )

                        AnimatedVisibility(visible = uiState.latestBenchmark != null) {
                            uiState.latestBenchmark?.let { bench ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    BenchmarkMiniStat(label = "AVG FPS", value = "${bench.avgFps}")
                                    BenchmarkMiniStat(label = "JANK", value = "${bench.jankyFramePercent}%")
                                    BenchmarkMiniStat(label = "P95 FRAME", value = "${bench.p95FrameMs}ms")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onClearSystemCache,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("overview_clear_system_cache_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.action_clear_all_cache),
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = onRunBenchmark,
                                enabled = !uiState.isBenchmarkRunning,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("overview_run_benchmark_button"),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, extended.subtleBorder)
                            ) {
                                if (uiState.isBenchmarkRunning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = stringResource(R.string.benchmark_running))
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.benchmark_run))
                                }
                            }
                        }
                    }
                }
            }

            // Post-Update Slowdown Recovery Banner
            item {
                val completedCount = uiState.completedStepIds.size
                val totalSteps = uiState.recoverySteps.size.coerceAtLeast(1)
                Surface(
                    onClick = onOpenUpdateLab,
                    shape = MaterialTheme.shapes.large,
                    color = extended.infoContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, extended.info.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overview_post_update_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(extended.info.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = extended.info,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.post_update_alert_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(R.string.post_update_alert_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(
                                text = "Recovery Playbook: $completedCount/$totalSteps done",
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                contentColor = extended.info
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.open_update_lab),
                            tint = extended.info
                        )
                    }
                }
            }

            // Live Hardware Telemetry Grid
            item {
                SectionHeader(
                    title = "Live Hardware Telemetry",
                    subtitle = "Direct Android StatFs, ActivityManager & Thermal sensors"
                )
            }

            item {
                val storage = telemetry?.storage
                val ram = telemetry?.ram
                val thermal = telemetry?.thermal
                val osInfo = telemetry?.osInfo

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val storageColor = when {
                            storage == null -> extended.info
                            storage.freePercent < 10 -> extended.danger
                            storage.freePercent < 20 -> extended.warning
                            else -> extended.healthy
                        }
                        TelemetryTile(
                            title = stringResource(R.string.metric_storage),
                            value = storage?.let { FormatUtils.formatBytes(it.freeBytes) } ?: "—",
                            subtitle = storage?.let {
                                "${it.freePercent}% free of ${FormatUtils.formatBytes(it.totalBytes)}"
                            } ?: "Scanning…",
                            icon = Icons.Filled.Storage,
                            accentColor = storageColor,
                            progressRatio = storage?.usedRatio,
                            modifier = Modifier.weight(1f)
                        )

                        val ramColor = when {
                            ram == null -> extended.info
                            ram.isLowMemory || ram.availablePercent < 15 -> extended.danger
                            ram.availablePercent < 25 -> extended.warning
                            else -> extended.info
                        }
                        TelemetryTile(
                            title = stringResource(R.string.metric_ram),
                            value = ram?.let { FormatUtils.formatBytes(it.availableBytes) } ?: "—",
                            subtitle = ram?.let {
                                "${it.availablePercent}% free of ${FormatUtils.formatBytes(it.totalBytes)}"
                            } ?: "Scanning…",
                            icon = Icons.Filled.Memory,
                            accentColor = ramColor,
                            progressRatio = ram?.usedRatio,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val thermalColor = when (thermal?.thermalLevel) {
                            ThermalLevel.COOL, null -> extended.healthy
                            ThermalLevel.WARM -> extended.info
                            ThermalLevel.MODERATE -> extended.warning
                            ThermalLevel.HIGH, ThermalLevel.CRITICAL -> extended.danger
                        }
                        val tempLabel = thermal?.batteryTempCelsius?.let {
                            String.format(java.util.Locale.US, "%.1f°C", it)
                        } ?: thermal?.thermalLevel?.label ?: "—"

                        TelemetryTile(
                            title = stringResource(R.string.metric_thermal),
                            value = tempLabel,
                            subtitle = thermal?.let {
                                "${it.thermalLevel.label} • Battery ${it.batteryLevelPercent}%"
                            } ?: "Checking sensors…",
                            icon = Icons.Filled.DeviceThermostat,
                            accentColor = thermalColor,
                            modifier = Modifier.weight(1f)
                        )

                        val uptimeWarning = (osInfo?.uptimeHours ?: 0L) > 72L
                        TelemetryTile(
                            title = stringResource(R.string.metric_uptime),
                            value = osInfo?.let { FormatUtils.formatUptime(it.uptimeMillis) } ?: "—",
                            subtitle = if (uptimeWarning) "Reboot advised for speed" else "Fresh runtime cycle",
                            icon = Icons.Filled.Schedule,
                            accentColor = if (uptimeWarning) extended.warning else extended.healthy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Targeted Speed & Junk Modules
            item {
                SectionHeader(
                    title = "Targeted Cleanup Modules",
                    subtitle = "Focus on residual files & background tasks"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard(
                        icon = Icons.Filled.FolderDelete,
                        title = "Residual & Junk File Sweep",
                        subtitle = if (uiState.residualItems.isNotEmpty()) {
                            "${uiState.residualItems.size} residual items ready (${FormatUtils.formatBytes(uiState.residualItems.sumOf { it.sizeBytes })})"
                        } else {
                            "Scan Downloads & folders for stale APKs, logs, duplicates & empty dirs"
                        },
                        actionLabel = "Sweep",
                        accentColor = extended.warning,
                        onClick = onOpenResidualTab,
                        testTag = "overview_open_residual_card"
                    )

                    QuickActionCard(
                        icon = Icons.Filled.Bolt,
                        title = "Background Tasks & RAM Audit",
                        subtitle = if (uiState.hasUsageAccess) {
                            "${uiState.activeApps24h} active apps (24h) • ${uiState.heavyAppsCount} heavy load"
                        } else {
                            "Audit ${uiState.backgroundApps.size} installed apps & restrict heavy background drain"
                        },
                        actionLabel = "Audit",
                        accentColor = extended.info,
                        onClick = onOpenTasksTab,
                        testTag = "overview_open_tasks_card"
                    )

                    QuickActionCard(
                        icon = Icons.Filled.CleaningServices,
                        title = stringResource(R.string.action_clean_app_cache),
                        subtitle = telemetry?.let {
                            "Local app cache: ${FormatUtils.formatBytes(it.storage.appCacheBytes)}"
                        } ?: "Purge temporary sandbox cache files",
                        actionLabel = if (uiState.isCleaningCache) "Cleaning…" else "Clean",
                        accentColor = extended.healthy,
                        onClick = onCleanAppCache,
                        testTag = "overview_clean_app_cache_card"
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun BenchmarkMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
private fun QuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    testTag: String
) {
    val extended = PulseTheme.extendedColors
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(accentColor.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accentColor.copy(alpha = 0.16f),
                    contentColor = accentColor
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
