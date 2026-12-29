package pt.ricardo.recadostv

import org.json.JSONArray
import org.json.JSONObject

data class Recado(val hora: String, val texto: String)

/** As regras que o PC de casa aplica. Hora vazia ou limite 0 quer dizer desligado. */
data class RegrasTV(
    val desligar: String,
    val ate: String,
    val limite: Int,
    val recados: List<Recado>,
    val bloqueada: Boolean = false,
) {
    fun paraJson(): String = JSONObject()
        .put("desligar", desligar)
        .put("ate", ate)
        .put("limite", limite)
        .put("recados", JSONArray(recados.map { JSONObject().put("hora", it.hora).put("texto", it.texto) }))
        .toString()
}

fun lerRegras(json: String): RegrasTV? = runCatching {
    val o = JSONObject(json)
    val r = o.getJSONArray("recados")
    RegrasTV(
        desligar = o.getString("desligar"),
        ate = o.getString("ate"),
        limite = o.getInt("limite"),
        recados = List(r.length()) { Recado(r.getJSONObject(it).getString("hora"), r.getJSONObject(it).getString("texto")) },
        bloqueada = o.optBoolean("bloqueada"),
    )
}.getOrNull()

/** Uma semana: a segunda-feira (aaaa-mm-dd), minutos por dia e por app. */
data class Semana(val inicio: String, val dias: List<Int>, val apps: List<Pair<String, Int>>) {
    val total get() = dias.sum()
}

fun lerSemanas(json: String): List<Semana> = runCatching {
    val a = JSONArray(json)
    List(a.length()) { n ->
        val o = a.getJSONObject(n)
        val d = o.getJSONArray("d")
        val apps = o.getJSONObject("a")
        Semana(
            inicio = o.getString("s"),
            dias = List(d.length()) { d.getInt(it) },
            apps = apps.keys().asSequence().map { it to apps.getInt(it) }
                .sortedWith(compareBy<Pair<String, Int>> { it.first == "Outras" }.thenByDescending { it.second })
                .toList(),
        )
    }
}.getOrDefault(emptyList())

fun duracao(minutos: Int): String =
    if (minutos >= 60) "${minutos / 60} h ${"%02d".format(minutos % 60)} min" else "$minutos min"
