package com.ihernux.glasswidgets.screentime

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class ScreenTimeSummary(
    val totalMinutes: Long,
    val topShares: List<Float>,
)

data class UsageEventRecord(
    val packageName: String,
    val eventType: Int,
    val timestampMs: Long,
    val className: String = "",
)

object ScreenTimeCalculator {
    const val EVENT_ACTIVITY_RESUMED = 1
    const val EVENT_ACTIVITY_PAUSED = 2
    const val EVENT_SCREEN_INTERACTIVE = 15
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_SHOWN = 17
    const val EVENT_KEYGUARD_HIDDEN = 18
    const val EVENT_ACTIVITY_STOPPED = 23
    const val EVENT_DEVICE_SHUTDOWN = 26

    private const val MAX_SINGLE_SEGMENT_MS = 4L * 3_600_000L

    val DEFAULT_EXCLUDED_PACKAGES: Set<String> = setOf(
        "com.sec.android.app.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.android.systemui",
        "com.samsung.android.app.aodservice",
        "com.samsung.android.honeyboard",
        "com.android.permissioncontroller",
        "com.samsung.android.permissioncontroller",
        "com.samsung.android.incallui",
    )

    fun formatDuration(totalMinutes: Long, isTurkish: Boolean = Locale.getDefault().language == "tr"): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val mins = safe % 60L
        return if (isTurkish) {
            if (hours > 0) "$hours sa $mins dk" else "$mins dk"
        } else {
            if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        }
    }

    fun normalizeTopSegments(entries: List<Pair<String, Long>>, maxSegments: Int = 4): List<Float> {
        val positive = entries.filter { it.second > 0L }.sortedByDescending { it.second }
        if (positive.isEmpty()) return emptyList()
        val top = positive.take(maxSegments)
        val remainder = positive.drop(maxSegments).sumOf { it.second }
        val combined = if (remainder > 0L) top.map { it.second } + remainder else top.map { it.second }
        val total = combined.sum().toFloat()
        if (total <= 0f) return emptyList()
        return combined.map { it.toFloat() / total }
    }

    fun aggregateUsageEvents(
        events: List<UsageEventRecord>,
        startOfDayMs: Long,
        nowMs: Long,
        isScreenInteractive: Boolean = true,
        excludedPackages: Set<String> = DEFAULT_EXCLUDED_PACKAGES,
    ): ScreenTimeSummary {
        if (events.isEmpty() || nowMs <= startOfDayMs) {
            return ScreenTimeSummary(0L, emptyList())
        }

        val sorted = events.sortedBy { it.timestampMs }
        val durationsMs = HashMap<String, Long>()
        var currentPkg: String? = null
        var currentClass = ""
        var currentStartMs = startOfDayMs
        var screenOn = true

        fun closeCurrent(endMs: Long) {
            val pkg = currentPkg ?: return
            if (screenOn && pkg !in excludedPackages && endMs > currentStartMs) {
                val delta = (endMs - currentStartMs).coerceAtMost(MAX_SINGLE_SEGMENT_MS)
                durationsMs[pkg] = (durationsMs[pkg] ?: 0L) + delta
            }
            currentPkg = null
            currentClass = ""
        }

        for (ev in sorted) {
            val ts = ev.timestampMs.coerceIn(startOfDayMs, nowMs)
            when (ev.eventType) {
                EVENT_ACTIVITY_RESUMED -> {
                    screenOn = true
                    if (ev.packageName.isBlank()) continue
                    if (currentPkg == ev.packageName) {
                        currentClass = ev.className
                    } else {
                        closeCurrent(ts)
                        currentPkg = ev.packageName
                        currentClass = ev.className
                        currentStartMs = ts
                    }
                }
                EVENT_ACTIVITY_PAUSED, EVENT_ACTIVITY_STOPPED -> {
                    if (currentPkg == ev.packageName &&
                        (currentClass.isEmpty() || ev.className.isEmpty() || currentClass == ev.className)
                    ) {
                        closeCurrent(ts)
                    }
                }
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_KEYGUARD_SHOWN, EVENT_DEVICE_SHUTDOWN -> {
                    closeCurrent(ts)
                    screenOn = false
                }
                EVENT_SCREEN_INTERACTIVE, EVENT_KEYGUARD_HIDDEN -> {
                    screenOn = true
                }
            }
        }

        if (currentPkg != null && screenOn && isScreenInteractive) {
            closeCurrent(nowMs)
        }

        val totalMs = durationsMs.values.sum()
        val totalMinutes = totalMs / 60_000L
        val shares = normalizeTopSegments(durationsMs.entries.map { it.key to it.value })
        return ScreenTimeSummary(totalMinutes = totalMinutes, topShares = shares)
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun queryTodayScreenTime(context: Context): ScreenTimeSummary {
        if (!hasUsageAccess(context)) return ScreenTimeSummary(0L, emptyList())
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ScreenTimeSummary(0L, emptyList())

        val now = System.currentTimeMillis()
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = usm.queryEvents(startOfDay, now)
        val records = ArrayList<UsageEventRecord>()

        if (events != null) {
            val ev = android.app.usage.UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val pkg = ev.packageName ?: continue
                records.add(
                    UsageEventRecord(
                        packageName = pkg,
                        eventType = ev.eventType,
                        timestampMs = ev.timeStamp,
                        className = ev.className.orEmpty(),
                    )
                )
            }
        }

        if (records.any { it.eventType == EVENT_ACTIVITY_RESUMED }) {
            val isInteractive = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isInteractive ?: true
            return aggregateUsageEvents(
                events = records,
                startOfDayMs = startOfDay,
                nowMs = now,
                isScreenInteractive = isInteractive,
            )
        }

        // Fallback when event buffer rolled over or no resumed events were captured
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now).orEmpty()
        val perPkg = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (pkg in DEFAULT_EXCLUDED_PACKAGES) continue
            if (stat.lastTimeUsed < startOfDay || stat.firstTimeStamp < startOfDay - 3_600_000L) continue
            val fgMs = stat.totalTimeInForeground
            if (fgMs > 0L) {
                perPkg[pkg] = maxOf(perPkg[pkg] ?: 0L, fgMs)
            }
        }
        val totalMs = perPkg.values.sum()
        return ScreenTimeSummary(
            totalMinutes = totalMs / 60_000L,
            topShares = normalizeTopSegments(perPkg.entries.map { it.key to it.value }),
        )
    }
}
