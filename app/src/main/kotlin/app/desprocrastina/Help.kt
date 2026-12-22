package app.desprocrastina

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.MaterialTheme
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

    var plan by rememberSaveable { mutableStateOf(false) }
    var times by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 28.dp),
        contentPadding = PaddingValues(vertical = 32.dp),
    ) {
        item {
            Text("Começar", color = muted)
            Text("Só o\nprimeiro\npasso.", Modifier.padding(top = 40.dp, bottom = 32.dp), style = huge(64))
        }
        if (running) item { LineButton("Voltar para a tela de foco", Modifier.padding(bottom = 24.dp), onFocus) }
        item {
            Field("Qual é ele?", step) { step = it; prefs.planStep = it }
            Toggle("Planejar melhor", plan) { plan = !plan }
            if (plan) {
                Field("Qual é a tarefa?", task) { task = it; prefs.planTask = it }
                Field("Quando e onde?", whenWhere) { whenWhere = it; prefs.planWhen = it }
            }
            SolidButton("Começar · 5 min", Modifier.padding(top = 16.dp)) { start(QUICK) }
            LineButton("Pomodoro ${config.focus} / ${config.shortBreak}", Modifier.padding(top = 12.dp)) { start(config) }
            Toggle("Ajustar tempos", times) { times = !times }
            if (times) {
                Stepper("Foco", config.focus, "min", 5..120, 5) { set(config.copy(focus = it)) }
                Stepper("Pausa curta", config.shortBreak, "min", 1..60, 1) { set(config.copy(shortBreak = it)) }
                Stepper("Pausa longa", config.longBreak, "min", 5..60, 5) { set(config.copy(longBreak = it)) }
                Stepper("Ciclos", config.rounds, "", 1..8, 1) { set(config.copy(rounds = it)) }
            }
            Spacer(Modifier.height(32.dp))
        }
        items(ARTICLES, key = { it.first }) { (title, paragraphs) -> Article(title, paragraphs) }
    }
}

@Composable
private fun Toggle(label: String, open: Boolean, onClick: () -> Unit) {
    Text(
        (if (open) "▾  " else "▸  ") + label,
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value, onChange,
        label = { Text(label) },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge,
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            unfocusedIndicatorColor = colors.outline,
        ),
    )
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
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Column(
        Modifier.fillMaxWidth().animateContentSize().clickable { open = !open }.padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title + if (open) "  ↓" else "  →", style = MaterialTheme.typography.titleLarge)
        if (open) paragraphs.forEach { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
