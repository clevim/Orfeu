package app.orfeu.data

import app.orfeu.learn.Levada
import app.orfeu.learn.Levadas
import org.json.JSONArray
import org.json.JSONObject

/**
 * O ritmo que a cifra traz: andamento ([bpm]), compasso e o desenho da batida do site ([padrao], nos números
 * do próprio Cifra Club, que ainda não sabemos ler: fica guardado só para comparar versões).
 * [parte]: nome que o site dá ("Ritmo Padrão", "Refrão"...). [tempos]: tempos por compasso, quando o site diz.
 */
data class Ritmo(
    val bpm: Int?,
    val tempos: Int?,
    val compasso: String,
    val parte: String,
    val padrao: List<Int>,
)

/**
 * Lê o ritmo que o Cifra Club põe junto da cifra, nos dados que o app já baixa (nenhum pedido a mais):
 * - API de versão (v3/version/{artista}/{musica}): campo "strumming": [{"pattern":[..],"bpm":87,
 *   "time_signature":["3","4"],"section":"Ritmo Padrão"}];
 * - página nova (Next.js): "strummings":[{"pattern":[..],"bpm":90}] dentro do songData (JSON com aspas escapadas).
 * Nem toda cifra traz; quando não traz, a lista vem vazia. Formato visto nas respostas do site, sem documentação:
 * se mudar, a lista vem vazia e nada quebra.
 */
object RitmoCifraClub {
    fun daApi(json: String): List<Ritmo> {
        val o = try {
            JSONObject(json.trim())
        } catch (e: Exception) {
            return emptyList()
        }
        val a = o.optJSONArray("strumming") ?: o.optJSONArray("strummings") ?: return emptyList()
        return daLista(a)
    }

    fun daPagina(html: String): List<Ritmo> {
        val vista = html.replace("\\\"", "\"")
        val chave = "\"strummings\""
        var i = vista.indexOf(chave)
        if (i < 0) i = vista.indexOf("\"strumming\"").takeIf { it >= 0 } ?: return emptyList()
        val ini = vista.indexOf('[', i)
        if (ini < 0 || vista.substring(i, ini).any { it != '"' && it != ':' && !it.isLetter() && !it.isWhitespace() }) return emptyList()
        val fim = fechaLista(vista, ini)
        if (fim < 0) return emptyList()
        return try {
            daLista(JSONArray(vista.substring(ini, fim + 1)))
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Onde fecha a lista que abre em [ini] (conta colchetes e chaves, pula texto entre aspas); -1 se não fecha. */
    private fun fechaLista(s: String, ini: Int): Int {
        var nivel = 0
        var aspas = false
        var i = ini
        while (i < s.length && i - ini < 20_000) {
            val c = s[i]
            if (aspas) {
                if (c == '\\') i++ else if (c == '"') aspas = false
            } else {
                when (c) {
                    '"' -> aspas = true
                    '[', '{' -> nivel++
                    ']', '}' -> { nivel--; if (nivel == 0) return i }
                }
            }
            i++
        }
        return -1
    }

    private fun daLista(a: JSONArray): List<Ritmo> = (0 until a.length()).mapNotNull { k ->
        val o = a.optJSONObject(k) ?: return@mapNotNull null
        val bpm = o.optDouble("bpm", Double.NaN).takeIf { !it.isNaN() }?.let { Math.round(it).toInt() }?.takeIf { it in 30..300 }
        val (tempos, compasso) = compasso(o.opt("time_signature") ?: o.opt("timeSignature"))
        val pad = o.optJSONArray("pattern")?.let { p -> (0 until p.length()).map { p.optInt(it) } }.orEmpty()
        if (bpm == null && tempos == null && pad.isEmpty()) null
        else Ritmo(bpm, tempos, compasso, o.campoTexto("section").trim(), pad)
    }

    /** ["3","4"], "3/4" ou 3: (tempos, "3/4"). Formatos que não são compasso (ex.: ["1","x"]) dão (null, ""). */
    fun compasso(v: Any?): Pair<Int?, String> {
        val partes: List<String> = when (v) {
            is JSONArray -> (0 until v.length()).map { v.campoTexto(it).trim() }
            is String -> v.split('/').map { it.trim() }
            is Number -> listOf(v.toString())
            else -> emptyList()
        }
        val cima = partes.getOrNull(0)?.toIntOrNull()
        val baixo = partes.getOrNull(1)?.toIntOrNull()
        if (cima == null || cima !in 2..12) return null to ""
        if (partes.size >= 2 && baixo == null) return null to ""
        // 6/8 e 12/8 se contam em 2 e 4 tempos (cada tempo partido em 3)
        val tempos = if (baixo == 8 && cima % 3 == 0 && cima >= 6) cima / 3 else cima
        return tempos to (if (baixo != null) "$cima/$baixo" else "$cima")
    }

    /**
     * O ritmo que a página da música mostra: o da parte "Ritmo Padrão" (ou "Padrão"), senão o primeiro que tenha
     * andamento ou compasso. null quando o site não mandou nenhum.
     */
    fun principal(ritmos: List<Ritmo>): Ritmo? {
        val uteis = ritmos.filter { it.bpm != null || it.tempos != null }
        return uteis.firstOrNull { Texto.normalizar(it.parte).contains("padrao") } ?: uteis.firstOrNull()
    }

    /**
     * "87 bpm · 3 tempos", "87 bpm" ou "3 tempos": só o que o site disse com clareza. null sem andamento nem compasso.
     *
     * A batida em setas (↓ ↓ ↑ ↑ ↓ ↑) NÃO sai daqui, de propósito. O [Ritmo.padrao] que o site manda é uma lista
     * curta de números (nas respostas vistas, [7, 23] para a música inteira, tanto na API quanto na página). Dois
     * números não são um golpe por tempo nem por meio tempo (uma levada de 4 tempos tem 8 golpes ou mais): parecem
     * códigos de desenhos guardados no próprio Cifra Club (ou números que juntam vários golpes), e o site não documenta
     * como ler. Mostrar setas a partir de um palpite ensinaria a batida errada: por isso só o andamento e o compasso,
     * e a levada parecida do Aprender com "confira" (ver [sugerirLevada]).
     */
    fun resumo(r: Ritmo?): String? {
        if (r == null) return null
        val partes = listOfNotNull(
            r.bpm?.let { "$it bpm" },
            r.tempos?.let { if (it == 1) "1 tempo" else "$it tempos" },
        )
        return if (partes.isEmpty()) null else partes.joinToString(" · ")
    }

    /**
     * Sugere uma das levadas do Aprender para tocar esta música, pelo compasso e pelo andamento do site e pelo
     * instrumento ("viola", "cavaco"...). É só sugestão: a pessoa confirma (a batida do site tem mais detalhe
     * do que as nossas levadas). Sem compasso, null.
     */
    fun sugerirLevada(ritmo: Ritmo?, instrumento: String? = null): Levada? {
        val t = ritmo?.tempos ?: return null
        val bpm = ritmo.bpm
        val id = when (t) {
            3 -> if (bpm != null && bpm <= 70) "guarania" else "valsa"
            2 -> when (instrumento) {
                "viola" -> "toada"
                "cavaco" -> "samba"
                else -> "marcha"
            }
            4 -> "pop"
            else -> return null
        }
        return Levadas.porId(id)
    }
}
