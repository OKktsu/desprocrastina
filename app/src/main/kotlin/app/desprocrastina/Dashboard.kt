package app.desprocrastina

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
fun Dashboard(onSettings: () -> Unit, onStart: () -> Unit) {
    val context = LocalContext.current
    val store = remember { StatsStore(context) }
    var days by remember { mutableStateOf<Map<LocalDate, DayStats>>(emptyMap()) }
    var access by remember { mutableStateOf(store.hasUsageAccess()) }
    var length by remember { mutableStateOf(7) }
    var resumes by remember { mutableStateOf(0) }
    var serviceOn by remember { mutableStateOf(isServiceEnabled(context)) }

    // Recarrega ao voltar para o app (inclusive das configurações).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) resumes++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(resumes) {
        access = store.hasUsageAccess()
        serviceOn = isServiceEnabled(context)
        days = withContext(Dispatchers.IO) {
            store.refresh(Prefs(context).monitored)
            store.load()
        }
    }

    val report = summarize(days, LocalDate.now(), length, ::labelOf)
    val colors = MaterialTheme.colorScheme
    val muted = colors.onSurfaceVariant

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!serviceOn) item {
            Block(title = "Desligado") {
                Text("Ative \"desprocrastina\" em Acessibilidade para eu perguntar quando você abrir uma rede.", color = muted)
                SolidButton("Abrir acessibilidade") { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
        }
        if (!access) item {
            Block(title = "Medir o tempo") {
                Text("Ative \"desprocrastina\" em Acesso ao uso. Os dados ficam só no seu celular.", color = muted)
                SolidButton("Permitir acesso ao uso") { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Nas redes", Modifier.weight(1f), color = muted)
                listOf(1 to "hoje", 7 to "7 dias", 30 to "30 dias").forEach { (n, name) -> Pick(name, length == n) { length = n } }
            }
        }
        item { BigTime(report.total) }
        item {
            val before = report.previousTotal
            val diff = report.total - (before ?: 0L)
            when {
                before == null -> Text("Ainda sem período anterior para comparar.", color = muted)
                abs(diff) < 60_000 -> Text("Igual ao período anterior.", color = muted)
                else -> Text(
                    "${if (diff < 0) "↓" else "↑"} ${formatDuration(abs(diff))} a ${if (diff < 0) "menos" else "mais"} que antes",
                    color = colors.primary, fontWeight = FontWeight.SemiBold,
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Count(report.finished, "terminei", colors.onBackground, Modifier.weight(1f))
                Count(report.procrastinating, "procrastinei", colors.error, Modifier.weight(1f))
            }
        }
        item { SolidButton("Começar 5 minutos", onClick = onStart) }
        if (length > 1) item { Block(title = "Tempo por dia") { key(length) { DayChart(report) } } }
        item {
            Block(title = "Por app") {
                if (report.ranking.isEmpty()) Text("Nada medido neste período ainda.", color = muted)
                report.ranking.forEachIndexed { i, row ->
                    AppLine(row, share(row.ms, report.total), top = i == 0 && row.ms > 0)
                }
            }
        }
        item { LineButton("Ajustes: apps e bloqueio", onClick = onSettings) }
    }
}

private fun share(ms: Long, total: Long) = if (total > 0) (100.0 * ms / total).roundToInt() else 0

/** "6h58"; abaixo de uma hora, "42 min". */
@Composable
private fun BigTime(total: Long) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val minutes by animateIntAsState(if (shown) (total / 60_000).toInt() else 0, tween(800), label = "total")
    val text = if (minutes >= 60) "${minutes / 60}h%02d".format(minutes % 60) else "$minutes min"
    Text(text, style = huge(80), maxLines = 1)
}

@Composable
private fun AppLine(row: AppRow, share: Int, top: Boolean) {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(color = colors.outline)
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(row.label, style = MaterialTheme.typography.titleLarge, color = if (top) colors.primary else colors.onBackground)
            Text(
                "$share% · terminei ${row.finished} · procrastinei ${row.procrastinating}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Text(formatDuration(row.ms), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Count(n: Int, label: String, color: Color, modifier: Modifier) {
    Block(modifier) {
        Text("$n", style = huge(40), color = color)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(if (report.perDay.size > 7) 2.dp else 6.dp)) {
            report.perDay.forEachIndexed { i, (_, value) ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { selected = i },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .fillMaxHeight(grow(value.toFloat() / max).coerceAtLeast(0.01f))
                            .background(if (i == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    )
                }
            }
        }
        Text("${date.format(DAY_FORMAT)} · ${formatDuration(ms)}", style = MaterialTheme.typography.labelMedium, color = muted)
    }
}
