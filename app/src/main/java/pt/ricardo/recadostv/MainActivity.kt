package pt.ricardo.recadostv

import android.content.Context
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.DateRange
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

@OptIn(ExperimentalLayoutApi::class)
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
    var separador by rememberSaveable { mutableStateOf(0) }
    var rascunho by rememberSaveable { mutableStateOf("") }
    var estado by rememberSaveable { mutableStateOf("") }
    var tempos by rememberSaveable { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var bloqueada by remember { mutableStateOf(prefs.getBoolean("bloqueada", false)) }
    var regras by remember { mutableStateOf(prefs.getString("regras", null)?.let(::lerRegras)) }
    var regrasPedidas by rememberSaveable { mutableStateOf(false) }
    var semanas by remember { mutableStateOf(lerSemanas(prefs.getString("semanas", "[]") ?: "[]")) }
    val ambito = rememberCoroutineScope()
    val vibrar = LocalHapticFeedback.current

    fun mudarFrases(novas: List<String>) {
        frases = novas
        prefs.edit().putString("frases", JSONArray(novas).toString()).apply()
    }

    fun marcarBloqueio(valor: Boolean) {
        bloqueada = valor
        prefs.edit().putBoolean("bloqueada", valor).apply()
    }

    /** Fala com o PC, um pedido de cada vez, e entrega a resposta. */
    fun pedir(pedido: String, aoPublicar: () -> Unit = {}, aoResponder: (String) -> Unit) {
        if (ocupado) return
        ocupado = true
        estado = "A enviar…"
        ambito.launch {
            val resposta = enviar(canal, pedido) {
                vibrar.performHapticFeedback(HapticFeedbackType.LongPress)
                estado = "À espera do PC de casa…"
                aoPublicar()
            }
            ocupado = false
            // Um programa antigo mostra o pedido na TV como se fosse um recado
            val antigo = pedido.startsWith("#") && pedido != "#tempos-tv" &&
                (resposta.startsWith("Chegou") || resposta.startsWith("Não chegou"))
            if (antigo) estado = "O PC ainda tem o programa antigo. Troca o tempo_apps_tv.pyw."
            else aoResponder(resposta)
        }
    }

    fun mandar(texto: String, depois: () -> Unit = {}) = pedir(texto, depois) { estado = it }

    fun perguntarTempos() = pedir("#tempos") {
        if (it.startsWith("Hoje")) {
            tempos = it
            estado = ""
        } else estado = it
    }

    fun mudarBloqueio(bloquear: Boolean) = pedir(if (bloquear) "#bloquear" else "#desbloquear") {
        if (it.startsWith("TV ")) marcarBloqueio(bloquear)
        estado = it
    }

    fun comandar(pedido: String) = pedir(pedido) { estado = it.removePrefix("OK ") }

    fun falarDeRegras(pedido: String, feito: String) = pedir(pedido) {
        if (it.startsWith("REGRAS ")) {
            val json = it.removePrefix("REGRAS ")
            lerRegras(json)?.let { novas ->
                regras = novas
                marcarBloqueio(novas.bloqueada)
                prefs.edit().putString("regras", json).apply()
            }
            estado = feito
        } else estado = it.removePrefix("OK ")
    }

    fun pedirSemanas() = pedir("#semanas") {
        if (it.startsWith("SEMANAS ")) {
            val json = it.removePrefix("SEMANAS ")
            semanas = lerSemanas(json)
            prefs.edit().putString("semanas", json).apply()
            estado = ""
        } else estado = it.removePrefix("OK ")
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
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    "Recados" to Icons.Filled.Email,
                    "Comando" to Icons.Filled.PlayArrow,
                    "Regras" to Icons.Filled.Lock,
                    "Histórico" to Icons.Filled.DateRange,
                ).forEachIndexed { i, (nome, icone) ->
                    NavigationBarItem(
                        selected = separador == i,
                        onClick = { separador = i; estado = "" },
                        icon = { Icon(icone, null) },
                        label = { Text(nome) },
                    )
                }
            }
        },
    ) { margens ->
        Column(Modifier.fillMaxSize().padding(margens).consumeWindowInsets(margens).imePadding()) {
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Recados TV", Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = { estado = ""; definicoes = true }) {
                    Icon(Icons.Filled.Settings, "Definições")
                }
            }
            if (estado.isNotEmpty()) {
                Text(
                    estado, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            when (separador) {
                0 -> Recados(rascunho, { rascunho = it }, assinatura, frases, ::mudarFrases, ocupado, ::mandar)
                1 -> Comando(ocupado, bloqueada, tempos, ::comandar, ::mudarBloqueio, ::perguntarTempos) {
                    mandar("#tempos-tv")
                }
                2 -> {
                    LaunchedEffect(Unit) {
                        if (!regrasPedidas) {
                            regrasPedidas = true
                            falarDeRegras("#regras", "")
                        }
                    }
                    Regras(
                        regras, ocupado,
                        ler = { falarDeRegras("#regras", "Lido do PC.") },
                        guardar = { falarDeRegras("#regras ${it.paraJson()}", "Guardado no PC.") },
                    )
                }
                else -> Historico(semanas, ocupado, ::pedirSemanas)
            }
        }
    }
}

private fun assinar(texto: String, assinatura: String) =
    if (assinatura.isBlank()) texto.trim() else "${texto.trim()} — ${assinatura.trim()}"

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun Recados(
    rascunho: String,
    escrever: (String) -> Unit,
    assinatura: String,
    frases: List<String>,
    mudarFrases: (List<String>) -> Unit,
    ocupado: Boolean,
    mandar: (String, () -> Unit) -> Unit,
) {
    // null = fechado, -1 = nova frase, 0.. = a editar essa frase
    var editar by rememberSaveable { mutableStateOf<Int?>(null) }
    val total = if (rascunho.isBlank()) 0 else assinar(rascunho, assinatura).length

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
