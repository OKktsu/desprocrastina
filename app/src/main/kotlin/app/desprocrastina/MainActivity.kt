package app.desprocrastina

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.desprocrastina.core.KNOWN_APPS
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import app.desprocrastina.core.THEMES
import app.desprocrastina.core.Theme
import app.desprocrastina.core.themeById

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val prefs = remember { Prefs(this) }
            var theme by remember { mutableStateOf(themeById(prefs.themeId)) }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !theme.dark
                    isAppearanceLightNavigationBars = !theme.dark
                }
            }
            MaterialTheme(colorScheme = theme.colorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    var tab by rememberSaveable { mutableStateOf(0) }
                    var focus by rememberSaveable { mutableStateOf(false) }
                    if (focus) FocusScreen { focus = false }
                    else Column(Modifier.safeDrawingPadding()) {
                        TabRow(selectedTabIndex = tab) {
                            listOf("Início", "Painel", "Ajuda").forEachIndexed { i, name ->
                                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(name) })
                            }
                        }
                        when (tab) {
                            0 -> Home(theme) { theme = it; prefs.themeId = it.id }
                            1 -> Dashboard(theme.chipRadius)
                            else -> Help { focus = true }
                        }
                    }
                }
            }
        }
    }
}

private fun String.toColor() = Color(android.graphics.Color.parseColor(this))

private fun Theme.colorScheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = primary.toColor(), onPrimary = onPrimary.toColor(),
    secondaryContainer = primary.toColor(), onSecondaryContainer = onPrimary.toColor(),
    background = bg.toColor(), onBackground = text.toColor(),
    surface = bg.toColor(), onSurface = text.toColor(),
    surfaceVariant = surface.toColor(), onSurfaceVariant = muted.toColor(),
    surfaceContainerHighest = surface.toColor(),
    outline = line.toColor(), outlineVariant = line.toColor(),
    error = alert.toColor(),
)

private fun isServiceEnabled(context: android.content.Context): Boolean {
    val me = ComponentName(context, GuardService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Home(theme: Theme, onTheme: (Theme) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var serviceOn by remember { mutableStateOf(isServiceEnabled(context)) }
    var monitored by remember { mutableStateOf(prefs.monitored) }
    var blockMin by remember { mutableStateOf(prefs.blockMinutes) }

    // Reverifica quando volta das configurações de acessibilidade.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) serviceOn = isServiceEnabled(context) }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    LazyColumn(
        modifier = Modifier.padding(horizontal = 20.dp),
        contentPadding = PaddingValues(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "desprocrastina",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = if (theme.serifTitles) FontFamily.Serif else FontFamily.Default,
            )
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = theme.surface.toColor())) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (serviceOn) "Ativo" else "Desligado",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (serviceOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    if (serviceOn) Text("Vou perguntar quando você abrir uma rede.")
                    if (!serviceOn) {
                        Text("Ative \"desprocrastina\" em Acessibilidade para eu saber quando você abre uma rede social. Só leio o nome do app, nunca o conteúdo da tela.")
                        Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text("Abrir configurações de acessibilidade")
                        }
                    }
                }
            }
        }
        item { Text("Tempo de bloqueio", style = MaterialTheme.typography.titleMedium) }
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 15, 30).forEach { m ->
                    FilterChip(
                        selected = blockMin == m,
                        onClick = { blockMin = m; prefs.blockMinutes = m },
                        label = { Text("$m min") },
                        shape = RoundedCornerShape(theme.chipRadius.dp),
                    )
                }
            }
        }
        item { Text("Tema", style = MaterialTheme.typography.titleMedium) }
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                THEMES.forEach { t ->
                    FilterChip(
                        selected = theme.id == t.id,
                        onClick = { onTheme(t) },
                        label = { Text(t.label) },
                        shape = RoundedCornerShape(theme.chipRadius.dp),
                        leadingIcon = {
                            Box(Modifier.size(14.dp).background(t.primary.toColor(), CircleShape))
                        },
                    )
                }
            }
        }
        item { Text("Redes monitoradas", style = MaterialTheme.typography.titleMedium) }
        items(KNOWN_APPS) { app ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(app.label)
                Switch(
                    checked = app.pkg in monitored,
                    onCheckedChange = { on ->
                        monitored = if (on) monitored + app.pkg else monitored - app.pkg
                        prefs.monitored = monitored
                    },
                )
            }
        }
    }
}
