package app.desprocrastina.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PomodoroTest {
    private val start = 1_000_000L
    private val min = 60_000L
    private fun phase(minute: Long) = Pomodoro.at(start, start + minute * min)?.let { it.phase to it.round }

    @Test fun `percorre o ciclo e desliga no fim`() {
        assertEquals(PomodoroPhase.FOCUS to 1, phase(0))
        assertEquals(PomodoroPhase.BREAK to 1, phase(25))
        assertEquals(PomodoroPhase.FOCUS to 2, phase(30))
        assertEquals(PomodoroPhase.LONG_BREAK to 4, phase(115))
        assertNull(phase(130))
        assertNull(Pomodoro.at(0, start))
    }

    @Test fun `tempos escolhidos e so 5 minutos`() {
        val quick = PomodoroConfig(5, 0, 0, 1)
        assertEquals(PomodoroPhase.FOCUS, Pomodoro.at(start, start + 4 * min, quick)?.phase)
        assertNull(Pomodoro.at(start, start + 5 * min, quick))
        val custom = PomodoroConfig(50, 10, 20, 2)
        assertEquals(PomodoroPhase.BREAK, Pomodoro.at(start, start + 55 * min, custom)?.phase)
        assertEquals(custom, PomodoroConfig.decode(custom.encode()))
        assertEquals(PomodoroConfig(), PomodoroConfig.decode("x"))
    }
}
