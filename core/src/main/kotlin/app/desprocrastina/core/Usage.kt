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
    /** As mesmas respostas, separadas por app. */
    val finishedBy: Map<String, Int> = emptyMap(),
    val procrastinatingBy: Map<String, Int> = emptyMap(),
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

data class AppRow(val label: String, val ms: Long, val finished: Int, val procrastinating: Int)

data class Report(
    val total: Long,
    /** Total do período imediatamente anterior, ou null se não há nada registrado nele. */
    val previousTotal: Long?,
    /** Um item por dia do período, do mais antigo até hoje. */
    val perDay: List<Pair<LocalDate, Long>>,
    /** Do que mais consumiu tempo para o que menos. */
    val ranking: List<AppRow>,
    val finished: Int,
    val procrastinating: Int,
)

fun summarize(days: Map<LocalDate, DayStats>, today: LocalDate, length: Int, labelOf: (String) -> String): Report {
    val dates = (length - 1 downTo 0).map { today.minusDays(it.toLong()) }
    val time = mutableMapOf<String, Long>()
    val finished = mutableMapOf<String, Int>()
    val procrastinating = mutableMapOf<String, Int>()
    val perDay = dates.map { date ->
        val stats = days[date] ?: DayStats()
        var sum = 0L
        for (pkg in stats.usage.keys) {
            val ms = stats.netUsage(pkg)
            if (ms > 0) time.merge(labelOf(pkg), ms, Long::plus)
            sum += ms
        }
        stats.finishedBy.forEach { (pkg, n) -> finished.merge(labelOf(pkg), n, Int::plus) }
        stats.procrastinatingBy.forEach { (pkg, n) -> procrastinating.merge(labelOf(pkg), n, Int::plus) }
        date to sum
    }
    val before = dates.mapNotNull { days[it.minusDays(length.toLong())] }
    return Report(
        total = perDay.sumOf { it.second },
        previousTotal = if (before.isEmpty()) null else before.sumOf { d -> d.usage.keys.sumOf(d::netUsage) },
        perDay = perDay,
        ranking = (time.keys + finished.keys + procrastinating.keys)
            .map { AppRow(it, time[it] ?: 0L, finished[it] ?: 0, procrastinating[it] ?: 0) }
            .sortedWith(compareByDescending<AppRow> { it.ms }.thenByDescending { it.finished + it.procrastinating }),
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
