package com.example.data.system

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.io.File

data class BackgroundAuditResult(
    val hasUsageAccess: Boolean,
    val apps: List<InstalledAppTask>,
    val updatedSystemApps: List<UpdatedSystemApp>,
    val activeLast24hCount: Int,
    val heavyAppCount: Int,
    val reviewSecurityCount: Int
)

class BackgroundTaskInspector(private val context: Context) {

    companion object {
        private val TRUSTED_STORE_INSTALLERS = setOf(
            "com.android.vending",
            "com.sec.android.app.samsungapps",
            "com.xiaomi.mipicks",
            "com.huawei.appmarket",
            "com.oppo.market",
            "com.heytap.market",
            "com.vivo.appstore",
            "com.amazon.venezia"
        )

        private val EXTRA_SYSTEM_CANDIDATES = listOf(
            "com.google.android.webview",
            "com.android.chrome",
            "com.google.android.gms",
            "com.google.android.googlequicksearchbox",
            "com.google.android.youtube",
            "com.google.android.apps.photos",
            "com.google.android.apps.maps",
            "com.google.android.gm"
        )
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun inspectBackgroundTasks(): BackgroundAuditResult {
        val pm = context.packageManager
        val hasUsage = hasUsageStatsPermission()
        val now = System.currentTimeMillis()
        val windowStart = now - 24L * 60L * 60L * 1000L

        val usageByPackage = mutableMapOf<String, Pair<Long, Long>>() // fgTimeMs to lastUsed
        val wakeCounts = mutableMapOf<String, Int>()

        if (hasUsage) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            runCatching {
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, windowStart, now)
                stats?.forEach { stat ->
                    val existing = usageByPackage[stat.packageName]
                    val totalFg = (existing?.first ?: 0L) + stat.totalTimeInForeground
                    val lastUsed = maxOf(existing?.second ?: 0L, stat.lastTimeUsed)
                    usageByPackage[stat.packageName] = totalFg to lastUsed
                }
            }
            runCatching {
                val events = usm.queryEvents(windowStart, now)
                val event = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val pkg = event.packageName ?: continue
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.FOREGROUND_SERVICE_START ||
                        event.eventType == UsageEvents.Event.USER_INTERACTION
                    ) {
                        wakeCounts[pkg] = (wakeCounts[pkg] ?: 0) + 1
                    }
                }
            }
        }

        // Play-policy compliant query for user-launchable apps via <queries> MAIN/LAUNCHER
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val uniquePackages = linkedMapOf<String, ApplicationInfo>()

        for (info in resolved) {
            val appInfo = info.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName
            if (pkg == context.packageName) continue
            if (!uniquePackages.containsKey(pkg)) {
                uniquePackages[pkg] = appInfo
            }
        }

        // Also check explicitly declared key system packages (e.g., WebView, Google Play Services)
        val updatedSystemCandidates = linkedMapOf<String, ApplicationInfo>()
        uniquePackages.forEach { (pkg, info) ->
            if ((info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                updatedSystemCandidates[pkg] = info
            }
        }
        for (pkg in EXTRA_SYSTEM_CANDIDATES) {
            if (!updatedSystemCandidates.containsKey(pkg)) {
                val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
                if ((info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                    updatedSystemCandidates[pkg] = info
                }
            }
        }

        val tasks = uniquePackages.values.map { appInfo ->
            val pkg = appInfo.packageName
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val pkgInfo = runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }.getOrNull()
            val version = pkgInfo?.versionName ?: ""
            val iconBitmap = runCatching {
                pm.getApplicationIcon(appInfo).toBitmap(width = 72, height = 72).asImageBitmap()
            }.getOrNull()

            val usage = usageByPackage[pkg]
            val fgMillis = usage?.first ?: 0L
            val lastUsed = usage?.second ?: 0L
            val wakes = wakeCounts[pkg] ?: 0
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            val installerPkg = resolveInstallerPackage(pm, pkg)
            val isSideloaded = !isSystem && (installerPkg == null || installerPkg !in TRUSTED_STORE_INSTALLERS)
            val installerLabel = formatInstallerLabel(installerPkg, isSystem)
            val riskSignals = if (!isSystem) detectGrantedRiskSignals(pkgInfo, isSideloaded) else emptyList()

            val tier = when {
                fgMillis >= 30L * 60L * 1000L || wakes >= 25 -> ActivityTier.HEAVY
                fgMillis > 0L || wakes > 0 || (lastUsed >= windowStart) -> ActivityTier.ACTIVE
                else -> ActivityTier.IDLE
            }

            InstalledAppTask(
                packageName = pkg,
                appName = label,
                versionName = version,
                icon = iconBitmap,
                foregroundTime24hMillis = fgMillis,
                lastUsedTimestamp = lastUsed,
                wakeEventCount24h = wakes,
                activityTier = tier,
                isSystemApp = isSystem,
                isUpdatedSystemApp = isUpdatedSystem,
                isSideloaded = isSideloaded,
                installerLabel = installerLabel,
                riskSignals = riskSignals
            )
        }.sortedWith(
            compareBy<InstalledAppTask> { it.activityTier.ordinal }
                .thenByDescending { it.foregroundTime24hMillis }
                .thenByDescending { it.wakeEventCount24h }
                .thenBy { it.appName.lowercase() }
        )

        val updatedSystemApps = updatedSystemCandidates.values.map { appInfo ->
            val pkg = appInfo.packageName
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
            val version = pkgInfo?.versionName ?: ""
            val lastUpdated = pkgInfo?.lastUpdateTime ?: 0L
            val iconBitmap = runCatching {
                pm.getApplicationIcon(appInfo).toBitmap(width = 72, height = 72).asImageBitmap()
            }.getOrNull()
            val apkSize = calculateInstalledApkBytes(appInfo)

            UpdatedSystemApp(
                packageName = pkg,
                appName = label,
                versionName = version,
                icon = iconBitmap,
                updateApkBytes = apkSize,
                lastUpdatedTime = lastUpdated
            )
        }.sortedByDescending { it.updateApkBytes }

        return BackgroundAuditResult(
            hasUsageAccess = hasUsage,
            apps = tasks,
            updatedSystemApps = updatedSystemApps,
            activeLast24hCount = tasks.count { it.activityTier != ActivityTier.IDLE },
            heavyAppCount = tasks.count { it.activityTier == ActivityTier.HEAVY },
            reviewSecurityCount = tasks.count { it.needsSecurityReview }
        )
    }

    private fun resolveInstallerPackage(pm: PackageManager, packageName: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        }.getOrNull()
    }

    private fun formatInstallerLabel(installerPkg: String?, isSystem: Boolean): String {
        if (isSystem) return "Pre-installed"
        return when (installerPkg) {
            "com.android.vending" -> "Google Play"
            "com.sec.android.app.samsungapps" -> "Galaxy Store"
            "com.xiaomi.mipicks" -> "GetApps"
            "com.huawei.appmarket" -> "AppGallery"
            "com.amazon.venezia" -> "Amazon Store"
            null, "com.google.android.packageinstaller", "com.android.packageinstaller" -> "Sideloaded APK"
            else -> "External Source"
        }
    }

    private fun detectGrantedRiskSignals(
        pkgInfo: PackageInfo?,
        isSideloaded: Boolean
    ): List<String> {
        val signals = mutableListOf<String>()
        if (isSideloaded) {
            signals.add("Sideloaded")
        }
        val perms = pkgInfo?.requestedPermissions ?: return signals
        val flags = pkgInfo.requestedPermissionsFlags ?: return signals

        var hasSms = false
        var hasOverlay = false
        var hasInstallPkgs = false
        var hasBgLocation = false

        for (i in perms.indices) {
            if (i >= flags.size) break
            val granted = (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            if (!granted) continue
            when (perms[i]) {
                Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS -> hasSms = true
                Manifest.permission.SYSTEM_ALERT_WINDOW -> hasOverlay = true
                Manifest.permission.REQUEST_INSTALL_PACKAGES -> hasInstallPkgs = true
                Manifest.permission.ACCESS_BACKGROUND_LOCATION -> hasBgLocation = true
            }
        }

        if (hasOverlay) signals.add("Screen Overlay")
        if (hasInstallPkgs) signals.add("Can Install APKs")
        if (hasSms) signals.add("SMS Access")
        if (hasBgLocation) signals.add("Background GPS")

        return signals
    }

    private fun calculateInstalledApkBytes(appInfo: ApplicationInfo): Long {
        var total = 0L
        runCatching {
            val base = appInfo.sourceDir
            if (!base.isNullOrBlank()) {
                total += File(base).length().coerceAtLeast(0L)
            }
            appInfo.splitSourceDirs?.forEach { split ->
                if (!split.isNullOrBlank()) {
                    total += File(split).length().coerceAtLeast(0L)
                }
            }
        }
        return total
    }
}
