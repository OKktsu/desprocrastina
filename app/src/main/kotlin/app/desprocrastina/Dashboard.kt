package app.desprocrastina

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.desprocrastina.core.AppRow
import app.desprocrastina.core.DayStats
import app.desprocrastina.core.KNOWN_APPS
import app.desprocrastina.core.Report
import app.desprocrastina.core.formatDuration
import app.desprocrastina.core.summarize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM")

private fun labelOf(pkg: String) = KNOWN_APPS.firstOrNull { it.pkg == pkg }?.label?.substringBefore(" (outras") ?: pkg

@Composable
fun Dashboard(radius: Int) {
    val context = LocalContext.current
    val store = remember { StatsStore(context) }
    var days by remember { mutableStateOf<Map<LocalDate, DayStats>>(emptyMap()) }
    var access by remember { mutableStateOf(store.hasUsageAccess()) }
    var length by remember { mutableStateOf(7) }
    var resumes by remember { mutableStateOf(0) }

    // Recarrega ao voltar para o app (inclusive das configurações).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumes++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumes) {
        access = store.hasUsageAccess()
        days = withContext(Dispatchers.IO) {
            store.refresh(Prefs(context).monitored)
            store.load()
        }
    }

    val report = summarize(days, LocalDate.now(), length, ::labelOf)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!access) item {
            Panel {
                Text("Falta uma permissão", style = MaterialTheme.typography.titleMedium)
                Text("Para medir o tempo, ative \"desprocrastina\" em Acesso ao uso. Os dados ficam só no seu celular.")
                Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                    Text("Permitir acesso ao uso")
                }
            }
        }
        item { Text("Seu painel", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "Hoje", 7 to "7 dias", 30 to "30 dias").forEach { (n, name) ->
                    FilterChip(
                        selected = length == n,
                        onClick = { length = n },
                        label = { Text(name) },
                        shape = RoundedCornerShape(radius.dp),
                    )
                }
            }
        }
        item { Hero(report, length) }
        item { Choices(report) }
        report.ranking.firstOrNull()?.takeIf { it.ms > 0 }?.let { top ->
            item {
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.fillMaxWidth().background(colors.primary, RoundedCornerShape(22.dp)).padding(20.dp),
                ) {
                    Text("O que você mais usou", color = colors.onPrimary)
                    Text(top.label, color = colors.onPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("${formatDuration(top.ms)} · ${share(top.ms, report.total)}% do seu tempo nas redes", color = colors.onPrimary)
                }
            }
        }
        item { Text("Onde o tempo foi", style = MaterialTheme.typography.titleMedium) }
        if (report.ranking.isEmpty()) item {
            Text("Nada medido neste período ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(report.ranking, key = { "$length-${it.label}" }) { row ->
            val max = report.ranking.first().ms.coerceAtLeast(1L)
            AppCard(row, row.ms.toFloat() / max, share(row.ms, report.total))
        }
    }
}

private fun share(ms: Long, total: Long) = if (total > 0) (100.0 * ms / total).roundToInt() else 0
private fun times(n: Int) = if (n == 1) "1 vez" else "$n vezes"

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Número principal, comparação com o período anterior e o gráfico por dia. */
@Composable
private fun Hero(report: Report, length: Int) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val minutes by animateIntAsState(if (shown) (report.total / 60_000).toInt() else 0, tween(800), label = "total")
    Panel {
        Text("Tempo nas redes " + when (length) { 1 -> "hoje"; 7 -> "nos últimos 7 dias"; else -> "nos últimos 30 dias" }, color = muted)
        // Enquanto conta usa os minutos animados; no fim, o valor exato (que pode ser "<1 min").
        val text = if (minutes.toLong() == report.total / 60_000) formatDuration(report.total) else formatDuration(minutes * 60_000L)
        Text(text, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold)
        val before = report.previousTotal
        if (before == null) {
            Text("Ainda sem período anterior para comparar.", color = muted)
        } else {
            val diff = report.total - before
            val than = if (length == 1) "que ontem" else "que nos $length dias antes"
            if (abs(diff) < 60_000) Text("Igual ao período anterior.", color = muted)
            else Text(
                "${if (diff < 0) "▼" else "▲"} ${formatDuration(abs(diff))} a ${if (diff < 0) "menos" else "mais"} $than",
                color = if (diff < 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (length > 1) {
            Text("Média de ${formatDuration(report.total / length)} por dia", color = muted)
            key(length) { DayChart(report) }
        }
    }
}

/** Terminei x procrastinando. */
@Composable
private fun Choices(report: Report) {
    val colors = MaterialTheme.colorScheme
    val total = report.finished + report.procrastinating
    Panel {
        Text("Suas escolhas", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("${report.finished}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                Text("● Terminei", color = colors.primary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${report.procrastinating}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                Text("● Procrastinando", color = colors.error)
            }
        }
        if (total > 0) Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(report.finished to colors.primary, report.procrastinating to colors.error)
                .filter { it.first > 0 }
                .forEach { (n, color) ->
                    Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color, RoundedCornerShape(7.dp)))
                }
        }
        Text(
            if (total == 0) "Suas respostas ao pop-up aparecem aqui."
            else "Você respondeu ao pop-up ${times(total)}. Em ${times(report.procrastinating)} reconheceu que estava procrastinando e parou.",
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppCard(row: AppRow, fraction: Float, share: Int) {
    val colors = MaterialTheme.colorScheme
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).border(2.dp, colors.primary, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Text(row.label.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(row.label, fontWeight = FontWeight.Bold)
                Text("${formatDuration(row.ms)} · $share%", color = colors.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(8.dp).background(colors.outline, RoundedCornerShape(4.dp))) {
                    if (row.ms > 0) Box(
                        Modifier.fillMaxWidth(grow(fraction).coerceAtLeast(0.02f)).fillMaxHeight()
                            .background(colors.primary, RoundedCornerShape(4.dp)),
                    )
                }
                Text(
                    "terminei ${times(row.finished)}  ·  procrastinando ${times(row.procrastinating)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Cresce de zero até [target] quando aparece. O Compose respeita "remover animações" do sistema. */
@Composable
private fun grow(target: Float): Float {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val value by animateFloatAsState(if (shown) target else 0f, tween(700), label = "barra")
    return value
}

@Composable
private fun DayChart(report: Report) {
    var selected by remember { mutableStateOf(report.perDay.lastIndex) }
    val max = report.perDay.maxOf { it.second }.coerceAtLeast(1L)
    val (date, ms) = report.perDay[selected.coerceIn(report.perDay.indices)]
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${date.format(DAY_FORMAT)} · ${formatDuration(ms)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            report.perDay.forEachIndexed { i, (_, value) ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { selected = i },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .fillMaxHeight(grow(value.toFloat() / max).coerceAtLeast(0.01f))
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (i == selected) 1f else 0.55f),
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                            ),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(report.perDay.first().first.format(DAY_FORMAT), style = MaterialTheme.typography.labelSmall)
            Text("hoje", style = MaterialTheme.typography.labelSmall)
        }
    }
}
