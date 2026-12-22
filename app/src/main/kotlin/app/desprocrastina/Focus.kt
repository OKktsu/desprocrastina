package app.desprocrastina

import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.em
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.BoxWithConstraints
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.PomodoroNow
import app.desprocrastina.core.PomodoroPhase
import kotlinx.coroutines.delay

private val WHITE = Color(0xFFF2F5F3)
private val GRAY = Color(0xFF9AA8A1)
private val FOCUS = Color(0xFFFF5A2C)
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
        while (true) {
            now = current()
            clock = System.currentTimeMillis()
            if (now == null) onClose()
            delay(250)
        }
    }
    BackHandler(onBack = onClose)

    val phase = now ?: return
    val rest = phase.phase != PomodoroPhase.FOCUS
    val accent = if (rest) REST else FOCUS
    val left = (phase.endsAt - clock).coerceAtLeast(0)
    val seconds = (left + 999) / 1000

    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when {
                rest -> "hora de descansar"
                phase.rounds == 1 -> "foco"
                else -> "foco ${phase.round} / ${phase.rounds}"
            },
            color = if (rest) accent else GRAY,
        )
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Calculado em dp, para o relógio caber mesmo com a fonte do sistema grande.
            val size = with(LocalDensity.current) { min(maxWidth * 0.36f, maxHeight * 0.8f).toSp() }
            Text(
                "%02d:%02d".format(seconds / 60, seconds % 60),
                color = WHITE, fontFamily = INTER, fontWeight = FontWeight.Light, fontSize = size,
                letterSpacing = (-0.03).em, maxLines = 1, softWrap = false,
            )
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF222222))) {
            Box(Modifier.fillMaxWidth((left.toFloat() / phase.millis).coerceIn(0f, 1f)).height(3.dp).background(accent))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onClose) { Text("Sair", color = GRAY) }
            TextButton(onClick = { PomodoroControl.stop(context); onClose() }) { Text("Encerrar", color = GRAY) }
        }
    }
}
