package pt.ricardo.recadostv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray

const val MAXIMO = 120

private val FRASES_INICIAIS = listOf(
    "Venham jantar!",
    "Arrumar o quarto, já!",
    "Está na hora de desligar a TV.",
    "Banho! Sim, agora.",
    "Chego daqui a 10 minutos.",
)

private val AVISOS_INICIAIS = listOf(
    "{horas} horas de TV! O Ricardo manda dizer que o sofá já pede férias.",
    "Alerta Ricardo! Esta TV trabalha há {horas} horas sem subsídio de refeição.",
    "O pai Ricardo está a contar. Já lá vão {horas} horas. Ele tem um doutoramento, sabe contar.",
    "{horas} horas! O Ricardo estudou fisiologia e garante que as pernas servem para andar.",
    "Ricardo informa que ao fim de {horas} horas de TV o comando começa a fazer fotossíntese.",
).joinToString("\n")

private val Cores = darkColorScheme(
    primary = Color(0xFF4CC9FF),
    onPrimary = Color(0xFF00263A),
    secondaryContainer = Color(0xFF17264D),
    onSecondaryContainer = Color(0xFFE0F4FF),
    background = Color(0xFF070C1C),
    surface = Color(0xFF070C1C),
    onBackground = Color(0xFFE6EEFF),
    onSurface = Color(0xFFE6EEFF),
    onSurfaceVariant = Color(0xFF9DB0DA),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = Cores) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

@Composable
private fun App() {
    val prefs = LocalContext.current.getSharedPreferences("recados", Context.MODE_PRIVATE)
    var canal by remember { mutableStateOf(prefs.getString("canal", "") ?: "") }
    var assinatura by remember { mutableStateOf(prefs.getString("assinatura", "Pai") ?: "") }
    var avisos by remember { mutableStateOf(prefs.getString("avisos", AVISOS_INICIAIS) ?: "") }
    var frases by remember {
        mutableStateOf(prefs.getString("frases", null)?.let { guardado ->
            val a = JSONArray(guardado)
            List(a.length()) { a.getString(it) }
        } ?: FRASES_INICIAIS)
    }
    var definicoes by rememberSaveable { mutableStateOf(false) }
    var rascunho by rememberSaveable { mutableStateOf("") }
    var estado by rememberSaveable { mutableStateOf("") }
    var tempos by rememberSaveable { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var bloqueada by remember { mutableStateOf(prefs.getBoolean("bloqueada", false)) }
    val ambito = rememberCoroutineScope()
    val vibrar = LocalHapticFeedback.current

    fun mudarFrases(novas: List<String>) {
        frases = novas
        prefs.edit().putString("frases", JSONArray(novas).toString()).apply()
    }

    fun mandar(texto: String, depois: () -> Unit = {}) {
        if (ocupado) return
        ocupado = true
        estado = "A enviar…"
        ambito.launch {
            estado = enviar(canal, texto) {
                vibrar.performHapticFeedback(HapticFeedbackType.LongPress)
                estado = "Enviada. À espera do PC de casa…"
                depois()
            }
            ocupado = false
        }
    }

    fun perguntarTempos() {
        if (ocupado) return
        ocupado = true
        estado = "A perguntar ao PC…"
        ambito.launch {
            val resposta = enviar(canal, "#tempos") { estado = "À espera do PC de casa…" }
            when {
                resposta.startsWith("Hoje") -> {
                    tempos = resposta
                    estado = ""
                }
                // Um script antigo trata o pedido como um recado e responde sobre a TV
                resposta.startsWith("Chegou") || resposta.startsWith("Não chegou") ->
                    estado = "O PC ainda tem o programa antigo. Troca o tempo_apps_tv.pyw."
                else -> estado = resposta
            }
            ocupado = false
        }
    }

    fun mudarBloqueio(bloquear: Boolean) {
        if (ocupado) return
        ocupado = true
        estado = if (bloquear) "A bloquear…" else "A desbloquear…"
        ambito.launch {
            val resposta = enviar(canal, if (bloquear) "#bloquear" else "#desbloquear") {
                vibrar.performHapticFeedback(HapticFeedbackType.LongPress)
                estado = "À espera do PC de casa…"
            }
            if (resposta.startsWith("TV ")) {
                bloqueada = bloquear
                prefs.edit().putBoolean("bloqueada", bloquear).apply()
                estado = resposta
            } else if (resposta.startsWith("Chegou") || resposta.startsWith("Não chegou")) {
                estado = "O PC ainda tem o programa antigo. Troca o tempo_apps_tv.pyw."
            } else {
                estado = resposta
            }
            ocupado = false
        }
    }

    if (canal.isEmpty() || definicoes) {
        BackHandler(enabled = canal.isNotEmpty()) { definicoes = false }
        Definicoes(
            canalActual = canal,
            assinaturaActual = assinatura,
            avisosActuais = avisos,
            estado = estado,
            ocupado = ocupado,
            voltar = { definicoes = false },
            guardar = { c, a ->
                canal = c
                assinatura = a
                prefs.edit().putString("canal", c).putString("assinatura", a).apply()
                estado = ""
                definicoes = false
            },
            mandarAvisos = { texto ->
                avisos = texto
                prefs.edit().putString("avisos", texto).apply()
                mandar("#frases\n$texto")
            },
        )
    } else {
        Principal(
            rascunho = rascunho,
            escrever = { rascunho = it },
            assinatura = assinatura,
            frases = frases,
            mudarFrases = ::mudarFrases,
            estado = estado,
            ocupado = ocupado,
            mandar = ::mandar,
            tempos = tempos,
            perguntarTempos = ::perguntarTempos,
            abrirDefinicoes = { estado = ""; definicoes = true },
            bloqueada = bloqueada,
            mudarBloqueio = ::mudarBloqueio,
        )
    }
}

private fun assinar(texto: String, assinatura: String) =
    if (assinatura.isBlank()) texto.trim() else "${texto.trim()} — ${assinatura.trim()}"

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun Principal(
    rascunho: String,
    escrever: (String) -> Unit,
    assinatura: String,
    frases: List<String>,
    mudarFrases: (List<String>) -> Unit,
    estado: String,
    ocupado: Boolean,
    mandar: (String, () -> Unit) -> Unit,
    tempos: String,
    perguntarTempos: () -> Unit,
    abrirDefinicoes: () -> Unit,
    bloqueada: Boolean,
    mudarBloqueio: (Boolean) -> Unit,
) {
    var confirmar by rememberSaveable { mutableStateOf(false) }
    // null = fechado, -1 = nova frase, 0.. = a editar essa frase
    var editar by rememberSaveable { mutableStateOf<Int?>(null) }
    val total = if (rascunho.isBlank()) 0 else assinar(rascunho, assinatura).length

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Recados TV", Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = abrirDefinicoes) { Icon(Icons.Filled.Settings, "Definições") }
        }
        OutlinedTextField(
            value = rascunho,
            onValueChange = escrever,
            label = { Text("O que aparece na TV") },
            minLines = 3,
            isError = total > MAXIMO,
            supportingText = { Text("$total/$MAXIMO" + if (assinatura.isBlank()) "" else " com assinatura") },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { mandar(assinar(rascunho, assinatura)) { escrever("") } },
            enabled = !ocupado && rascunho.isNotBlank() && total <= MAXIMO,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Enviar para a TV") }

        if (estado.isNotEmpty()) Text(estado, color = MaterialTheme.colorScheme.primary)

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
            val contexto = LocalContext.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { mandar("#tempos-tv") {} },
                    enabled = !ocupado,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Mostrar na TV") }
                OutlinedButton(
                    onClick = {
                        val envio = Intent(Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, tempos)
                        contexto.startActivity(Intent.createChooser(envio, "Partilhar tempos"))
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("Partilhar") }
            }
        }

        if (bloqueada) {
            Button(
                onClick = { mudarBloqueio(false) },
                enabled = !ocupado,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Desbloquear TV") }
        } else {
            OutlinedButton(
                onClick = { confirmar = true },
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("Bloquear TV") }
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

        Text(
            "Um toque envia. Toque longo para mudar ou apagar.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            frases.forEachIndexed { i, frase ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.combinedClickable(
                        onClick = { mandar(assinar(frase, assinatura).take(MAXIMO)) {} },
                        onLongClick = { editar = i },
                    ),
                ) {
                    Text(frase, Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                }
            }
            OutlinedButton(onClick = { editar = -1 }) {
                Icon(Icons.Filled.Add, null)
                Text("Nova frase")
            }
        }
    }

    editar?.let { i ->
        var texto by rememberSaveable(i) { mutableStateOf(frases.getOrElse(i) { "" }) }
        AlertDialog(
            onDismissRequest = { editar = null },
            title = { Text(if (i < 0) "Nova frase" else "Mudar frase") },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it.take(MAXIMO) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = {
                        mudarFrases(
                            if (i < 0) frases + texto.trim()
                            else frases.mapIndexed { n, f -> if (n == i) texto.trim() else f },
                        )
                        editar = null
                    },
                ) { Text("Guardar") }
            },
            dismissButton = {
                if (i >= 0) {
                    TextButton(onClick = {
                        mudarFrases(frases.filterIndexed { n, _ -> n != i })
                        editar = null
                    }) { Text("Apagar") }
                } else {
                    TextButton(onClick = { editar = null }) { Text("Cancelar") }
                }
            },
        )
    }
}

@Composable
private fun Definicoes(
    canalActual: String,
    assinaturaActual: String,
    avisosActuais: String,
    estado: String,
    ocupado: Boolean,
    voltar: () -> Unit,
    guardar: (String, String) -> Unit,
    mandarAvisos: (String) -> Unit,
) {
    var canal by rememberSaveable { mutableStateOf(canalActual) }
    var assinatura by rememberSaveable { mutableStateOf(assinaturaActual) }
    var avisos by rememberSaveable { mutableStateOf(avisosActuais) }
    val valido = limparCanal(canal)

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canalActual.isNotEmpty()) {
                IconButton(onClick = voltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
            }
            Text("Definições", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = canal,
            onValueChange = { canal = it },
            label = { Text("Nome do canal") },
            singleLine = true,
            supportingText = { Text("Está no ficheiro canal_tv.txt, no PC de casa") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = assinatura,
            onValueChange = { assinatura = it.take(20) },
            label = { Text("Assinatura (pode ficar vazia)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { valido?.let { guardar(it, assinatura) } },
            enabled = valido != null,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Guardar") }

        if (canalActual.isNotEmpty()) {
            HorizontalDivider()
            Text("Avisos das 3 horas", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = avisos,
                onValueChange = { avisos = it },
                label = { Text("Uma frase por linha") },
                supportingText = { Text("{horas} é trocado pelo tempo de TV") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { mandarAvisos(avisos) },
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Mandar frases para o PC") }
            if (estado.isNotEmpty()) Text(estado, color = MaterialTheme.colorScheme.primary)
        }
    }
}
