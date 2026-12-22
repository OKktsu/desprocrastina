package app.desprocrastina

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import app.desprocrastina.core.DayStats
import app.desprocrastina.core.UsageEvent
import app.desprocrastina.core.foregroundByDay
import app.desprocrastina.core.withUsage
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/** Totais por dia, só no aparelho (um JSON por data em SharedPreferences). Guarda 90 dias. */
class StatsStore(context: Context) {
    private val app = context.applicationContext
    private val sp = app.getSharedPreferences("stats", Context.MODE_PRIVATE)

    fun load(): Map<LocalDate, DayStats> = synchronized(LOCK) {
        sp.all.keys.mapNotNull { key -> runCatching { LocalDate.parse(key) }.getOrNull() }
            .associateWith(::read)
    }

    fun recordAnswer(pkg: String, finished: Boolean) = update(LocalDate.now()) {
        fun Map<String, Int>.plusOne() = this + (pkg to (this[pkg] ?: 0) + 1)
        if (finished) it.copy(finished = it.finished + 1, finishedBy = it.finishedBy.plusOne())
        else it.copy(procrastinating = it.procrastinating + 1, procrastinatingBy = it.procrastinatingBy.plusOne())
    }

    fun recordCovered(pkg: String, ms: Long) = update(LocalDate.now()) {
        it.copy(covered = it.covered + (pkg to (it.covered[pkg] ?: 0L) + ms))
    }

    fun hasUsageAccess(): Boolean {
        val ops = app.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Lê os últimos dias do sistema (que só os guarda por pouco tempo) e acumula aqui. */
    fun refresh(monitored: Set<String>) {
        if (!hasUsageAccess()) return
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val from = LocalDate.now().minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val system = (app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(from, now) ?: return
        val events = mutableListOf<UsageEvent>()
        val e = UsageEvents.Event()
        while (system.getNextEvent(e)) {
            val type = when (e.eventType) {
                RESUMED -> UsageEvent.Type.RESUMED
                PAUSED, STOPPED -> UsageEvent.Type.PAUSED
                SCREEN_OFF, SHUTDOWN -> UsageEvent.Type.SCREEN_OFF
                else -> continue
            }
            events += UsageEvent(e.timeStamp, e.packageName, e.className ?: "", type)
        }
        foregroundByDay(events, monitored, now, zone).forEach { (day, usage) -> update(day) { it.withUsage(usage) } }
        prune()
    }

    private fun prune() = synchronized(LOCK) {
        val limit = LocalDate.now().minusDays(90).toString()
        val old = sp.all.keys.filter { it < limit }
        if (old.isNotEmpty()) sp.edit().apply { old.forEach(::remove) }.apply()
    }

    private fun update(day: LocalDate, change: (DayStats) -> DayStats) = synchronized(LOCK) {
        val s = change(read(day))
        val json = JSONObject()
            .put("usage", JSONObject(s.usage))
            .put("covered", JSONObject(s.covered))
            .put("finished", s.finished)
            .put("procrastinating", s.procrastinating)
            .put("finishedBy", JSONObject(s.finishedBy))
            .put("procrastinatingBy", JSONObject(s.procrastinatingBy))
        sp.edit().putString(day.toString(), json.toString()).apply()
    }

    private fun read(day: LocalDate): DayStats {
        val json = sp.getString(day.toString(), null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return DayStats()
        fun map(name: String): Map<String, Long> {
            val o = json.optJSONObject(name) ?: return emptyMap()
            return o.keys().asSequence().associateWith { o.getLong(it) }
        }
        fun counts(name: String) = map(name).mapValues { it.value.toInt() }
        return DayStats(
            map("usage"), map("covered"), json.optInt("finished"), json.optInt("procrastinating"),
            counts("finishedBy"), counts("procrastinatingBy"),
        )
    }

    private companion object {
        val LOCK = Any()

        // Valores de UsageEvents.Event (alguns nomes só existem em APIs mais novas).
        const val RESUMED = 1
        const val PAUSED = 2
        const val SCREEN_OFF = 16
        const val STOPPED = 23
        const val SHUTDOWN = 26
    }
}
