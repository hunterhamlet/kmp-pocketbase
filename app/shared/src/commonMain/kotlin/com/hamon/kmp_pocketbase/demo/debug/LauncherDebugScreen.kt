package com.hamon.kmp_pocketbase.demo.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hamon.kmp_pocketbase.authui.api.AuthUiOAuth2Launcher
import com.hamon.kmp_pocketbase.authui.api.rememberOAuth2Launcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private const val TEST_URL = "https://pocketbase.io"

@Composable
internal fun LauncherDebugScreen(onBack: () -> Unit) {
    val launcher = rememberOAuth2Launcher()
    val scope = rememberCoroutineScope()
    val events = remember { mutableStateListOf<String>() }
    val log: (String) -> Unit = { events.add(0, it) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().padding(24.dp),
    ) {
        TextButton(onClick = onBack) { Text("← Volver") }
        Text("Prueba de OAuth2Launcher", style = MaterialTheme.typography.titleLarge)
        Button(
            onClick = { launcher.runUserDismissTest(scope, log) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("1. Abrir y esperar a que TÚ lo cierres") }
        Button(
            onClick = { launcher.runAppCloseTest(scope, log) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("2. Abrir y que la APP lo cierre en 10s") }
        TextButton(onClick = { events.clear() }) { Text("Limpiar eventos") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(events) { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

private fun AuthUiOAuth2Launcher.runUserDismissTest(
    scope: CoroutineScope,
    log: (String) -> Unit,
) {
    prepare()
    scope.launch {
        runCatching {
            log("Abriendo…")
            open(TEST_URL)
            log("Abierto. Ciérralo tú (botón cerrar / deslizar)")
            awaitDismissed()
            log("✅ Detectado: cerrado por el usuario")
        }.onFailure { log("❌ Error: ${it.message}") }
    }
}

private fun AuthUiOAuth2Launcher.runAppCloseTest(
    scope: CoroutineScope,
    log: (String) -> Unit,
) {
    prepare()
    scope.launch {
        runCatching {
            log("Abriendo…")
            open(TEST_URL)
            log("Abierto. No lo cierres: la app lo cerrará en 10s")
            val dismissedByUser = withTimeoutOrNull(10.seconds) { awaitDismissed() } != null
            if (dismissedByUser) {
                log("Lo cerraste antes de los 10s")
            } else {
                close()
                log("✅ close() llamado: ¿se cerró solo el navegador?")
            }
        }.onFailure { log("❌ Error: ${it.message}") }
    }
}
