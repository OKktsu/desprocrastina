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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Home() } }
    }
}

private fun isServiceEnabled(context: android.content.Context): Boolean {
    val me = ComponentName(context, GuardService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
    return enabled.split(':').any { it.equals(me, ignoreCase = true) }
}

@Composable
private fun Home() {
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
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("desprocrastina", style = MaterialTheme.typography.headlineMedium) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (serviceOn) "✅ Ativo" else "⚠️ Desligado", style = MaterialTheme.typography.titleMedium)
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 15, 30).forEach { m ->
                    FilterChip(
                        selected = blockMin == m,
                        onClick = { blockMin = m; prefs.blockMinutes = m },
                        label = { Text("$m min") },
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
