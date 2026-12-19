package app.desprocrastina

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.desprocrastina.core.Decision
import app.desprocrastina.core.GuardEngine

/**
 * Detecta qual app veio pra frente (só o nome do pacote; não lê o conteúdo da tela)
 * e mostra o pop-up por cima dele. Como é um overlay de acessibilidade,
 * não precisa da permissão "Exibir sobre outros apps".
 */
class GuardService : AccessibilityService() {
    private lateinit var prefs: Prefs
    private lateinit var engine: GuardEngine
    private lateinit var wm: WindowManager
    private var overlay: View? = null
    private var overlayPkg: String? = null

    override fun onServiceConnected() {
        prefs = Prefs(this)
        engine = prefs.engine()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Barra de notificações, teclado e o próprio overlay não contam como "trocar de app".
        if (pkg == packageName || pkg == "com.android.systemui" || pkg == overlayPkg) return
        if (event.className?.toString()?.contains("InputMethod") == true) return

        removeOverlay()
        when (val d = engine.onAppOpened(pkg)) {
            Decision.Ignore -> Unit
            Decision.Prompt -> showPrompt(pkg)
            is Decision.Blocked -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                val min = (d.remainingMs + 59_999) / 60_000
                Toast.makeText(this, "Bloqueado por mais $min min. Volte pra atividade 💪", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onInterrupt() = removeOverlay()

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun showPrompt(pkg: String) {
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()

        fun button(text: String, bg: Int, fg: Int, onClick: () -> Unit) = Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 17f
            setTextColor(fg)
            setBackgroundColor(bg)
            setPadding(px(16), px(16), px(16), px(16))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = px(14) }
            setOnClickListener { onClick() }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F2111111"))
            setPadding(px(32), px(32), px(32), px(32))
            // Engole toques pra não vazarem pro app de baixo.
            isClickable = true
            addView(TextView(context).apply {
                text = "Você terminou sua atividade?"
                textSize = 26f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            addView(TextView(context).apply {
                text = "Seja sincero: abrir isso agora é descanso merecido ou fuga?"
                textSize = 15f
                setTextColor(Color.parseColor("#BBBBBB"))
                gravity = Gravity.CENTER
                setPadding(0, px(8), 0, px(20))
            })
            addView(button("Sim, terminei", Color.parseColor("#2E7D32"), Color.WHITE) {
                engine.answerFinished(pkg)
                removeOverlay()
            })
            addView(button("Estou procrastinando", Color.parseColor("#C62828"), Color.WHITE) {
                val ms = engine.answerProcrastinating()
                removeOverlay()
                performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(context, "Bloqueado por ${ms / 60_000} min. Bora voltar pra atividade!", Toast.LENGTH_LONG).show()
            })
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        wm.addView(root, params)
        overlay = root
        overlayPkg = pkg
    }

    private fun removeOverlay() {
        overlay?.let { runCatching { wm.removeView(it) } }
        overlay = null
        overlayPkg = null
    }
}
