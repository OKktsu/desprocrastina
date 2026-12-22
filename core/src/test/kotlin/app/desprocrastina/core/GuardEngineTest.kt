package app.desprocrastina.core

import kotlin.test.Test
import kotlin.test.assertEquals

private class FakeStore : GuardStore {
    override var blockedUntil = 0L
    override var pomodoroStartedAt = 0L
    private val allowed = mutableMapOf<String, Long>()
    override fun allowedUntil(pkg: String) = allowed[pkg] ?: 0L
    override fun setAllowedUntil(pkg: String, until: Long) { allowed[pkg] = until }
    override fun clearAllowed() = allowed.clear()
}

class GuardEngineTest {
    private val tiktok = "com.zhiliaoapp.musically"
    private val insta = "com.instagram.android"
    private var now = 1_000_000L
    private val store = FakeStore()
    private val engine = GuardEngine(
        store = store,
        monitored = { setOf(tiktok, insta) },
        blockMs = { 5 * 60_000L },
        graceMs = { 10 * 60_000L },
        clock = { now },
    )

    @Test fun `app nao monitorado e ignorado`() {
        assertEquals(Decision.Ignore, engine.onAppOpened("com.android.chrome"))
    }

    @Test fun `app monitorado pergunta`() {
        assertEquals(Decision.Prompt, engine.onAppOpened(tiktok))
    }

    @Test fun `terminei libera so durante a carencia`() {
        engine.answerFinished(tiktok)
        now += 9 * 60_000
        assertEquals(Decision.Ignore, engine.onAppOpened(tiktok))
        now += 2 * 60_000
        assertEquals(Decision.Prompt, engine.onAppOpened(tiktok))
    }

    @Test fun `terminei num app nao libera outro`() {
        engine.answerFinished(tiktok)
        assertEquals(Decision.Prompt, engine.onAppOpened(insta))
    }

    @Test fun `procrastinando bloqueia todas as redes por 5 min`() {
        engine.answerProcrastinating()
        now += 60_000
        assertEquals(Decision.Blocked(4 * 60_000L), engine.onAppOpened(tiktok))
        assertEquals(Decision.Blocked(4 * 60_000L), engine.onAppOpened(insta))
        assertEquals(Decision.Ignore, engine.onAppOpened("com.android.chrome"))
    }

    @Test fun `pomodoro bloqueia no foco e libera na pausa`() {
        store.pomodoroStartedAt = now
        now += 60_000
        assertEquals(Decision.Blocked(24 * 60_000L, focus = true), engine.onAppOpened(tiktok))
        now += 25 * 60_000
        assertEquals(Decision.Ignore, engine.onAppOpened(tiktok))
    }

    @Test fun `depois do bloqueio volta a perguntar`() {
        engine.answerFinished(tiktok)
        engine.answerProcrastinating()
        now += 5 * 60_000
        assertEquals(Decision.Prompt, engine.onAppOpened(tiktok))
    }
}
