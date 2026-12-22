package app.desprocrastina.core

enum class PomodoroPhase(val title: String, val instruction: String) {
    FOCUS("Foco", "Escolha uma tarefa só e trabalhe nela até o aviso. As redes ficam bloqueadas."),
    BREAK("Pausa curta", "Agora é o momento de descansar. Levante, beba água, olhe para longe."),
    LONG_BREAK("Pausa longa", "Agora é o momento de descansar de verdade.");
}

/** Tempos em minutos. Com pausas 0 e 1 foco vira um "só 5 minutos". */
data class PomodoroConfig(val focus: Int = 25, val shortBreak: Int = 5, val longBreak: Int = 15, val rounds: Int = 4) {
    fun encode() = "$focus,$shortBreak,$longBreak,$rounds"

    companion object {
        fun decode(text: String?): PomodoroConfig {
            val n = text?.split(",")?.mapNotNull { it.toIntOrNull() }
            return if (n?.size == 4) PomodoroConfig(n[0], n[1], n[2], n[3]) else PomodoroConfig()
        }
    }
}

data class PomodoroNow(val phase: PomodoroPhase, val round: Int, val rounds: Int, val minutes: Int, val endsAt: Long) {
    val millis get() = minutes * 60_000L
}

/** Um ciclo: focos com pausas curtas entre eles e uma pausa longa no fim. Depois, desliga sozinho. */
object Pomodoro {
    /** Fase em andamento, ou null se desligado (startedAt = 0) ou terminado. */
    fun at(startedAt: Long, now: Long, config: PomodoroConfig = PomodoroConfig()): PomodoroNow? {
        if (startedAt <= 0 || now < startedAt) return null
        var end = startedAt
        for (round in 1..config.rounds) {
            val last = round == config.rounds
            val parts = listOf(
                PomodoroPhase.FOCUS to config.focus,
                if (last) PomodoroPhase.LONG_BREAK to config.longBreak else PomodoroPhase.BREAK to config.shortBreak,
            )
            for ((phase, minutes) in parts) {
                end += minutes * 60_000L
                if (now < end) return PomodoroNow(phase, round, config.rounds, minutes, end)
            }
        }
        return null
    }
}
