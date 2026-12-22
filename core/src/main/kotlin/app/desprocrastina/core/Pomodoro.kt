package app.desprocrastina.core

enum class PomodoroPhase(val minutes: Int, val title: String, val instruction: String) {
    FOCUS(25, "Foco", "Escolha uma tarefa só e trabalhe nela até o aviso. As redes ficam bloqueadas."),
    BREAK(5, "Pausa curta", "Levante, beba água, alongue as costas. As redes estão liberadas."),
    LONG_BREAK(15, "Pausa longa", "Quatro focos feitos. Descanse de verdade.");

    val millis get() = minutes * 60_000L
}

data class PomodoroNow(val phase: PomodoroPhase, val round: Int, val endsAt: Long)

/** Um ciclo: 4 focos com pausas curtas entre eles e uma pausa longa no fim. Depois, desliga sozinho. */
object Pomodoro {
    const val ROUNDS = 4
    private val SCHEDULE = (1..ROUNDS).flatMap { round ->
        listOf(PomodoroPhase.FOCUS to round, (if (round == ROUNDS) PomodoroPhase.LONG_BREAK else PomodoroPhase.BREAK) to round)
    }

    /** Fase em andamento, ou null se desligado (startedAt = 0) ou terminado. */
    fun at(startedAt: Long, now: Long): PomodoroNow? {
        if (startedAt <= 0 || now < startedAt) return null
        var end = startedAt
        for ((phase, round) in SCHEDULE) {
            end += phase.millis
            if (now < end) return PomodoroNow(phase, round, end)
        }
        return null
    }
}
