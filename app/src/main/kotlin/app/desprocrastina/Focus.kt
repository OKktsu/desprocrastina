package app.desprocrastina

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.PomodoroNow
import app.desprocrastina.core.PomodoroPhase
import app.desprocrastina.core.nextMessage
import kotlinx.coroutines.delay

private val WHITE = Color(0xFFF2F5F3)
private val GRAY = Color(0xFF9AA8A1)
private val FOCUS = Color(0xFF5FD39A)
private val REST = Color(0xFF8AB4FF)

/** Tela preta, cheia e sempre acesa, com o tempo passando. `onClose` volta para o app. */
@Composable
fun FocusScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember { Prefs(context) }
    fun current(): PomodoroNow? = Pomodoro.at(prefs.pomodoroStartedAt, System.currentTimeMillis(), prefs.pomodoroConfig)
    var now by remember { mutableStateOf(current()) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    var message by remember { mutableStateOf(nextMessage()) }

    DisposableEffect(Unit) {
        val window = (view.context as Activity).window
        val bars = WindowCompat.getInsetsController(window, view)
        val lightStatus = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = false
            bars.show(WindowInsetsCompat.Type.systemBars())
            bars.isAppearanceLightStatusBars = lightStatus
        }
    }
    LaunchedEffect(Unit) {
        var ticks = 0
        while (true) {
            now = current()
            clock = System.currentTimeMillis()
            if (now == null) onClose()
            delay(250)
            if (++ticks % 60 == 0) message = nextMessage(message)
        }
    }
    BackHandler(onBack = onClose)

    val phase = now ?: return
    val rest = phase.phase != PomodoroPhase.FOCUS
    val accent = if (rest) REST else FOCUS
    val left = (phase.endsAt - clock).coerceAtLeast(0)
    val seconds = (left + 999) / 1000

    Column(
        Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text(
            when {
                rest -> "HORA DE DESCANSAR"
                phase.rounds == 1 -> "FOCO"
                else -> "FOCO · ${phase.round} DE ${phase.rounds}"
            },
            color = accent, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
        )
        Text("%d:%02d".format(seconds / 60, seconds % 60), color = WHITE, fontSize = 92.sp, fontWeight = FontWeight.ExtraLight)
        Box(Modifier.fillMaxWidth(0.7f).height(4.dp).background(Color(0xFF222222), RoundedCornerShape(2.dp))) {
            Box(
                Modifier.fillMaxWidth((left.toFloat() / phase.millis).coerceIn(0f, 1f)).height(4.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
        }
        Text(
            if (rest) phase.phase.instruction else prefs.planStep.ifBlank { prefs.planTask.ifBlank { "Faça uma coisa só." } },
            color = WHITE, fontSize = 20.sp, textAlign = TextAlign.Center,
        )
        AnimatedContent(
            if (rest) "O próximo foco começa sozinho." else message,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "frase",
        ) { Text(it, color = GRAY, textAlign = TextAlign.Center) }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = onClose) { Text("Voltar", color = GRAY) }
            TextButton(onClick = { PomodoroControl.stop(context); onClose() }) { Text("Encerrar", color = GRAY) }
        }
    }
}
