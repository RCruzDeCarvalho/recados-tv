package pt.ricardo.recadostv

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
private fun BotaoHora(hora: String, mudar: (String) -> Unit) {
    val contexto = LocalContext.current
    OutlinedButton(onClick = {
        val (h, m) = hora.split(":").map { it.toIntOrNull() ?: 0 }.let { it[0] to it.getOrElse(1) { 0 } }
        TimePickerDialog(contexto, { _, nh, nm -> mudar("%02d:%02d".format(nh, nm)) }, h, m, true).show()
    }) { Text(hora) }
}

@Composable
private fun Interruptor(titulo: String, ligado: Boolean, mudar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = ligado, onCheckedChange = mudar)
    }
}

@Composable
fun Regras(regras: RegrasTV?, ocupado: Boolean, ler: () -> Unit, guardar: (RegrasTV) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (regras == null) {
            // Sem ler primeiro, gravar apagaria as regras que já estão no PC
            Text("Ainda não li as regras do PC de casa.")
            Button(onClick = ler, enabled = !ocupado) { Text("Ler do PC") }
            return@Column
        }
        var desligar by remember(regras) { mutableStateOf(regras.desligar) }
        var ate by remember(regras) { mutableStateOf(regras.ate.ifEmpty { "07:00" }) }
        var limite by remember(regras) { mutableStateOf(if (regras.limite > 0) regras.limite.toString() else "") }
        var comLimite by remember(regras) { mutableStateOf(regras.limite > 0) }
        var recados by remember(regras) { mutableStateOf(regras.recados) }
        var hora by remember { mutableStateOf("19:30") }
        var texto by remember { mutableStateOf("") }

        Interruptor("Hora de desligar", desligar.isNotEmpty()) { desligar = if (it) "21:30" else "" }
        if (desligar.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Das")
                BotaoHora(desligar) { desligar = it }
                Text("até às")
                BotaoHora(ate) { ate = it }
            }
        }

        Interruptor("Limite por dia", comLimite) {
            comLimite = it
            if (it && limite.isEmpty()) limite = "120"
        }
        if (comLimite) {
            OutlinedTextField(
                value = limite,
                onValueChange = { novo -> limite = novo.filter { it.isDigit() }.take(4) },
                label = { Text("Minutos de TV por dia") },
                supportingText = { Text(duracao(limite.toIntOrNull() ?: 0)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        }

        HorizontalDivider()
        Text("Recados todos os dias", style = MaterialTheme.typography.titleMedium)
        recados.forEachIndexed { i, r ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.hora}  ${r.texto}", Modifier.weight(1f))
                IconButton(onClick = { recados = recados.filterIndexed { n, _ -> n != i } }) {
                    Icon(Icons.Filled.Delete, "Apagar o recado das ${r.hora}")
                }
            }
        }
        if (recados.size < 10) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoHora(hora) { hora = it }
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it.take(MAXIMO) },
                    label = { Text("Recado") },
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(
                onClick = {
                    recados = (recados + Recado(hora, texto.trim())).sortedBy { it.hora }
                    texto = ""
                },
                enabled = texto.isNotBlank(),
            ) { Text("Juntar recado") }
        }

        Button(
            onClick = {
                val minutos = if (comLimite) limite.toIntOrNull() ?: 0 else 0
                // Um recado escrito mas por juntar também conta
                val todos = if (texto.isBlank()) recados else recados + Recado(hora, texto.trim())
                texto = ""
                guardar(RegrasTV(desligar, ate, minutos, todos))
            },
            enabled = !ocupado,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Guardar no PC") }
        TextButton(onClick = ler, enabled = !ocupado) { Text("Voltar a ler do PC") }
    }
}
