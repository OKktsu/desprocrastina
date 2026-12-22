package app.desprocrastina

import android.animation.ValueAnimator
import android.content.Context
import android.util.TypedValue
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import app.desprocrastina.core.Theme
import app.desprocrastina.core.nextMessage

private fun color(hex: String) = Color.parseColor(hex)
private fun Context.px(dp: Int) = (dp * resources.displayMetrics.density).toInt()

/** Linha fina que esvazia junto com a contagem. */
class LineView(context: Context, private val theme: Theme) : View(context) {
    var fraction = 1f
        set(value) { field = value; invalidate() }
    private val paint = Paint()

    override fun onDraw(canvas: Canvas) {
        paint.color = color(theme.line)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.color = color(theme.primary)
        canvas.drawRect(0f, 0f, width * fraction, height.toFloat(), paint)
    }
}

/** A tela surge e os itens sobem um depois do outro. */
private fun LinearLayout.animateIn() {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    alpha = 0f
    animate().alpha(1f).setDuration(220).start()
    for (i in 0 until childCount) {
        getChildAt(i).apply {
            alpha = 0f
            translationY = context.px(18).toFloat()
            animate().alpha(1f).translationY(0f)
                .setStartDelay(80L + i * 70L).setDuration(380)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }
}

/** Mostra a frase palavra por palavra. */
private fun TextView.revealWords(phrase: String) {
    (tag as? ValueAnimator)?.cancel()
    if (!ValueAnimator.areAnimatorsEnabled()) {
        text = phrase
        return
    }
    val words = Regex("\\S+").findAll(phrase).map { it.range }.toList()
    val base = currentTextColor
    fun frame(progress: Float) {
        text = SpannableString(phrase).apply {
            words.forEachIndexed { i, range ->
                val alpha = ((progress - i) / 2f).coerceIn(0f, 1f)
                val faded = ColorUtils.setAlphaComponent(base, (alpha * 255).toInt())
                setSpan(ForegroundColorSpan(faded), range.first, range.last + 1, 0)
            }
        }
    }
    frame(0f)
    tag = ValueAnimator.ofFloat(0f, words.size + 2f).apply {
        duration = 90L * words.size + 300
        startDelay = 200
        interpolator = LinearInterpolator()
        addUpdateListener { frame(it.animatedValue as Float) }
        start()
    }
}

/** Largura toda da coluna. */
private fun Context.wide(top: Int = 0, height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) =
    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height).apply { topMargin = px(top) }

/** Frase de apoio, sem cartão. */
private fun Context.message(theme: Theme) = label(theme, "", 17f, theme.muted).apply {
    revealWords(nextMessage())
    minLines = 3
    layoutParams = wide(16)
}

/** Troca a frase, de novo palavra por palavra. */
fun TextView.showNextMessage() = revealWords(nextMessage(text.toString()))

private fun Context.screen(theme: Theme) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER_VERTICAL
    setBackgroundColor(color(theme.bg))
    setPadding(px(28), px(48), px(28), px(32))
    // Engole toques pra não vazarem pro app de baixo.
    isClickable = true
}

private fun Context.label(theme: Theme, value: String, size: Float, hex: String, weight: Int = 400) =
    TextView(this).apply {
        text = value
        textSize = size
        typeface = inter(weight)
        setTextColor(color(hex))
        includeFontPadding = false
        setLineSpacing(0f, if (size >= 40f) 0.92f else 1.25f)
        layoutParams = wide()
    }

/** `filled` = botão principal; senão, só contorno. */
private fun Context.button(theme: Theme, value: String, filled: Boolean, onClick: () -> Unit) =
    Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 18f
        typeface = inter(600)
        stateListAnimator = null
        setTextColor(color(if (filled) theme.onPrimary else theme.text))
        background = GradientDrawable().apply {
            cornerRadius = px(theme.buttonRadius).toFloat()
            if (filled) setColor(color(theme.primary)) else setStroke(px(1), color(theme.line))
        }
        setOnClickListener { onClick() }
        layoutParams = wide(12, context.px(60))
    }

fun Context.promptScreen(theme: Theme, onFinished: () -> Unit, onProcrastinating: () -> Unit): View =
    screen(theme).apply {
        addView(label(theme, "Você terminou sua atividade?", 48f, theme.text, 800))
        addView(label(theme, "Seja sincero: abrir isso agora é descanso merecido ou fuga?", 18f, theme.text), wide(24))
        addView(message(theme))
        addView(button(theme, "Sim, terminei", true, onFinished))
        addView(button(theme, "Estou procrastinando", false, onProcrastinating))
        animateIn()
    }

/** Tela de bloqueio; quem a usa atualiza o relógio e a linha. */
class BlockedScreen(val view: View, val clock: TextView, val line: LineView, val message: TextView, val today: TextView)

fun Context.blockedScreen(theme: Theme, title: String, step: String, onHome: () -> Unit): BlockedScreen {
    val clock = label(theme, "", 120f, theme.text, 300).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 120f) // não cresce com a fonte do sistema: o botão precisa caber
        setLineSpacing(0f, 0.85f)
    }
    val line = LineView(this, theme)
    val message = message(theme)
    val today = label(theme, "", 15f, theme.muted)
    val root = screen(theme).apply {
        addView(label(theme, title, 15f, theme.muted))
        addView(clock, wide(16))
        addView(line, wide(32, px(3)))
        if (step.isNotBlank()) {
            addView(label(theme, "Sua primeira ação", 15f, theme.muted), wide(24))
            addView(label(theme, step, 22f, theme.text, 600), wide(8))
        }
        addView(message)
        addView(today, wide(8))
        addView(button(theme, "Ir para o início", false, onHome))
        animateIn()
    }
    return BlockedScreen(root, clock, line, message, today)
}
