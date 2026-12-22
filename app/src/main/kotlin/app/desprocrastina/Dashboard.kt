package app.desprocrastina

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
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
import app.desprocrastina.core.DayStats
import app.desprocrastina.core.KNOWN_APPS
import app.desprocrastina.core.Report
import app.desprocrastina.core.formatDuration
import app.desprocrastina.core.summarize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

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
    val card = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!access) item {
            Card(Modifier.fillMaxWidth(), colors = card) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Falta uma permissão", style = MaterialTheme.typography.titleMedium)
                    Text("Para medir o tempo, ative \"desprocrastina\" em Acesso ao uso. Os dados ficam só no seu celular.")
                    Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                        Text("Permitir acesso ao uso")
                    }
                }
            }
        }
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
        item {
            Column {
                Text("Tempo nas redes", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatDuration(report.total), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Procrastinando" to report.procrastinating, "Terminei" to report.finished).forEach { (name, n) ->
                    Card(Modifier.weight(1f), colors = card) {
                        Column(Modifier.padding(14.dp)) {
                            Text("$n", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (length > 1) item { Card(Modifier.fillMaxWidth(), colors = card) { key(length) { DayChart(report) } } }
        item { Text("Onde o tempo foi", style = MaterialTheme.typography.titleMedium) }
        if (report.ranking.isEmpty()) item {
            Text("Nada medido neste período ainda.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(report.ranking, key = { "$length-${it.first}" }) { (name, ms) ->
            RankingRow(name, ms, ms.toFloat() / report.ranking.first().second)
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
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Por dia", style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun RankingRow(name: String, ms: Long, fraction: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name)
            Text(formatDuration(ms), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            Modifier.fillMaxWidth(grow(fraction).coerceAtLeast(0.02f)).height(10.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
        )
    }
}
