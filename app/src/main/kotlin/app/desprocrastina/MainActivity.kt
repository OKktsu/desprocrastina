package app.desprocrastina

import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.IconButton
import androidx.compose.material3.DrawerValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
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
            MaterialTheme(colorScheme = theme.colorScheme(), typography = TYPE) {
                Surface(Modifier.fillMaxSize()) {
                    var tab by rememberSaveable { mutableStateOf(PANEL) }
                    var focus by rememberSaveable { mutableStateOf(false) }
                    val drawer = rememberDrawerState(DrawerValue.Closed)
                    val scope = rememberCoroutineScope()
                    BackHandler(enabled = !focus && (drawer.isOpen || tab != PANEL)) {
                        if (drawer.isOpen) scope.launch { drawer.close() } else tab = PANEL
                    }
                    if (focus) FocusScreen { focus = false }
                    else ModalNavigationDrawer(
                        drawerState = drawer,
                        drawerContent = {
                            ModalDrawerSheet(drawerContainerColor = MaterialTheme.colorScheme.surfaceVariant) {
                                Text("desprocrastina", Modifier.padding(28.dp), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                PAGES.forEachIndexed { i, name ->
                                    NavigationDrawerItem(
                                        label = { Text(name, fontSize = 18.sp) },
                                        selected = tab == i,
                                        onClick = { tab = i; scope.launch { drawer.close() } },
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                    )
                                }
                            }
                        },
                    ) {
                        Column(Modifier.safeDrawingPadding()) {
                            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                MenuButton { scope.launch { drawer.open() } }
                                Text(PAGES[tab], Modifier.weight(1f).padding(start = 8.dp), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Box(Modifier.weight(1f)) {
                                when (tab) {
                                    PANEL -> Dashboard(onSettings = { tab = SETTINGS }, onStart = { tab = START })
                                    START -> Help { focus = true }
                                    else -> SettingsPage(theme) { theme = it; prefs.themeId = it.id }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val PANEL = 0
private const val START = 1
private const val SETTINGS = 2
private val PAGES = listOf("Painel", "Começar", "Ajustes")

/** Os três tracinhos, no canto de cima. */
@Composable
private fun MenuButton(onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onBackground
    IconButton(onClick, Modifier.semantics { contentDescription = "Abrir menu" }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { Box(Modifier.width(20.dp).height(2.dp).background(color)) }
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

internal fun isServiceEnabled(context: android.content.Context): Boolean {
    val me = ComponentName(context, GuardService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPage(theme: Theme, onTheme: (Theme) -> Unit) {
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

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 24.dp),
    ) {
        item {
            Text(
                if (serviceOn) "Ativo." else "Desligado.",
                style = huge(56),
                color = if (serviceOn) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.error,
            )
            Text(
                if (serviceOn) "Vou perguntar quando você abrir uma rede."
                else "Ative \"desprocrastina\" em Acessibilidade para eu saber quando você abre uma rede social. Só leio o nome do app, nunca o conteúdo da tela.",
                Modifier.padding(top = 12.dp),
                color = muted,
            )
            if (!serviceOn) SolidButton("Abrir acessibilidade", Modifier.padding(top = 20.dp)) {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        item { Label("Tempo de bloqueio") }
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(1, 5, 10, 15, 30).forEach { m -> Pick("$m min", blockMin == m) { blockMin = m; prefs.blockMinutes = m } }
            }
        }
        item { Label("Tema") }
        item {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                THEMES.forEach { t -> Pick(t.label, theme.id == t.id) { onTheme(t) } }
            }
        }
        item { Label("Redes monitoradas") }
        items(KNOWN_APPS) { app ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun Label(text: String) {
    Text(text, Modifier.padding(top = 32.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
