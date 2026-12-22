package app.desprocrastina

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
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

/** Anel aberto usado como logo e, maior, como contagem regressiva. */
class RingView(context: Context, private val theme: Theme, private val thickness: Float) : View(context) {
    var fraction = 0.82f
        set(value) { field = value; invalidate() }
    var label: String? = null
        set(value) { field = value; invalidate() }

    /** 0 → 1 enquanto o anel se desenha. */
    private var reveal = 1f
    private var drawing: ValueAnimator? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled()) return // "remover animações" ligado no sistema
        reveal = 0f
        drawing = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900
            startDelay = 120
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { reveal = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        drawing?.cancel()
        super.onDetachedFromWindow()
    }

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
            canvas.drawArc(box, -90f, 360f * reveal, false, arc)
        }
        arc.color = color(theme.primary)
        canvas.drawArc(box, -90f, 360f * fraction * reveal, false, arc)
        label?.let {
            txt.textSize = width * 0.24f
            canvas.drawText(it, width / 2f, height / 2f - (txt.ascent() + txt.descent()) / 2, txt)
        }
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

/** Frase de apoio num cartão. */
private fun Context.messageCard(theme: Theme) = label(theme, "", 15f, theme.text).apply {
    revealWords(nextMessage())
    background = GradientDrawable().apply {
        setColor(color(theme.surface))
        cornerRadius = px(theme.buttonRadius.coerceAtMost(20)).toFloat()
    }
    setPadding(px(18), px(14), px(18), px(14))
    layoutParams = LinearLayout.LayoutParams(px(312), LinearLayout.LayoutParams.WRAP_CONTENT)
        .apply { topMargin = px(8); bottomMargin = px(8) }
}

/** Troca a frase, de novo palavra por palavra. */
fun TextView.showNextMessage() = revealWords(nextMessage(text.toString()))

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
        addView(messageCard(theme))
        addView(button(theme, "Sim, terminei", theme.primary, true, onFinished))
        addView(button(theme, "Estou procrastinando", theme.alert, false, onProcrastinating))
        animateIn()
    }

/** Tela de bloqueio; quem a usa atualiza o `ring` a cada segundo. */
class BlockedScreen(val view: View, val ring: RingView, val message: TextView)

fun Context.blockedScreen(theme: Theme, title: String, step: String, onHome: () -> Unit): BlockedScreen {
    val ring = RingView(this, theme, 0.05f).apply { label = "" }
    val message = messageCard(theme)
    val root = screen(theme).apply {
        addView(label(theme, title, 26f, theme.text, title = true))
        addView(ring, LinearLayout.LayoutParams(px(200), px(200)).apply { topMargin = px(16); bottomMargin = px(16) })
        if (step.isNotBlank()) addView(label(theme, "Seu primeiro passo: $step", 16f, theme.text))
        addView(message)
        addView(button(theme, "Ir para o início", theme.primary, false, onHome))
        animateIn()
    }
    return BlockedScreen(root, ring, message)
}
