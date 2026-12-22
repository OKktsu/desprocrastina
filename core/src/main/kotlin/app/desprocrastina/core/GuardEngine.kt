package app.desprocrastina.core

/** Persistência mínima que o motor precisa. No Android é SharedPreferences; nos testes, um fake em memória. */
interface GuardStore {
    /** Instante (epoch ms) até o qual todas as redes sociais ficam bloqueadas. 0 = sem bloqueio. */
    var blockedUntil: Long

    /** Início do Pomodoro em andamento. 0 = desligado. */
    var pomodoroStartedAt: Long

    /** Tempos do ciclo em andamento. */
    val pomodoroConfig: PomodoroConfig get() = PomodoroConfig()

    fun allowedUntil(pkg: String): Long
    fun setAllowedUntil(pkg: String, until: Long)
    fun clearAllowed()
}

sealed interface Decision {
    /** App não monitorado, ou usuário já respondeu "terminei" há pouco. */
    data object Ignore : Decision

    /** Mostrar o pop-up "você terminou sua atividade?". */
    data object Prompt : Decision

    /** Bloqueado: fechar o app. */
    data class Blocked(val remainingMs: Long, val focus: Boolean = false) : Decision
}

/**
 * Regras do desprocrastina, sem nenhuma dependência de Android (e portanto testáveis na JVM).
 *
 * - Abrir app monitorado → pergunta.
 * - Pomodoro: no foco bloqueia; na pausa libera sem perguntar.
 * - "Terminei" → libera esse app por [graceMs] (pra não perguntar a cada troca de tela).
 * - "Estou procrastinando" → bloqueia TODOS os apps monitorados por [blockMs]
 *   (senão era só trocar do TikTok pro Instagram).
 */
class GuardEngine(
    private val store: GuardStore,
    private val monitored: () -> Set<String>,
    private val blockMs: () -> Long = { 5 * 60_000L },
    private val graceMs: () -> Long = { 10 * 60_000L },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun onAppOpened(pkg: String): Decision {
        if (pkg !in monitored()) return Decision.Ignore
        val now = clock()
        val pomodoro = Pomodoro.at(store.pomodoroStartedAt, now, store.pomodoroConfig)
        if (pomodoro?.phase == PomodoroPhase.FOCUS) return Decision.Blocked(pomodoro.endsAt - now, focus = true)
        val blockedUntil = store.blockedUntil
        if (now < blockedUntil) return Decision.Blocked(blockedUntil - now)
        if (pomodoro != null) return Decision.Ignore
        return if (now < store.allowedUntil(pkg)) Decision.Ignore else Decision.Prompt
    }

    fun answerFinished(pkg: String) {
        store.setAllowedUntil(pkg, clock() + graceMs())
    }

    fun answerProcrastinating(): Long {
        val ms = blockMs()
        store.blockedUntil = clock() + ms
        store.clearAllowed()
        return ms
    }
}
