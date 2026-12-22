package app.desprocrastina

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.PomodoroPhase
import kotlinx.coroutines.delay

private val METHODS = listOf(
    "Regra dos 2 minutos" to "Se a tarefa leva menos de 2 minutos, faça agora. Se leva mais, comece só pelos 2 primeiros.",
    "Só 5 minutos" to "Combine consigo trabalhar 5 minutos e depois decidir se continua. O difícil é começar.",
    "Passos pequenos" to "Quebre a tarefa até o próximo passo ficar óbvio: em vez de \"fazer o relatório\", \"abrir o arquivo\".",
)

@Composable
fun Help() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var startedAt by remember { mutableStateOf(prefs.pomodoroStartedAt) }
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        PomodoroControl.schedule(context)
        while (true) {
            clock = System.currentTimeMillis()
            startedAt = prefs.pomodoroStartedAt
            delay(500)
        }
    }

    fun start() {
        PomodoroControl.start(context)
        startedAt = prefs.pomodoroStartedAt
        clock = System.currentTimeMillis()
    }
    // Sem permissão de notificação o timer funciona igual, só não avisa.
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }

    val now = Pomodoro.at(startedAt, clock)
    val card = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(Modifier.fillMaxWidth(), colors = card) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Pomodoro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (now == null) "25 min de foco, 5 de pausa. No 4º, pausa de 15."
                        else "${now.phase.title} · ${now.round} de ${Pomodoro.ROUNDS}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    val left = now?.let { it.endsAt - clock } ?: PomodoroPhase.FOCUS.millis
                    TimerRing(left.toFloat() / (now?.phase ?: PomodoroPhase.FOCUS).millis, left)
                    if (now != null) Text(now.phase.instruction, textAlign = TextAlign.Center)
                    if (now == null) {
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else start()
                        }) { Text("Iniciar Pomodoro") }
                    } else {
                        OutlinedButton(onClick = { PomodoroControl.stop(context); startedAt = 0 }) { Text("Parar") }
                    }
                }
            }
        }
        item { Text("Outros métodos", style = MaterialTheme.typography.titleMedium) }
        items(METHODS) { (title, text) -> InfoCard(title, text) }
        item { Text("Como parar de procrastinar", style = MaterialTheme.typography.titleMedium) }
        item { InfoCard("Em breve", "Vamos montar este conteúdo juntos.") }
    }
}

@Composable
private fun TimerRing(fraction: Float, left: Long) {
    val track = MaterialTheme.colorScheme.outline
    val color = MaterialTheme.colorScheme.primary
    val seconds = (left + 999) / 1000
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 10.dp.toPx()
            val box = Size(size.width - width, size.height - width)
            val corner = Offset(width / 2, width / 2)
            drawArc(track, 0f, 360f, false, corner, box, style = Stroke(width))
            drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, corner, box, style = Stroke(width))
        }
        Text("%d:%02d".format(seconds / 60, seconds % 60), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
