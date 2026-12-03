package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.ResidualCategory
import com.example.data.system.ResidualJunkItem
import com.example.ui.components.FormatUtils
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.PulseTheme
import com.example.ui.viewmodel.PulseUiState

@Composable
fun ResidualCleanerScreen(
    uiState: PulseUiState,
    onAddFolderClick: () -> Unit,
    onRescanAllClick: () -> Unit,
    onRemoveFolderClick: (String) -> Unit,
    onCategoryFilterSelected: (ResidualCategory?) -> Unit,
    onToggleItemSelection: (ResidualJunkItem) -> Unit,
    onSelectAllVisible: (Boolean) -> Unit,
    onDeleteSelected: () -> Unit,
    onClearSystemCache: () -> Unit,
    onOpenStorageManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = PulseTheme.extendedColors
    val visibleItems = uiState.filteredResidualItems
    val selectedItems = uiState.selectedResidualItems
    val selectedBytes = uiState.selectedResidualBytes

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // System Cache Cleaner Banner
                item {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(extended.healthyContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CleaningServices,
                                        contentDescription = null,
                                        tint = extended.healthy,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.system_cache_card_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.system_cache_card_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onClearSystemCache,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("residual_system_cache_button"),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Text(text = stringResource(R.string.action_clear_all_cache))
                                }
                                OutlinedButton(
                                    onClick = onOpenStorageManager,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("residual_storage_manager_button"),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, extended.subtleBorder)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storage,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Storage")
                                }
                            }
                        }
                    }
                }

                // Residual Folder Scanner Header & Controls
                item {
                    SectionHeader(
                        title = stringResource(R.string.residual_title),
                        subtitle = stringResource(R.string.residual_subtitle),
                        trailing = {
                            if (uiState.savedFolders.isNotEmpty()) {
                                IconButton(
                                    onClick = onRescanAllClick,
                                    enabled = !uiState.isScanningResidual,
                                    modifier = Modifier.testTag("residual_rescan_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.residual_rescan_all)
                                    )
                                }
                            }
                        }
                    )
                }

                // Folder Picker Row & Persisted SAF Folder Chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onAddFolderClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("residual_add_folder_button"),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CreateNewFolder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.residual_add_folder))
                            }
                        }

                        if (uiState.savedFolders.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(uiState.savedFolders, key = { it.treeUri }) { folder ->
                                    InputChip(
                                        selected = true,
                                        onClick = onRescanAllClick,
                                        label = {
                                            Text(
                                                text = "${folder.displayName} (${folder.lastJunkCount})",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.FolderOpen,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = stringResource(R.string.cd_remove_folder),
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onRemoveFolderClick(folder.treeUri) }
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = uiState.isScanningResidual) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                            )
                        }
                    }
                }

                // Category Filter Chips
                if (uiState.residualItems.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = uiState.selectedCategoryFilter == null,
                                        onClick = { onCategoryFilterSelected(null) },
                                        label = { Text("All (${uiState.residualItems.size})") }
                                    )
                                }
                                items(ResidualCategory.entries) { cat ->
                                    val count = uiState.residualItems.count { it.category == cat }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = uiState.selectedCategoryFilter == cat,
                                            onClick = {
                                                onCategoryFilterSelected(
                                                    if (uiState.selectedCategoryFilter == cat) null else cat
                                                )
                                            },
                                            label = { Text("${cat.shortLabel} ($count)") }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${visibleItems.size} residual items shown",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    TextButton(onClick = { onSelectAllVisible(true) }) {
                                        Text("Select All")
                                    }
                                    TextButton(onClick = { onSelectAllVisible(false) }) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }
                }

                // Empty States or Residual Items List
                if (uiState.savedFolders.isEmpty() && !uiState.isScanningResidual) {
                    item {
                        EmptyResidualStateCard(
                            icon = Icons.Filled.FolderOpen,
                            title = stringResource(R.string.residual_empty_title),
                            body = stringResource(R.string.residual_empty_body),
                            accent = extended.info
                        )
                    }
                } else if (visibleItems.isEmpty() && !uiState.isScanningResidual) {
                    item {
                        EmptyResidualStateCard(
                            icon = Icons.Filled.Verified,
                            title = stringResource(R.string.residual_no_junk_title),
                            body = stringResource(R.string.residual_no_junk_body),
                            accent = extended.healthy
                        )
                    }
                } else {
                    items(
                        items = visibleItems,
                        key = { it.documentUri.toString() }
                    ) { item ->
                        ResidualItemRow(
                            item = item,
                            onToggle = { onToggleItemSelection(item) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            // Sticky Clean Selected Bar
            AnimatedVisibility(visible = selectedItems.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "${selectedItems.size} selected",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatBytes(selectedBytes),
                                style = MonoMetricMedium,
                                color = extended.healthy
                            )
                        }
                        Button(
                            onClick = onDeleteSelected,
                            enabled = !uiState.isDeletingResidual,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("residual_clean_selected_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            if (uiState.isDeletingResidual) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onError
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Removing…")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = stringResource(R.string.residual_clean_selected))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResidualItemRow(
    item: ResidualJunkItem,
    onToggle: () -> Unit
) {
    val extended = PulseTheme.extendedColors
    val (icon, tint) = categoryVisuals(item.category)

    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isSelected) tint.copy(alpha = 0.6f) else extended.subtleBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Checkbox(
                checked = item.isSelected,
                onCheckedChange = { onToggle() }
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.folderDisplayName}/${item.relativePath}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                StatusPill(
                    text = item.category.shortLabel,
                    containerColor = tint.copy(alpha = 0.14f),
                    contentColor = tint
                )
            }
            Text(
                text = if (item.category == ResidualCategory.EMPTY_FOLDER) "Empty" else FormatUtils.formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EmptyResidualStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    accent: Color
) {
    val extended = PulseTheme.extendedColors
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun categoryVisuals(category: ResidualCategory): Pair<ImageVector, Color> {
    val extended = PulseTheme.extendedColors
    return when (category) {
        ResidualCategory.STALE_APK -> Icons.Filled.Android to extended.warning
        ResidualCategory.TEMP_LOG -> Icons.Filled.Description to extended.danger
        ResidualCategory.DUPLICATE_COPY -> Icons.Filled.FileCopy to extended.info
        ResidualCategory.EMPTY_FOLDER -> Icons.Filled.FolderOpen to extended.healthy
        ResidualCategory.LARGE_AGING -> Icons.AutoMirrored.Filled.InsertDriveFile to extended.warning
    }
}
