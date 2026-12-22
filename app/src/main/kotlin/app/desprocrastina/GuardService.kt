package app.desprocrastina

import java.time.LocalDate
import app.desprocrastina.core.summarize
import app.desprocrastina.core.formatDuration
import android.widget.TextView
import android.accessibilityservice.AccessibilityService
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import app.desprocrastina.core.Decision
import app.desprocrastina.core.GuardEngine
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.themeById
import kotlin.concurrent.thread

/**
 * Detecta qual app veio pra frente (só o nome do pacote; não lê o conteúdo da tela)
 * e mostra o pop-up ou o bloqueio por cima dele. Como é um overlay de acessibilidade,
 * não precisa da permissão "Exibir sobre outros apps".
 */
class GuardService : AccessibilityService() {
    private lateinit var prefs: Prefs
    private lateinit var engine: GuardEngine
    private lateinit var wm: WindowManager
    private var overlay: View? = null
    private var overlayPkg: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null
    private lateinit var stats: StatsStore
    private var shownAt = 0L
    private var refreshedAt = 0L
    private var currentPkg: String? = null
    private var pomodoroListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    // Se a pausa acabar com a rede aberta, nenhum evento chega: conferimos na hora da troca.
    private val nextPhase = Runnable {
        currentPkg?.let { if (overlay == null) handle(it) }
        watchPomodoro()
    }

    // Pedir o foco de áudio faz o vídeo por trás do overlay pausar.
    private val audioFocus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .build()
    }
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }

    override fun onServiceConnected() {
        prefs = Prefs(this)
        engine = prefs.engine()
        stats = StatsStore(this)
        pomodoroListener = prefs.onPomodoroChange(::watchPomodoro)
        watchPomodoro()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Barra de notificações, teclado e o próprio overlay não contam como "trocar de app".
        if (pkg == packageName || pkg == "com.android.systemui" || pkg == overlayPkg) return
        if (event.className?.toString()?.contains("InputMethod") == true) return
        refreshStats()

        removeOverlay()
        currentPkg = pkg
        handle(pkg)
    }

    private fun watchPomodoro() {
        handler.removeCallbacks(nextPhase)
        val now = System.currentTimeMillis()
        val phase = Pomodoro.at(prefs.pomodoroStartedAt, now, prefs.pomodoroConfig) ?: return
        handler.postDelayed(nextPhase, phase.endsAt - now + 500)
    }

    private fun handle(pkg: String) {
        when (val d = engine.onAppOpened(pkg)) {
            Decision.Ignore -> Unit
            Decision.Prompt -> showPrompt(pkg)
            is Decision.Blocked -> showBlocked(pkg, System.currentTimeMillis() + d.remainingMs, d.focus)
        }
    }

    /** O sistema esquece o histórico em poucos dias; guardamos mesmo sem o painel ser aberto. */
    private fun refreshStats() {
        val now = SystemClock.elapsedRealtime()
        if (refreshedAt != 0L && now - refreshedAt < REFRESH_EVERY_MS) return
        refreshedAt = now
        val monitored = prefs.monitored
        thread { runCatching { stats.refresh(monitored) } }
    }

    override fun onInterrupt() = removeOverlay()

    override fun onDestroy() {
        removeOverlay()
        handler.removeCallbacks(nextPhase)
        super.onDestroy()
    }

    private fun showPrompt(pkg: String) {
        val view = promptScreen(
            themeById(prefs.themeId),
            onFinished = {
                engine.answerFinished(pkg)
                stats.recordAnswer(pkg, finished = true)
                removeOverlay()
            },
            onProcrastinating = {
                val ms = engine.answerProcrastinating()
                stats.recordAnswer(pkg, finished = false)
                removeOverlay()
                showBlocked(pkg, System.currentTimeMillis() + ms, focus = false)
            },
        )
        show(pkg, view)
    }

    /** Lê o uso fora da tela principal e escreve quando souber. */
    private fun showToday(target: TextView) {
        thread {
            val store = StatsStore(this)
            store.refresh(prefs.monitored)
            val total = summarize(store.load(), LocalDate.now(), 1) { it }.total
            if (total >= 60_000) target.post { target.text = "Hoje: ${formatDuration(total)} nas redes." }
        }
    }

    private fun showBlocked(pkg: String, until: Long, focus: Boolean) {
        val minutes = prefs.blockMinutes
        val phase = Pomodoro.at(prefs.pomodoroStartedAt, System.currentTimeMillis(), prefs.pomodoroConfig)
        val total = if (focus && phase != null) phase.millis else (minutes * 60_000L).coerceAtLeast(1L)
        val title = if (focus) "Foco do Pomodoro" else "Pausa de $minutes ${if (minutes == 1) "minuto" else "minutos"}"
        val screen = blockedScreen(themeById(prefs.themeId), title, prefs.planStep.takeIf { focus }.orEmpty()) {
            removeOverlay()
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        showToday(screen.today)
        show(pkg, screen.view)
        val update = object : Runnable {
            private var messageAt = System.currentTimeMillis() + MESSAGE_EVERY_MS
            override fun run() {
                val left = until - System.currentTimeMillis()
                if (left <= 0) {
                    removeOverlay()
                    handle(pkg) // acabou o bloqueio e a pessoa ainda está aqui: volta a perguntar
                    return
                }
                val secs = (left + 999) / 1000
                screen.clock.text = "%02d\n%02d".format(secs / 60, secs % 60)
                screen.line.fraction = (left.toFloat() / total).coerceAtMost(1f)
                if (System.currentTimeMillis() >= messageAt) {
                    screen.message.showNextMessage()
                    messageAt += MESSAGE_EVERY_MS
                }
                handler.postDelayed(this, 100) // passo curto: a linha anda suave
            }
        }
        tick = update
        update.run()
    }

    private fun show(pkg: String, view: View) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        runCatching { wm.addView(view, params) }
            .onSuccess {
                overlay = view
                overlayPkg = pkg
                shownAt = SystemClock.uptimeMillis()
                audio.requestAudioFocus(audioFocus)
            }
            .onFailure { Toast.makeText(this, "desprocrastina: não consegui mostrar o aviso", Toast.LENGTH_LONG).show() }
    }

    private fun removeOverlay() {
        tick?.let(handler::removeCallbacks)
        tick = null
        if (overlay != null) {
            audio.abandonAudioFocusRequest(audioFocus)
            // Tempo coberto não conta como uso do app.
            overlayPkg?.let { stats.recordCovered(it, SystemClock.uptimeMillis() - shownAt) }
        }
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
        overlayPkg = null
    }

    private companion object {
        const val MESSAGE_EVERY_MS = 9_000L
        const val REFRESH_EVERY_MS = 3 * 60 * 60_000L
    }
}
