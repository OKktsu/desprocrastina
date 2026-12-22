package app.desprocrastina

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.desprocrastina.core.Theme

private fun color(hex: String) = Color.parseColor(hex)
private fun Context.px(dp: Int) = (dp * resources.displayMetrics.density).toInt()

/** Anel aberto usado como logo e, maior, como contagem regressiva. */
class RingView(context: Context, private val theme: Theme, private val thickness: Float) : View(context) {
    var fraction = 0.82f
        set(value) { field = value; invalidate() }
    var label: String? = null
        set(value) { field = value; invalidate() }

    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        color = color(theme.text)
    }

    override fun onDraw(canvas: Canvas) {
        val stroke = width * thickness
        arc.strokeWidth = stroke
        val box = RectF(stroke / 2, stroke / 2, width - stroke / 2, height - stroke / 2)
        if (label != null) {
            arc.color = color(theme.line)
            canvas.drawArc(box, 0f, 360f, false, arc)
        }
        arc.color = color(theme.primary)
        canvas.drawArc(box, -90f, 360f * fraction, false, arc)
        label?.let {
            txt.textSize = width * 0.24f
            canvas.drawText(it, width / 2f, height / 2f - (txt.ascent() + txt.descent()) / 2, txt)
        }
    }
}

private fun Context.screen(theme: Theme) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER
    setBackgroundColor(color(theme.bg))
    setPadding(px(24), px(32), px(24), px(32))
    // Engole toques pra não vazarem pro app de baixo.
    isClickable = true
}

private fun Context.label(theme: Theme, value: String, size: Float, hex: String, title: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color(hex))
        gravity = Gravity.CENTER
        if (title) typeface = Typeface.create(if (theme.serifTitles) Typeface.SERIF else Typeface.DEFAULT, Typeface.BOLD)
        setPadding(0, px(6), 0, px(6))
    }

/** `filled` = botão principal; senão, só contorno. */
private fun Context.button(theme: Theme, value: String, hex: String, filled: Boolean, onClick: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 17f
        stateListAnimator = null
        setTextColor(color(if (filled) theme.onPrimary else hex))
        background = GradientDrawable().apply {
            cornerRadius = px(theme.buttonRadius).toFloat()
            if (filled) setColor(color(hex)) else setStroke(px(2), color(hex))
        }
        setPadding(px(24), px(16), px(24), px(16))
        layoutParams = LinearLayout.LayoutParams(px(312), LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = px(12) }
        setOnClickListener { onClick() }
    }

fun Context.promptScreen(theme: Theme, onFinished: () -> Unit, onProcrastinating: () -> Unit): View =
    screen(theme).apply {
        addView(RingView(context, theme, 0.18f), LinearLayout.LayoutParams(px(56), px(56)).apply { bottomMargin = px(12) })
        addView(label(theme, "Você terminou sua atividade?", 28f, theme.text, title = true))
        addView(label(theme, "Seja sincero: abrir isso agora é descanso merecido ou fuga?", 15f, theme.muted))
        addView(View(context), LinearLayout.LayoutParams(1, px(8)))
        addView(button(theme, "Sim, terminei", theme.primary, true, onFinished))
        addView(button(theme, "Estou procrastinando", theme.alert, false, onProcrastinating))
    }

/** Tela de bloqueio; quem a usa atualiza o `ring` a cada segundo. */
class BlockedScreen(val view: View, val ring: RingView)

fun Context.blockedScreen(theme: Theme, minutes: Int, onHome: () -> Unit): BlockedScreen {
    val ring = RingView(this, theme, 0.05f).apply { label = "" }
    val root = screen(theme).apply {
        addView(label(theme, "Pausa de $minutes ${if (minutes == 1) "minuto" else "minutos"}", 26f, theme.text, title = true))
        addView(ring, LinearLayout.LayoutParams(px(200), px(200)).apply { topMargin = px(16); bottomMargin = px(16) })
        addView(label(theme, "Volte para a sua atividade. As redes esperam.", 15f, theme.muted))
        addView(button(theme, "Ir para o início", theme.primary, false, onHome))
    }
    return BlockedScreen(root, ring)
}
