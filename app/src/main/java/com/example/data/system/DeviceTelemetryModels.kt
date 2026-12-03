package com.example.data.system

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap

data class StorageMetrics(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long,
    val appCacheBytes: Long
) {
    val usedRatio: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val freePercent: Int
        get() = if (totalBytes > 0L) ((freeBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0
}

data class RamMetrics(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val isLowMemory: Boolean,
    val lowMemoryThresholdBytes: Long
) {
    val usedRatio: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val availablePercent: Int
        get() = if (totalBytes > 0L) ((availableBytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0
}

enum class ThermalLevel(val label: String, val severity: Int) {
    COOL("Cool", 0),
    WARM("Light Warmth", 1),
    MODERATE("Moderate Load", 2),
    HIGH("Thermal Throttling", 3),
    CRITICAL("Critical Heat", 4)
}

data class ThermalMetrics(
    val thermalLevel: ThermalLevel,
    val batteryTempCelsius: Float?,
    val batteryLevelPercent: Int,
    val isCharging: Boolean,
    val isPowerSaveMode: Boolean
)

data class OsUpdateInfo(
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: String,
    val buildDisplay: String,
    val buildFingerprint: String,
    val deviceModel: String,
    val uptimeMillis: Long
) {
    val uptimeHours: Long
        get() = uptimeMillis / (1000L * 60L * 60L)
}

data class AnimationScaleInfo(
    val windowScale: Float,
    val transitionScale: Float,
    val animatorScale: Float
) {
    val isSnappy: Boolean
        get() = windowScale <= 0.5f && transitionScale <= 0.5f && animatorScale <= 0.5f
}

data class BenchmarkResult(
    val avgFps: Float,
    val jankyFramePercent: Float,
    val p95FrameMs: Float,
    val sampledFrames: Int,
    val score: Int,
    val timestamp: Long = System.currentTimeMillis()
)

data class DeviceTelemetry(
    val storage: StorageMetrics,
    val ram: RamMetrics,
    val thermal: ThermalMetrics,
    val osInfo: OsUpdateInfo,
    val animationScale: AnimationScaleInfo,
    val healthScore: Int,
    val statusHeadline: String,
    val supportsSystemCacheDialog: Boolean,
    val lastRefreshedAt: Long = System.currentTimeMillis()
)

enum class ResidualCategory(
    val title: String,
    val shortLabel: String,
    val description: String,
    val defaultSelected: Boolean
) {
    STALE_APK(
        title = "Stale APK Installers",
        shortLabel = "APKs",
        description = "Leftover installation packages remaining after app or OS updates.",
        defaultSelected = true
    ),
    TEMP_LOG(
        title = "Temp & Log Remnants",
        shortLabel = "Temp/Logs",
        description = "Temporary downloads, crash dumps, and .tmp/.log/.bak files.",
        defaultSelected = true
    ),
    DUPLICATE_COPY(
        title = "Duplicate Copies",
        shortLabel = "Duplicates",
        description = "Re-downloaded copies such as file (1).pdf or item (2).zip.",
        defaultSelected = true
    ),
    EMPTY_FOLDER(
        title = "Empty Residual Folders",
        shortLabel = "Empty Dirs",
        description = "Zero-file folders left behind after uninstalls or update sweeps.",
        defaultSelected = true
    ),
    LARGE_AGING(
        title = "Large Aging Files",
        shortLabel = "Large >25MB",
        description = "Files over 25 MB untouched for 30+ days. Review before removing.",
        defaultSelected = false
    )
}

data class ResidualJunkItem(
    val documentUri: Uri,
    val folderTreeUri: String,
    val folderDisplayName: String,
    val name: String,
    val relativePath: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val category: ResidualCategory,
    val depth: Int,
    val isSelected: Boolean = category.defaultSelected
)

enum class ActivityTier(val label: String) {
    HEAVY("Heavy Load"),
    ACTIVE("Active 24h"),
    IDLE("Idle / Standby")
}

data class InstalledAppTask(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val icon: ImageBitmap?,
    val foregroundTime24hMillis: Long,
    val lastUsedTimestamp: Long,
    val wakeEventCount24h: Int,
    val activityTier: ActivityTier,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean = false,
    val isSideloaded: Boolean = false,
    val installerLabel: String = "",
    val riskSignals: List<String> = emptyList()
) {
    val needsSecurityReview: Boolean
        get() = !isSystemApp && (isSideloaded || riskSignals.isNotEmpty())
}

data class UpdatedSystemApp(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val icon: ImageBitmap?,
    val updateApkBytes: Long,
    val lastUpdatedTime: Long
)

enum class RecoveryStepAction {
    SYSTEM_CACHE,
    OPEN_RESIDUAL,
    OPEN_TASKS,
    BATTERY_SETTINGS,
    DISPLAY_SETTINGS,
    UPTIME_CHECK
}

data class RecoveryStepSpec(
    val id: String,
    val title: String,
    val rationale: String,
    val actionLabel: String,
    val action: RecoveryStepAction
)
