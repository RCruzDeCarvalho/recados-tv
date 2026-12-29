package pt.ricardo.recadostv

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
private fun Fila(ocupado: Boolean, vararg botoes: Pair<String, () -> Unit>) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        botoes.forEach { (nome, fazer) ->
            FilledTonalButton(
                onClick = fazer,
                enabled = !ocupado,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) { Text(nome) }
        }
    }
}

@Composable
fun Comando(
    ocupado: Boolean,
    bloqueada: Boolean,
    tempos: String,
    comandar: (String) -> Unit,
    mudarBloqueio: (Boolean) -> Unit,
    perguntarTempos: () -> Unit,
    mostrarNaTv: () -> Unit,
) {
    var confirmar by rememberSaveable { mutableStateOf(false) }
    val contexto = LocalContext.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = { comandar("#agora") },
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("O que está a dar agora?") }
        Fila(ocupado, "Volume −" to { comandar("#tv vol-") }, "Silêncio" to { comandar("#tv mudo") },
            "Volume +" to { comandar("#tv vol+") })
        Fila(ocupado, "MEO" to { comandar("#tv meo") }, "Netflix" to { comandar("#tv netflix") },
            "YouTube" to { comandar("#tv youtube") })
        Fila(ocupado, "Ligar a TV" to { comandar("#ligar") })

        if (bloqueada) {
            Button(
                onClick = { mudarBloqueio(false) },
                enabled = !ocupado,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Desbloquear TV") }
        } else {
            OutlinedButton(
                onClick = { confirmar = true },
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Bloquear TV") }
        }

        HorizontalDivider()
        OutlinedButton(
            onClick = perguntarTempos,
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Quanto se viu hoje?") }
        if (tempos.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tempos, Modifier.padding(16.dp)) }
            Fila(ocupado, "Mostrar na TV" to mostrarNaTv, "Partilhar" to {
                val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tempos)
                contexto.startActivity(Intent.createChooser(envio, "Partilhar tempos"))
            })
        }
    }

    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("Bloquear a TV?") },
            text = { Text("A TV desliga-se e volta a desligar-se sempre que a ligarem, até desbloqueares.") },
            confirmButton = {
                TextButton(onClick = { confirmar = false; mudarBloqueio(true) }) { Text("Bloquear") }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } },
        )
    }
}
