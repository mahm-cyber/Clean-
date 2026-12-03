package com.example.data.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class BackgroundAuditResult(
    val hasUsageAccess: Boolean,
    val apps: List<InstalledAppTask>,
    val activeLast24hCount: Int,
    val heavyAppCount: Int
)

class BackgroundTaskInspector(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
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

        val tasks = uniquePackages.values.map { appInfo ->
            val pkg = appInfo.packageName
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val version = runCatching {
                pm.getPackageInfo(pkg, 0).versionName ?: ""
            }.getOrDefault("")
            val iconBitmap = runCatching {
                pm.getApplicationIcon(appInfo).toBitmap(width = 72, height = 72).asImageBitmap()
            }.getOrNull()

            val usage = usageByPackage[pkg]
            val fgMillis = usage?.first ?: 0L
            val lastUsed = usage?.second ?: 0L
            val wakes = wakeCounts[pkg] ?: 0
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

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
                isSystemApp = isSystem
            )
        }.sortedWith(
            compareBy<InstalledAppTask> { it.activityTier.ordinal }
                .thenByDescending { it.foregroundTime24hMillis }
                .thenByDescending { it.wakeEventCount24h }
                .thenBy { it.appName.lowercase() }
        )

        return BackgroundAuditResult(
            hasUsageAccess = hasUsage,
            apps = tasks,
            activeLast24hCount = tasks.count { it.activityTier != ActivityTier.IDLE },
            heavyAppCount = tasks.count { it.activityTier == ActivityTier.HEAVY }
        )
    }
}
