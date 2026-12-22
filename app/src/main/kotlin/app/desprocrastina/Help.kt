package app.desprocrastina

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.desprocrastina.core.Pomodoro
import app.desprocrastina.core.PomodoroConfig

private val QUICK = PomodoroConfig(focus = 5, shortBreak = 0, longBreak = 0, rounds = 1)

private val ARTICLES = listOf(
    "Por que a gente adia" to listOf(
        "Adiar quase nunca é preguiça. A pesquisa de Sirois e Pychyl descreve a procrastinação como um jeito de fugir do desconforto que a tarefa provoca: tédio, medo de errar, não saber por onde começar.",
        "Fugir alivia na hora, e por isso o hábito se repete. A tarefa continua lá, agora com menos tempo.",
        "O que ajuda é diminuir o desconforto do começo, não se cobrar mais.",
    ),
    "O começo é o pedágio" to listOf(
        "Para muita gente, os primeiros minutos são os mais difíceis. Depois que a tarefa está aberta e em andamento, continuar costuma custar menos.",
        "Por isso combine pouco: 5 minutos, com permissão para parar no fim. O objetivo é atravessar a entrada.",
        "Há também uma tendência a querer retomar o que ficou pela metade. Deixar algo começado já puxa você de volta.",
    ),
    "Como dividir uma tarefa" to listOf(
        "Tarefa genérica trava: \"estudar\", \"arrumar a casa\", \"fazer o TCC\". Você não sabe o que fazer com as mãos.",
        "Pergunte: qual é a próxima ação que alguém conseguiria me ver fazendo? \"Estudar\" vira \"abrir o capítulo 3 e ler a primeira página\".",
        "Se o passo ainda dá preguiça, divida de novo até caber em 2 minutos.",
        "Escreva só os 3 próximos passos. Planejar tudo também vira adiamento.",
    ),
    "Planos \"quando, então\"" to listOf(
        "Decida antes quando e onde vai começar: \"Quando eu terminar o café, então abro o relatório na mesa\".",
        "Esse tipo de plano é bem estudado (Gollwitzer e Sheeran, 2006) e ajuda principalmente a dar a partida. Funciona quando você quer mesmo a meta.",
    ),
    "Outros métodos" to listOf(
        "Regra dos 2 minutos: se leva menos de 2 minutos, faça agora.",
        "Pior primeiro rascunho: se permita fazer mal feito na primeira versão. Corrigir é mais fácil que criar do zero.",
        "Celular longe: deixar em outro cômodo tira a tentação da mão.",
        "Uma aba só: feche o que não é da tarefa antes de começar.",
    ),
)

/** `onFocus` abre a tela preta de foco. */
@Composable
fun Help(onFocus: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var config by remember { mutableStateOf(prefs.chosenConfig) }
    var task by remember { mutableStateOf(prefs.planTask) }
    var step by remember { mutableStateOf(prefs.planStep) }
    var whenWhere by remember { mutableStateOf(prefs.planWhen) }
    var pending by remember { mutableStateOf(QUICK) }
    val running = Pomodoro.at(prefs.pomodoroStartedAt, System.currentTimeMillis(), prefs.pomodoroConfig) != null

    fun run(chosen: PomodoroConfig) {
        PomodoroControl.start(context, chosen)
        onFocus()
    }
    // Sem permissão de notificação o timer funciona igual, só não avisa.
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { run(pending) }
    fun start(chosen: PomodoroConfig) {
        pending = chosen
        if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else run(chosen)
    }
    fun set(next: PomodoroConfig) {
        config = next
        prefs.chosenConfig = next
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("O começo é o mais difícil", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Você não precisa terminar agora. Só começar.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (running) item {
            OutlinedButton(onClick = onFocus, modifier = Modifier.fillMaxWidth()) { Text("Voltar para a tela de foco") }
        }
        item {
            Section("Só 5 minutos", highlight = true) {
                Text("Comece sem compromisso de continuar. As redes ficam bloqueadas enquanto isso.")
                Button(onClick = { start(QUICK) }) { Text("Começar 5 minutos") }
            }
        }
        item {
            Section("Planeje o começo") {
                Field("1. Qual é a tarefa?", task) { task = it; prefs.planTask = it }
                Field("2. Primeiro passo, bem pequeno", step) { step = it; prefs.planStep = it }
                Field("3. Quando e onde?", whenWhere) { whenWhere = it; prefs.planWhen = it }
                Button(onClick = { start(QUICK) }, enabled = step.isNotBlank()) { Text("Começar por esse passo") }
            }
        }
        item {
            Section("Pomodoro") {
                Text("Foco, pausa, foco. Escolha os tempos.")
                Stepper("Foco", config.focus, "min", 5..120, 5) { set(config.copy(focus = it)) }
                Stepper("Pausa curta", config.shortBreak, "min", 1..60, 1) { set(config.copy(shortBreak = it)) }
                Stepper("Pausa longa", config.longBreak, "min", 5..60, 5) { set(config.copy(longBreak = it)) }
                Stepper("Ciclos", config.rounds, "", 1..8, 1) { set(config.copy(rounds = it)) }
                Button(onClick = { start(config) }) { Text("Iniciar Pomodoro") }
            }
        }
        item { Text("Entenda", style = MaterialTheme.typography.titleMedium) }
        items(ARTICLES, key = { it.first }) { (title, paragraphs) -> Article(title, paragraphs) }
    }
}

@Composable
private fun Section(title: String, highlight: Boolean = false, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = if (highlight) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Stepper(label: String, value: Int, unit: String, range: IntRange, step: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = { onChange((value - step).coerceIn(range)) }, enabled = value > range.first) { Text("−") }
        Text("$value $unit".trim(), fontWeight = FontWeight.Bold)
        TextButton(onClick = { onChange((value + step).coerceIn(range)) }, enabled = value < range.last) { Text("+") }
    }
}

@Composable
private fun Article(title: String, paragraphs: List<String>) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().animateContentSize().clickable { open = !open },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text((if (open) "▾  " else "▸  ") + title, style = MaterialTheme.typography.titleMedium)
            if (open) paragraphs.forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
