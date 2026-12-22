package app.desprocrastina.core

import app.desprocrastina.core.UsageEvent.Type.PAUSED
import app.desprocrastina.core.UsageEvent.Type.RESUMED
import app.desprocrastina.core.UsageEvent.Type.SCREEN_OFF
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class UsageTest {
    private val day = LocalDate.of(2026, 1, 10)
    private val midnight = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val min = 60_000L
    private fun ev(minute: Long, type: UsageEvent.Type, activity: String = "a", pkg: String = "tik") =
        UsageEvent(midnight + minute * min, pkg, activity, type)

    private fun run(vararg events: UsageEvent, until: Long = 600) =
        foregroundByDay(events.toList(), setOf("tik"), midnight + until * min, ZoneOffset.UTC)

    @Test fun `troca de tela dentro do app conta uma vez so`() {
        val r = run(ev(0, RESUMED), ev(2, RESUMED, "b"), ev(2, PAUSED), ev(5, PAUSED, "b"))
        assertEquals(5 * min, r[day]!!["tik"])
    }

    @Test fun `tela apagada encerra e app nao monitorado nao conta`() {
        val r = run(ev(0, RESUMED), ev(3, SCREEN_OFF, pkg = "android"), ev(4, RESUMED, pkg = "outro"))
        assertEquals(mapOf("tik" to 3 * min), r[day])
    }

    @Test fun `divide na meia-noite e conta a sessao aberta ate agora`() {
        val r = run(ev(-2, RESUMED), until = 3)
        assertEquals(2 * min, r[day.minusDays(1)]!!["tik"])
        assertEquals(3 * min, r[day]!!["tik"])
    }

    @Test fun `recalculo parcial nao diminui e o relatorio desconta o tempo coberto`() {
        val stats = DayStats(usage = mapOf("tik" to 10 * min), covered = mapOf("tik" to 4 * min), procrastinating = 2)
            .withUsage(mapOf("tik" to 1 * min))
        val report = summarize(mapOf(day to stats), day, 7) { "TikTok" }
        assertEquals(6 * min, report.total)
        assertEquals(7, report.perDay.size)
        assertEquals(listOf(AppRow("TikTok", 6 * min, 0, 0)), report.ranking)
        assertEquals(2, report.procrastinating)
    }

    @Test fun `respostas por app e comparacao com o periodo anterior`() {
        val days = mapOf(
            day to DayStats(mapOf("tik" to 3 * min), finished = 2, finishedBy = mapOf("tik" to 2), procrastinatingBy = mapOf("ig" to 1)),
            day.minusDays(1) to DayStats(mapOf("tik" to 9 * min)),
        )
        val report = summarize(days, day, 1) { it }
        assertEquals(9 * min, report.previousTotal)
        assertEquals(listOf(AppRow("tik", 3 * min, 2, 0), AppRow("ig", 0, 0, 1)), report.ranking)
        assertEquals(null, summarize(days, day, 7) { it }.previousTotal)
    }

    @Test fun `formata duracao`() {
        assertEquals("0 min", formatDuration(0))
        assertEquals("<1 min", formatDuration(1000))
        assertEquals("2 h 05 min", formatDuration(125 * min))
    }
}
