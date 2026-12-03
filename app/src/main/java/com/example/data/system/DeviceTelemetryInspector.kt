package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.Settings
import java.io.File
import kotlin.math.roundToInt

class DeviceTelemetryInspector(private val context: Context) {

    fun collectTelemetry(latestBenchmark: BenchmarkResult? = null): DeviceTelemetry {
        val storage = readStorageMetrics()
        val ram = readRamMetrics()
        val thermal = readThermalMetrics()
        val osInfo = readOsUpdateInfo()
        val animationScale = readAnimationScale()
        val score = computeHealthScore(storage, ram, thermal, osInfo, latestBenchmark)
        val headline = when {
            score >= 85 -> "Peak Responsiveness"
            score >= 68 -> "Healthy — Minor Cache Buildup"
            score >= 50 -> "Optimization Recommended"
            else -> "Heavy Load — Cleanup Advised"
        }
        return DeviceTelemetry(
            storage = storage,
            ram = ram,
            thermal = thermal,
            osInfo = osInfo,
            animationScale = animationScale,
            healthScore = score,
            statusHeadline = headline,
            supportsSystemCacheDialog = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        )
    }

    fun readOsUpdateInfo(): OsUpdateInfo {
        val patch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH.ifBlank { "Unknown" }
        } else {
            "N/A"
        }
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = if (Build.MODEL.startsWith(manufacturer, ignoreCase = true)) {
            Build.MODEL
        } else {
            "$manufacturer ${Build.MODEL}"
        }
        return OsUpdateInfo(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = patch,
            buildDisplay = Build.DISPLAY ?: Build.ID,
            buildFingerprint = Build.FINGERPRINT ?: "unknown_build",
            deviceModel = model,
            uptimeMillis = SystemClock.elapsedRealtime()
        )
    }

    fun readStorageMetrics(): StorageMetrics {
        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        val total = statFs.totalBytes
        val free = statFs.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        val appCache = calculateDirectorySize(context.cacheDir) +
            calculateDirectorySize(context.codeCacheDir) +
            (context.externalCacheDir?.let { calculateDirectorySize(it) } ?: 0L)
        return StorageMetrics(
            totalBytes = total,
            freeBytes = free,
            usedBytes = used,
            appCacheBytes = appCache
        )
    }

    fun readRamMetrics(): RamMetrics {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        val used = (info.totalMem - info.availMem).coerceAtLeast(0L)
        return RamMetrics(
            totalBytes = info.totalMem,
            availableBytes = info.availMem,
            usedBytes = used,
            isLowMemory = info.lowMemory,
            lowMemoryThresholdBytes = info.threshold
        )
    }

    fun readThermalMetrics(): ThermalMetrics {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isPowerSave = powerManager.isPowerSaveMode

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (rawTemp != null && rawTemp > 0) rawTemp / 10f else null
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val thermalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> ThermalLevel.COOL
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalLevel.WARM
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalLevel.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalLevel.HIGH
                else -> ThermalLevel.CRITICAL
            }
        } else {
            when {
                tempC == null -> ThermalLevel.COOL
                tempC < 34f -> ThermalLevel.COOL
                tempC < 38.5f -> ThermalLevel.WARM
                tempC < 42f -> ThermalLevel.MODERATE
                else -> ThermalLevel.HIGH
            }
        }

        return ThermalMetrics(
            thermalLevel = thermalLevel,
            batteryTempCelsius = tempC,
            batteryLevelPercent = batteryPct,
            isCharging = isCharging,
            isPowerSaveMode = isPowerSave
        )
    }

    fun readAnimationScale(): AnimationScaleInfo {
        val cr = context.contentResolver
        val window = runCatching {
            Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE, 1f)
        }.getOrDefault(1f)
        val transition = runCatching {
            Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        }.getOrDefault(1f)
        val animator = runCatching {
            Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return AnimationScaleInfo(
            windowScale = window,
            transitionScale = transition,
            animatorScale = animator
        )
    }

    /**
     * Clears this application's internal and external cache directories and returns
     * exact bytes reclaimed and count of deleted files.
     */
    fun cleanAppSandboxCache(): Pair<Long, Int> {
        val dirs = listOfNotNull(context.cacheDir, context.externalCacheDir)
        var freedBytes = 0L
        var deletedCount = 0
        for (dir in dirs) {
            val (bytes, count) = deleteChildrenRecursively(dir)
            freedBytes += bytes
            deletedCount += count
        }
        return freedBytes to deletedCount
    }

    fun createClearSystemCacheIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(StorageManager.ACTION_CLEAR_APP_CACHE)
        } else {
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        }
    }

    fun createStorageManagerIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            Intent(StorageManager.ACTION_MANAGE_STORAGE)
        } else {
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        }
    }

    fun createUsageAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    fun createAppDetailsIntent(packageName: String): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
    }

    fun createBatteryUsageIntent(): Intent {
        val powerIntent = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        return if (powerIntent.resolveActivity(context.packageManager) != null) {
            powerIntent
        } else {
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        }
    }

    fun createManageAppsIntent(): Intent = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)

    fun createDisplaySettingsIntent(): Intent = Intent(Settings.ACTION_DISPLAY_SETTINGS)

    fun createDeviceInfoIntent(): Intent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)

    private fun computeHealthScore(
        storage: StorageMetrics,
        ram: RamMetrics,
        thermal: ThermalMetrics,
        osInfo: OsUpdateInfo,
        benchmark: BenchmarkResult?
    ): Int {
        // Storage headroom (max 30 points): Android slows down noticeably below 15% free storage
        val storageScore = when {
            storage.freePercent >= 25 -> 30
            storage.freePercent >= 15 -> 24
            storage.freePercent >= 10 -> 17
            storage.freePercent >= 5 -> 10
            else -> 4
        }

        // Available RAM headroom (max 30 points)
        val ramScore = when {
            ram.isLowMemory -> 6
            ram.availablePercent >= 35 -> 30
            ram.availablePercent >= 22 -> 24
            ram.availablePercent >= 12 -> 16
            else -> 9
        }

        // Thermal state (max 20 points)
        val thermalScore = when (thermal.thermalLevel) {
            ThermalLevel.COOL -> 20
            ThermalLevel.WARM -> 16
            ThermalLevel.MODERATE -> 10
            ThermalLevel.HIGH -> 5
            ThermalLevel.CRITICAL -> 0
        }

        // Frame fluidity or uptime baseline (max 20 points)
        val fluidityScore = if (benchmark != null) {
            (benchmark.score * 0.20f).roundToInt().coerceIn(0, 20)
        } else {
            when {
                osInfo.uptimeHours <= 48 -> 18
                osInfo.uptimeHours <= 120 -> 14
                else -> 9
            }
        }

        return (storageScore + ramScore + thermalScore + fluidityScore).coerceIn(10, 100)
    }

    private fun calculateDirectorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var size = 0L
        dir.listFiles()?.forEach { child ->
            size += if (child.isDirectory) calculateDirectorySize(child) else child.length()
        }
        return size
    }

    private fun deleteChildrenRecursively(dir: File): Pair<Long, Int> {
        var bytes = 0L
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val (subBytes, subCount) = deleteChildrenRecursively(child)
                bytes += subBytes
                count += subCount
                if (child.delete()) {
                    count += 1
                }
            } else {
                val len = child.length()
                if (child.delete()) {
                    bytes += len
                    count += 1
                }
            }
        }
        return bytes to count
    }
}
