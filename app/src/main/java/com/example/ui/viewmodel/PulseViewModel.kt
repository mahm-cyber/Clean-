package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.OptimizationRecordEntity
import com.example.data.local.PulseDatabase
import com.example.data.local.ScannedFolderEntity
import com.example.data.repository.PulseRepository
import com.example.data.system.ActivityTier
import com.example.data.system.BackgroundTaskInspector
import com.example.data.system.BenchmarkResult
import com.example.data.system.DeviceTelemetry
import com.example.data.system.DeviceTelemetryInspector
import com.example.data.system.InstalledAppTask
import com.example.data.system.RecoveryStepSpec
import com.example.data.system.ResidualCategory
import com.example.data.system.ResidualFileScanner
import com.example.data.system.ResidualJunkItem
import com.example.data.system.ResponsivenessBenchmark
import com.example.data.system.UpdatedSystemApp
import com.example.ui.components.FormatUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TaskFilter(val label: String) {
    ALL("All Apps"),
    ACTIVE("Active 24h"),
    HEAVY("Heavy Load"),
    SECURITY("Security Review")
}

data class PulseUiState(
    val isDarkTheme: Boolean = true,
    val isRefreshingTelemetry: Boolean = true,
    val telemetry: DeviceTelemetry? = null,
    val isBenchmarkRunning: Boolean = false,
    val latestBenchmark: BenchmarkResult? = null,
    val isCleaningCache: Boolean = false,

    // Residual file scanner
    val savedFolders: List<ScannedFolderEntity> = emptyList(),
    val residualItems: List<ResidualJunkItem> = emptyList(),
    val selectedCategoryFilter: ResidualCategory? = null,
    val isScanningResidual: Boolean = false,
    val isDeletingResidual: Boolean = false,
    val lastScannedFileCount: Int = 0,

    // Background task & security auditor
    val hasUsageAccess: Boolean = false,
    val isAuditingTasks: Boolean = false,
    val backgroundApps: List<InstalledAppTask> = emptyList(),
    val updatedSystemApps: List<UpdatedSystemApp> = emptyList(),
    val activeApps24h: Int = 0,
    val heavyAppsCount: Int = 0,
    val reviewSecurityCount: Int = 0,
    val taskFilter: TaskFilter = TaskFilter.ALL,
    val taskSearchQuery: String = "",

    // Post-Update Recovery & History
    val recoverySteps: List<RecoveryStepSpec> = emptyList(),
    val completedStepIds: Set<String> = emptySet(),
    val optimizationHistory: List<OptimizationRecordEntity> = emptyList(),
    val totalBytesFreed: Long = 0L
) {
    val selectedResidualItems: List<ResidualJunkItem>
        get() = residualItems.filter { it.isSelected }

    val selectedResidualBytes: Long
        get() = selectedResidualItems.sumOf { it.sizeBytes }

    val filteredResidualItems: List<ResidualJunkItem>
        get() = if (selectedCategoryFilter == null) {
            residualItems
        } else {
            residualItems.filter { it.category == selectedCategoryFilter }
        }

    val filteredBackgroundApps: List<InstalledAppTask>
        get() {
            val byFilter = when (taskFilter) {
                TaskFilter.ALL -> backgroundApps
                TaskFilter.ACTIVE -> backgroundApps.filter { it.activityTier != ActivityTier.IDLE }
                TaskFilter.HEAVY -> backgroundApps.filter { it.activityTier == ActivityTier.HEAVY }
                TaskFilter.SECURITY -> backgroundApps.filter { it.needsSecurityReview }
            }
            val query = taskSearchQuery.trim()
            return if (query.isEmpty()) {
                byFilter
            } else {
                byFilter.filter {
                    it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
                }
            }
        }
}

class PulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PulseRepository

    private val _uiState = MutableStateFlow(PulseUiState())
    val uiState: StateFlow<PulseUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var pendingSystemCacheFreeBytes: Long? = null

    init {
        val db = PulseDatabase.getInstance(application)
        val telemetryInspector = DeviceTelemetryInspector(application)
        repository = PulseRepository(
            dao = db.pulseDao(),
            telemetryInspector = telemetryInspector,
            residualScanner = ResidualFileScanner(application),
            backgroundInspector = BackgroundTaskInspector(application),
            responsivenessBenchmark = ResponsivenessBenchmark()
        )

        val fingerprint = telemetryInspector.readOsUpdateInfo().buildFingerprint
        _uiState.update { it.copy(recoverySteps = repository.postUpdatePlaybookSteps()) }

        observeDatabaseStreams(fingerprint)
        refreshAll()
    }

    private fun observeDatabaseStreams(buildFingerprint: String) {
        viewModelScope.launch {
            repository.optimizationRecords.collect { records ->
                _uiState.update { it.copy(optimizationHistory = records) }
            }
        }
        viewModelScope.launch {
            repository.totalBytesFreed.collect { bytes ->
                _uiState.update { it.copy(totalBytesFreed = bytes) }
            }
        }
        viewModelScope.launch {
            repository.scannedFolders.collect { folders ->
                _uiState.update { it.copy(savedFolders = folders) }
            }
        }
        viewModelScope.launch {
            repository.observeRecoverySteps(buildFingerprint).collect { steps ->
                val completed = steps.filter { it.isCompleted }.map { it.stepId }.toSet()
                _uiState.update { it.copy(completedStepIds = completed) }
            }
        }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun refreshAll() {
        refreshTelemetry()
        auditBackgroundTasks()
        rescanAllFoldersSilently()
    }

    fun onAppResumed() {
        val beforeBytes = pendingSystemCacheFreeBytes
        if (beforeBytes != null) {
            pendingSystemCacheFreeBytes = null
            viewModelScope.launch {
                val updated = repository.collectTelemetry(_uiState.value.latestBenchmark)
                val afterBytes = updated.storage.freeBytes
                repository.logSystemCacheTriggered(beforeBytes, afterBytes)
                val fingerprint = updated.osInfo.buildFingerprint
                repository.setRecoveryStepCompleted(fingerprint, "clear_system_cache", true)
                _uiState.update { it.copy(telemetry = updated, isRefreshingTelemetry = false) }
                val reclaimed = (afterBytes - beforeBytes).coerceAtLeast(0L)
                if (reclaimed > 0L) {
                    _messages.tryEmit("System cache cleared — ${FormatUtils.formatBytes(reclaimed)} reclaimed")
                } else {
                    _messages.tryEmit("System storage telemetry refreshed")
                }
            }
        } else {
            refreshTelemetry()
        }
        auditBackgroundTasks()
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingTelemetry = true) }
            val telemetry = repository.collectTelemetry(_uiState.value.latestBenchmark)
            _uiState.update { it.copy(telemetry = telemetry, isRefreshingTelemetry = false) }
        }
    }

    fun runResponsivenessBenchmark() {
        if (_uiState.value.isBenchmarkRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBenchmarkRunning = true) }
            val result = repository.runResponsivenessBenchmark()
            val updatedTelemetry = repository.collectTelemetry(result)
            _uiState.update {
                it.copy(
                    isBenchmarkRunning = false,
                    latestBenchmark = result,
                    telemetry = updatedTelemetry
                )
            }
            _messages.tryEmit("Speed test complete: ${result.avgFps} FPS • Score ${result.score}/100")
        }
    }

    fun cleanAppSandboxCache() {
        if (_uiState.value.isCleaningCache) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCleaningCache = true) }
            val (freedBytes, deletedCount) = repository.cleanAppCache()
            val updated = repository.collectTelemetry(_uiState.value.latestBenchmark)
            _uiState.update { it.copy(isCleaningCache = false, telemetry = updated) }
            val msg = if (deletedCount > 0) {
                "Swept $deletedCount app cache files (${FormatUtils.formatBytes(freedBytes)})"
            } else {
                "App cache is already spotless"
            }
            _messages.tryEmit(msg)
        }
    }

    fun prepareSystemCacheIntent(): Intent {
        pendingSystemCacheFreeBytes = _uiState.value.telemetry?.storage?.freeBytes
            ?: repository.telemetryInspector.readStorageMetrics().freeBytes
        return repository.telemetryInspector.createClearSystemCacheIntent()
    }

    fun createStorageManagerIntent(): Intent = repository.telemetryInspector.createStorageManagerIntent()
    fun createUsageAccessIntent(): Intent = repository.telemetryInspector.createUsageAccessSettingsIntent()
    fun createAppDetailsIntent(packageName: String): Intent =
        repository.telemetryInspector.createAppDetailsIntent(packageName)

    fun createBatteryUsageIntent(): Intent = repository.telemetryInspector.createBatteryUsageIntent()
    fun createManageAppsIntent(): Intent = repository.telemetryInspector.createManageAppsIntent()
    fun createDisplaySettingsIntent(): Intent = repository.telemetryInspector.createDisplaySettingsIntent()
    fun createDeviceInfoIntent(): Intent = repository.telemetryInspector.createDeviceInfoIntent()

    fun onFolderSelected(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningResidual = true) }
            val outcome = repository.addAndScanFolder(treeUri)
            if (!outcome.permissionValid) {
                _uiState.update { it.copy(isScanningResidual = false) }
                _messages.tryEmit("Could not read selected folder. Please try again.")
                return@launch
            }
            val merged = (_uiState.value.residualItems.filterNot { it.folderTreeUri == outcome.treeUri } + outcome.items)
                .sortedWith(
                    compareBy<ResidualJunkItem> { it.category.ordinal }
                        .thenByDescending { it.sizeBytes }
                )
            _uiState.update {
                it.copy(
                    isScanningResidual = false,
                    residualItems = merged,
                    lastScannedFileCount = outcome.totalScannedFiles
                )
            }
            val msg = if (outcome.items.isNotEmpty()) {
                "Found ${outcome.items.size} residual items in ${outcome.displayName}"
            } else {
                "Scanned ${outcome.totalScannedFiles} files in ${outcome.displayName} — no junk found"
            }
            _messages.tryEmit(msg)
        }
    }

    fun rescanAllFolders() {
        if (_uiState.value.isScanningResidual) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningResidual = true) }
            val outcomes = repository.rescanAllSavedFolders()
            val allItems = outcomes.flatMap { it.items }
                .sortedWith(
                    compareBy<ResidualJunkItem> { it.category.ordinal }
                        .thenByDescending { it.sizeBytes }
                )
            val totalScanned = outcomes.sumOf { it.totalScannedFiles }
            _uiState.update {
                it.copy(
                    isScanningResidual = false,
                    residualItems = allItems,
                    lastScannedFileCount = totalScanned
                )
            }
            if (outcomes.isNotEmpty()) {
                _messages.tryEmit("Rescanned ${outcomes.size} folder(s): ${allItems.size} residual items found")
            }
        }
    }

    private fun rescanAllFoldersSilently() {
        viewModelScope.launch {
            val outcomes = repository.rescanAllSavedFolders()
            if (outcomes.isEmpty()) return@launch
            val allItems = outcomes.flatMap { it.items }
                .sortedWith(
                    compareBy<ResidualJunkItem> { it.category.ordinal }
                        .thenByDescending { it.sizeBytes }
                )
            _uiState.update {
                it.copy(
                    residualItems = allItems,
                    lastScannedFileCount = outcomes.sumOf { o -> o.totalScannedFiles }
                )
            }
        }
    }

    fun removeSavedFolder(treeUri: String) {
        viewModelScope.launch {
            repository.removeSavedFolder(treeUri)
            _uiState.update { state ->
                state.copy(residualItems = state.residualItems.filterNot { it.folderTreeUri == treeUri })
            }
            _messages.tryEmit("Removed folder from residual scanner")
        }
    }

    fun setCategoryFilter(category: ResidualCategory?) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun toggleResidualItemSelection(documentUri: Uri) {
        _uiState.update { state ->
            state.copy(
                residualItems = state.residualItems.map { item ->
                    if (item.documentUri == documentUri) item.copy(isSelected = !item.isSelected) else item
                }
            )
        }
    }

    fun selectAllVisibleResidual(select: Boolean) {
        val filter = _uiState.value.selectedCategoryFilter
        _uiState.update { state ->
            state.copy(
                residualItems = state.residualItems.map { item ->
                    if (filter == null || item.category == filter) item.copy(isSelected = select) else item
                }
            )
        }
    }

    fun deleteSelectedResidualItems() {
        val selected = _uiState.value.selectedResidualItems
        if (selected.isEmpty() || _uiState.value.isDeletingResidual) return

        viewModelScope.launch {
            _uiState.update { it.copy(isDeletingResidual = true) }
            val outcome = repository.deleteResidualItems(selected)
            val outcomes = repository.rescanAllSavedFolders()
            val remaining = outcomes.flatMap { it.items }
                .sortedWith(
                    compareBy<ResidualJunkItem> { it.category.ordinal }
                        .thenByDescending { it.sizeBytes }
                )
            val updatedTelemetry = repository.collectTelemetry(_uiState.value.latestBenchmark)
            if (outcome.deletedCount > 0) {
                repository.setRecoveryStepCompleted(
                    updatedTelemetry.osInfo.buildFingerprint,
                    "sweep_residual_files",
                    true
                )
            }
            _uiState.update {
                it.copy(
                    isDeletingResidual = false,
                    residualItems = remaining,
                    telemetry = updatedTelemetry
                )
            }
            val msg = when {
                outcome.deletedCount > 0 && outcome.failedCount == 0 ->
                    "Cleaned ${outcome.deletedCount} residual items (${FormatUtils.formatBytes(outcome.bytesFreed)})"
                outcome.deletedCount > 0 ->
                    "Cleaned ${outcome.deletedCount} items (${FormatUtils.formatBytes(outcome.bytesFreed)}), ${outcome.failedCount} skipped by OS"
                else ->
                    "Android blocked deletion of selected items. Try re-selecting the folder."
            }
            _messages.tryEmit(msg)
        }
    }

    fun auditBackgroundTasks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuditingTasks = true) }
            val result = repository.auditBackgroundTasks()
            _uiState.update {
                it.copy(
                    isAuditingTasks = false,
                    hasUsageAccess = result.hasUsageAccess,
                    backgroundApps = result.apps,
                    updatedSystemApps = result.updatedSystemApps,
                    activeApps24h = result.activeLast24hCount,
                    heavyAppsCount = result.heavyAppCount,
                    reviewSecurityCount = result.reviewSecurityCount
                )
            }
        }
    }

    fun setTaskFilter(filter: TaskFilter) {
        _uiState.update { it.copy(taskFilter = filter) }
    }

    fun setTaskSearchQuery(query: String) {
        _uiState.update { it.copy(taskSearchQuery = query) }
    }

    fun toggleRecoveryStep(stepId: String) {
        val fingerprint = _uiState.value.telemetry?.osInfo?.buildFingerprint
            ?: repository.telemetryInspector.readOsUpdateInfo().buildFingerprint
        val currentlyCompleted = stepId in _uiState.value.completedStepIds
        viewModelScope.launch {
            repository.setRecoveryStepCompleted(fingerprint, stepId, !currentlyCompleted)
        }
    }

    fun markRecoveryStepCompleted(stepId: String) {
        val fingerprint = _uiState.value.telemetry?.osInfo?.buildFingerprint
            ?: repository.telemetryInspector.readOsUpdateInfo().buildFingerprint
        viewModelScope.launch {
            repository.setRecoveryStepCompleted(fingerprint, stepId, true)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _messages.tryEmit("Optimization log cleared")
        }
    }
}
