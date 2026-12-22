package app.desprocrastina.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Evento cru do sistema, já traduzido do UsageStatsManager. */
data class UsageEvent(val time: Long, val pkg: String, val activity: String, val type: Type) {
    enum class Type { RESUMED, PAUSED, SCREEN_OFF }
}

data class DayStats(
    /** Tempo em primeiro plano por app (ms). */
    val usage: Map<String, Long> = emptyMap(),
    /** Parte desse tempo em que o app estava coberto pelo pop-up ou bloqueio. */
    val covered: Map<String, Long> = emptyMap(),
    val finished: Int = 0,
    val procrastinating: Int = 0,
) {
    fun netUsage(pkg: String) = ((usage[pkg] ?: 0L) - (covered[pkg] ?: 0L)).coerceAtLeast(0L)
}

/**
 * Soma o tempo em primeiro plano dos apps monitorados, por dia.
 * Sessões que passam da meia-noite são divididas; a que ainda está aberta conta até [until].
 */
fun foregroundByDay(
    events: List<UsageEvent>,
    monitored: Set<String>,
    until: Long,
    zone: ZoneId,
): Map<LocalDate, Map<String, Long>> {
    val result = mutableMapOf<LocalDate, MutableMap<String, Long>>()
    val activities = mutableMapOf<String, MutableSet<String>>()
    val since = mutableMapOf<String, Long>()

    fun close(pkg: String, end: Long) {
        var start = since.remove(pkg) ?: return
        while (start < end) {
            val day = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
            val midnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val stop = minOf(end, midnight)
            result.getOrPut(day) { mutableMapOf() }.merge(pkg, stop - start, Long::plus)
            start = stop
        }
    }

    for (e in events) {
        when (e.type) {
            UsageEvent.Type.SCREEN_OFF -> {
                since.keys.toList().forEach { close(it, e.time) }
                activities.clear()
            }
            UsageEvent.Type.RESUMED -> if (e.pkg in monitored) {
                activities.getOrPut(e.pkg) { mutableSetOf() }.add(e.activity)
                since.putIfAbsent(e.pkg, e.time)
            }
            UsageEvent.Type.PAUSED -> activities[e.pkg]?.let {
                it.remove(e.activity)
                if (it.isEmpty()) close(e.pkg, e.time)
            }
        }
    }
    since.keys.toList().forEach { close(it, until) }
    return result
}

/** O sistema apaga eventos antigos, então um recálculo parcial nunca diminui o que já foi salvo. */
fun DayStats.withUsage(computed: Map<String, Long>): DayStats = copy(
    usage = (usage.keys + computed.keys).associateWith { maxOf(usage[it] ?: 0L, computed[it] ?: 0L) },
)

data class Report(
    val total: Long,
    /** Um item por dia do período, do mais antigo até hoje. */
    val perDay: List<Pair<LocalDate, Long>>,
    /** Do que mais consumiu tempo para o que menos. */
    val ranking: List<Pair<String, Long>>,
    val finished: Int,
    val procrastinating: Int,
)

fun summarize(days: Map<LocalDate, DayStats>, today: LocalDate, length: Int, labelOf: (String) -> String): Report {
    val dates = (length - 1 downTo 0).map { today.minusDays(it.toLong()) }
    val byLabel = mutableMapOf<String, Long>()
    val perDay = dates.map { date ->
        val stats = days[date] ?: DayStats()
        var sum = 0L
        for (pkg in stats.usage.keys) {
            val ms = stats.netUsage(pkg)
            if (ms > 0) byLabel.merge(labelOf(pkg), ms, Long::plus)
            sum += ms
        }
        date to sum
    }
    return Report(
        total = perDay.sumOf { it.second },
        perDay = perDay,
        ranking = byLabel.entries.sortedByDescending { it.value }.map { it.key to it.value },
        finished = dates.sumOf { days[it]?.finished ?: 0 },
        procrastinating = dates.sumOf { days[it]?.procrastinating ?: 0 },
    )
}

fun formatDuration(ms: Long): String {
    val min = ms / 60_000
    return when {
        ms <= 0 -> "0 min"
        min < 1 -> "<1 min"
        min < 60 -> "$min min"
        else -> "%d h %02d min".format(min / 60, min % 60)
    }
}
