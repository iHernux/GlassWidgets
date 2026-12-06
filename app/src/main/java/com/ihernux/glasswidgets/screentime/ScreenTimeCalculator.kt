package com.ihernux.glasswidgets.screentime

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class ScreenTimeSummary(
    val totalMinutes: Long,
    val topShares: List<Float>,
)

object ScreenTimeCalculator {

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
        val events = usm.queryEvents(startOfDay, now) ?: return ScreenTimeSummary(0L, emptyList())

        val activeStarts = HashMap<String, Long>()
        val durationsMs = HashMap<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStarts[pkg] = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val started = activeStarts.remove(pkg)
                    if (started != null && event.timeStamp > started) {
                        durationsMs[pkg] = (durationsMs[pkg] ?: 0L) + (event.timeStamp - started)
                    }
                }
            }
        }
        // Include currently resumed foreground app up to now
        for ((pkg, started) in activeStarts) {
            if (now > started) {
                durationsMs[pkg] = (durationsMs[pkg] ?: 0L) + (now - started)
            }
        }

        val totalMs = durationsMs.values.sum()
        val totalMinutes = totalMs / 60_000L
        val shares = normalizeTopSegments(durationsMs.entries.map { it.key to it.value })
        return ScreenTimeSummary(totalMinutes = totalMinutes, topShares = shares)
    }
}
