package com.example.data.repository

import android.net.Uri
import com.example.data.local.OptimizationRecordEntity
import com.example.data.local.PulseDao
import com.example.data.local.RecoveryStepEntity
import com.example.data.local.ScannedFolderEntity
import com.example.data.system.BackgroundAuditResult
import com.example.data.system.BackgroundTaskInspector
import com.example.data.system.BenchmarkResult
import com.example.data.system.DeleteOutcome
import com.example.data.system.DeviceTelemetry
import com.example.data.system.DeviceTelemetryInspector
import com.example.data.system.FolderScanOutcome
import com.example.data.system.RecoveryStepAction
import com.example.data.system.RecoveryStepSpec
import com.example.data.system.ResidualFileScanner
import com.example.data.system.ResidualJunkItem
import com.example.data.system.ResponsivenessBenchmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class PulseRepository(
    private val dao: PulseDao,
    val telemetryInspector: DeviceTelemetryInspector,
    private val residualScanner: ResidualFileScanner,
    private val backgroundInspector: BackgroundTaskInspector,
    private val responsivenessBenchmark: ResponsivenessBenchmark
) {
    val optimizationRecords: Flow<List<OptimizationRecordEntity>> = dao.observeRecords()
    val totalBytesFreed: Flow<Long> = dao.observeTotalBytesFreed()
    val scannedFolders: Flow<List<ScannedFolderEntity>> = dao.observeFolders()

    fun observeRecoverySteps(buildFingerprint: String): Flow<List<RecoveryStepEntity>> =
        dao.observeRecoverySteps(buildFingerprint)

    fun postUpdatePlaybookSteps(): List<RecoveryStepSpec> = listOf(
        RecoveryStepSpec(
            id = "clear_system_cache",
            title = "Purge Stale Post-Update App Caches",
            rationale = "OS updates invalidate old shader & asset caches. Clearing system app cache removes stale bytecode artifacts immediately.",
            actionLabel = "Clear Cache",
            action = RecoveryStepAction.SYSTEM_CACHE
        ),
        RecoveryStepSpec(
            id = "sweep_residual_files",
            title = "Sweep Residual APKs & Temp Files",
            rationale = "Old update packages, temporary logs, and duplicate downloads fragment free storage headroom.",
            actionLabel = "Open Residual",
            action = RecoveryStepAction.OPEN_RESIDUAL
        ),
        RecoveryStepSpec(
            id = "audit_background_apps",
            title = "Restrict Heavy Background Tasks",
            rationale = "After an Android upgrade, apps often run aggressive re-indexing and background sync loops that steal CPU and RAM.",
            actionLabel = "Audit Tasks",
            action = RecoveryStepAction.OPEN_TASKS
        ),
        RecoveryStepSpec(
            id = "battery_limits",
            title = "Inspect Battery & Power Throttling",
            rationale = "Check which apps spiked in battery/background wakeups since your update and set non-essential apps to Restricted.",
            actionLabel = "Battery Usage",
            action = RecoveryStepAction.BATTERY_SETTINGS
        ),
        RecoveryStepSpec(
            id = "display_responsiveness",
            title = "Verify Refresh Rate & Animations",
            rationale = "Some OS updates reset high refresh rates or display smoothness settings. Confirm your preferred display speed.",
            actionLabel = "Display Settings",
            action = RecoveryStepAction.DISPLAY_SETTINGS
        ),
        RecoveryStepSpec(
            id = "uptime_reboot_check",
            title = "Complete Final Reboot Cycle",
            rationale = "If your phone hasn't been restarted since installing the update, one clean reboot finishes background ART optimization.",
            actionLabel = "Mark Verified",
            action = RecoveryStepAction.UPTIME_CHECK
        )
    )

    suspend fun collectTelemetry(latestBenchmark: BenchmarkResult?): DeviceTelemetry =
        withContext(Dispatchers.IO) {
            telemetryInspector.collectTelemetry(latestBenchmark)
        }

    suspend fun runResponsivenessBenchmark(): BenchmarkResult {
        val result = responsivenessBenchmark.runFrameBenchmark()
        val osVersion = "Android ${telemetryInspector.readOsUpdateInfo().androidVersion}"
        dao.insertRecord(
            OptimizationRecordEntity(
                actionType = "SPEED_BENCHMARK",
                title = "Frame Speed Check (${result.score}/100)",
                detail = "${result.avgFps} FPS avg • ${result.jankyFramePercent}% jank • p95 ${result.p95FrameMs}ms",
                bytesFreed = 0L,
                itemsCleaned = result.sampledFrames,
                responsivenessScore = result.score,
                osVersion = osVersion
            )
        )
        return result
    }

    suspend fun cleanAppCache(): Pair<Long, Int> = withContext(Dispatchers.IO) {
        val result = telemetryInspector.cleanAppSandboxCache()
        val osVersion = "Android ${telemetryInspector.readOsUpdateInfo().androidVersion}"
        dao.insertRecord(
            OptimizationRecordEntity(
                actionType = "APP_CACHE",
                title = "App Cache Swept",
                detail = "Cleared ${result.second} temporary cache files inside app sandbox.",
                bytesFreed = result.first,
                itemsCleaned = result.second,
                osVersion = osVersion
            )
        )
        result
    }

    suspend fun logSystemCacheTriggered(freeBytesBefore: Long, freeBytesAfter: Long) {
        val delta = (freeBytesAfter - freeBytesBefore).coerceAtLeast(0L)
        val osVersion = "Android ${telemetryInspector.readOsUpdateInfo().androidVersion}"
        dao.insertRecord(
            OptimizationRecordEntity(
                actionType = "SYSTEM_CACHE",
                title = "System Cache Cleanup",
                detail = if (delta > 0L) {
                    "Android system cache cleaner reclaimed storage across installed apps."
                } else {
                    "Opened Android system cache cleanup dialog."
                },
                bytesFreed = delta,
                itemsCleaned = if (delta > 0L) 1 else 0,
                osVersion = osVersion
            )
        )
    }

    suspend fun addAndScanFolder(treeUri: Uri): FolderScanOutcome = withContext(Dispatchers.IO) {
        val displayName = residualScanner.resolveTreeDisplayName(treeUri)
        val outcome = residualScanner.scanFolder(treeUri, displayName)
        if (outcome.permissionValid) {
            dao.upsertFolder(
                ScannedFolderEntity(
                    treeUri = treeUri.toString(),
                    displayName = displayName,
                    lastScannedAt = System.currentTimeMillis(),
                    lastJunkBytes = outcome.items.sumOf { it.sizeBytes },
                    lastJunkCount = outcome.items.size
                )
            )
        }
        outcome
    }

    suspend fun rescanAllSavedFolders(): List<FolderScanOutcome> = withContext(Dispatchers.IO) {
        val folders = dao.getFoldersOnce()
        folders.map { folder ->
            val outcome = residualScanner.scanFolder(Uri.parse(folder.treeUri), folder.displayName)
            if (outcome.permissionValid) {
                dao.upsertFolder(
                    folder.copy(
                        lastScannedAt = System.currentTimeMillis(),
                        lastJunkBytes = outcome.items.sumOf { it.sizeBytes },
                        lastJunkCount = outcome.items.size
                    )
                )
            }
            outcome
        }
    }

    suspend fun removeSavedFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.deleteFolder(treeUri)
    }

    suspend fun deleteResidualItems(items: List<ResidualJunkItem>): DeleteOutcome =
        withContext(Dispatchers.IO) {
            val outcome = residualScanner.deleteItems(items)
            if (outcome.deletedCount > 0) {
                val osVersion = "Android ${telemetryInspector.readOsUpdateInfo().androidVersion}"
                dao.insertRecord(
                    OptimizationRecordEntity(
                        actionType = "RESIDUAL_SWEEP",
                        title = "Residual Junk Removed",
                        detail = "Removed ${outcome.deletedCount} residual files/folders via SAF.",
                        bytesFreed = outcome.bytesFreed,
                        itemsCleaned = outcome.deletedCount,
                        osVersion = osVersion
                    )
                )
            }
            outcome
        }

    suspend fun auditBackgroundTasks(): BackgroundAuditResult = withContext(Dispatchers.IO) {
        backgroundInspector.inspectBackgroundTasks()
    }

    suspend fun setRecoveryStepCompleted(
        buildFingerprint: String,
        stepId: String,
        completed: Boolean
    ) {
        dao.upsertRecoveryStep(
            RecoveryStepEntity(
                stepKey = "${buildFingerprint}_$stepId",
                buildFingerprint = buildFingerprint,
                stepId = stepId,
                isCompleted = completed,
                completedAt = if (completed) System.currentTimeMillis() else 0L
            )
        )
    }

    suspend fun clearHistory() {
        dao.clearRecords()
    }
}
