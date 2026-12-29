package pt.ricardo.recadostv

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val DIAS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

/** "2026-12-28" -> "28/12 a 3/1" */
private fun intervalo(inicio: String): String = runCatching {
    val dia = Calendar.getInstance().apply { time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(inicio)!! }
    fun curto() = "${dia.get(Calendar.DAY_OF_MONTH)}/${dia.get(Calendar.MONTH) + 1}"
    val de = curto()
    dia.add(Calendar.DAY_OF_MONTH, 6)
    "$de a ${curto()}"
}.getOrDefault(inicio)

/** Gráfico de colunas, um dia por coluna. Tocar numa coluna mostra o valor. */
@Composable
private fun Colunas(dias: List<Int>, escolhido: Int?, escolher: (Int) -> Unit) {
    val maior = dias.maxOrNull()?.coerceAtLeast(1) ?: 1
    val indiceMaior = dias.indexOf(maior)
    Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        dias.forEachIndexed { i, minutos ->
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .clickable { escolher(i) }
                    .semantics { contentDescription = "${DIAS[i]}, ${duracao(minutos)}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        if (i == indiceMaior && minutos > 0) {
                            Text(
                                if (minutos >= 60) "${minutos / 60}h${"%02d".format(minutos % 60)}" else "${minutos}m",
                                style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            )
                        }
                        // 0.85 deixa espaço para o valor por cima da coluna mais alta
                        Box(
                            Modifier.width(24.dp).fillMaxHeight(0.85f * minutos / maior)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha = if (escolhido == null || escolhido == i) 1f else 0.45f,
                                    ),
                                ),
                        )
                    }
                }
                HorizontalDivider()
                Text(DIAS[i], style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun Historico(semanas: List<Semana>, ocupado: Boolean, actualizar: () -> Unit) {
    var semana by rememberSaveable { mutableStateOf(0) }
    var dia by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(onClick = actualizar, enabled = !ocupado, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Actualizar")
        }
        val s = semanas.getOrNull(semana) ?: semanas.firstOrNull()
        if (s == null) {
            Text("Ainda não há semanas guardadas. Toca em Actualizar.")
            return@Column
        }
        Text("Semana de ${intervalo(s.inicio)}", style = MaterialTheme.typography.titleMedium)
        Text(duracao(s.total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Colunas(s.dias, dia) { dia = if (dia == it) null else it }
        dia?.let { Text("${DIAS[it]}  ${duracao(s.dias[it])}") }

        Text("Por app", style = MaterialTheme.typography.titleMedium)
        val maior = s.apps.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        s.apps.forEach { (nome, minutos) ->
            Column {
                Row {
                    Text(nome, Modifier.weight(1f))
                    Text(duracao(minutos), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    Modifier.fillMaxWidth((minutos.toFloat() / maior).coerceAtLeast(0.01f)).height(8.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }

        HorizontalDivider()
        Text("Semanas anteriores", style = MaterialTheme.typography.titleMedium)
        semanas.forEachIndexed { i, outra ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { semana = i; dia = null },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val cor = if (outra == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                Text(intervalo(outra.inicio), Modifier.weight(1f), color = cor)
                Text(duracao(outra.total), color = cor)
            }
        }
    }
}
