package pt.ricardo.recadostv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val SERVIDOR = "https://ntfy.sh"

/** Aceita o nome do canal ou o endereço completo. Devolve null se não servir. */
fun limparCanal(texto: String): String? {
    val nome = texto.trim().removePrefix("https://ntfy.sh/").removePrefix("ntfy.sh/").trim('/')
    return nome.takeIf { it.matches(Regex("[-_A-Za-z0-9]{6,55}")) }
}

private fun pedir(url: String, corpo: String? = null): String {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        if (corpo != null) {
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
            c.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
        }
        if (c.responseCode !in 200..299) throw IOException("O serviço respondeu ${c.responseCode}")
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

/** Publica a mensagem e espera que o PC de casa diga o que aconteceu. */
suspend fun enviar(canal: String, texto: String, aoPublicar: () -> Unit): String {
    val quando = try {
        withContext(Dispatchers.IO) { JSONObject(pedir("$SERVIDOR/$canal", texto)).getLong("time") }
    } catch (e: Exception) {
        return "Não saiu do telemóvel. Há internet?"
    }
    aoPublicar()
    repeat(15) {
        delay(2_000)
        val resposta = withContext(Dispatchers.IO) {
            runCatching {
                pedir("$SERVIDOR/$canal-resposta/json?poll=1&since=$quando")
                    .lineSequence()
                    .filter { it.isNotBlank() }
                    .map { JSONObject(it) }
                    .lastOrNull { it.optString("event") == "message" }
                    ?.optString("message")
            }.getOrNull()
        }
        if (resposta != null) return resposta
    }
    return "Enviada, mas o PC de casa não respondeu. Está ligado?"
}
