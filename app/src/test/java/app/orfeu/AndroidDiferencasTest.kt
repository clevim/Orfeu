package app.orfeu

import app.orfeu.data.Achado
import app.orfeu.data.CifraClub
import app.orfeu.data.Fontes
import app.orfeu.data.campoTexto
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Coisas que passam no JVM dos testes e quebram (ou fecham o app) no Android de verdade.
 */
class AndroidDiferencasTest {
    private val raiz = listOf(File("src/main/java"), File("app/src/main/java")).firstOrNull { it.isDirectory }

    private fun fontes(): Sequence<File> = raiz!!.walkTopDown().filter { it.extension == "kt" }

    // ---- org.json: no Android, optString de um campo null devolve o texto "null"

    @Test
    fun campoTextoNuloOuAusenteViraVazio() {
        val o = JSONObject("""{"a":null,"b":"Asa Branca","c":3}""")
        assertEquals("", o.campoTexto("a"))
        assertEquals("", o.campoTexto("falta"))
        assertEquals("Asa Branca", o.campoTexto("b"))
        assertEquals("3", o.campoTexto("c"))
        val a = JSONArray("""[null,"MusicComposition"]""")
        assertEquals("", a.campoTexto(0))
        assertEquals("MusicComposition", a.campoTexto(1))
        assertEquals("", a.campoTexto(5))
    }

    @Test
    fun apiDoCifraClubSemConteudoNaoViraCifraNull() {
        assertNull(CifraClub.lerApi("""{"content":null,"music":{"name":null}}""", "https://www.cifraclub.com.br/a/b/"))
    }

    @Test
    fun nenhumCodigoUsaOptStringDireto() {
        assumeTrue("código-fonte não está ao alcance deste teste", raiz != null)
        val ruins = mutableListOf<String>()
        fontes().filter { it.name != "Json.kt" }.forEach { f ->
            f.readLines().forEachIndexed { i, l -> if (l.contains(".optString(")) ruins += "${f.name}:${i + 1}" }
        }
        assertTrue("Use campoTexto (o optString do Android devolve \"null\"): $ruins", ruins.isEmpty())
    }

    // ---- Regex: o ICU do Android recusa "}" solto (o Java aceita como letra)

    @Test
    fun nenhumaRegexTemChaveSolta() {
        assumeTrue("código-fonte não está ao alcance deste teste", raiz != null)
        val literal = Regex("""Regex\(\s*"((?:[^"\\]|\\.)*)"""")
        val ruins = mutableListOf<String>()
        fontes().forEach { f ->
            f.readLines().forEachIndexed { i, l ->
                literal.findAll(l).forEach { m ->
                    val p = m.groupValues[1].replace("\\\\", "\u0000").replace("\\\"", "\"").replace("\u0000", "\\")
                    if (chaveSolta(p)) ruins += "${f.name}:${i + 1} $p"
                }
            }
        }
        assertTrue("Chave solta (escape com \\\\{ ou \\\\}): $ruins", ruins.isEmpty())
    }

    /** Há "{" ou "}" fora de um quantificador {n}, {n,} ou {n,m} e fora de colchetes, sem escape? */
    private fun chaveSolta(p: String): Boolean {
        var i = 0
        var classe = 0
        while (i < p.length) {
            val c = p[i]
            when {
                c == '\\' -> {
                    // \p{L}, \P{Mn}, \x{41}, \N{...}: a chave faz parte do escape
                    if (i + 2 < p.length && p[i + 1] in "pPxN" && p[i + 2] == '{') {
                        val fim = p.indexOf('}', i + 3)
                        if (fim < 0) return true
                        i = fim + 1
                    } else {
                        i += 2
                    }
                    continue
                }
                c == '[' -> classe++
                c == ']' && classe > 0 -> classe--
                classe > 0 -> {}
                c == '{' -> {
                    val q = Regex("""\{\d+(,\d*)?}""").matchAt(p, i) ?: return true
                    i = q.range.last + 1
                    continue
                }
                c == '}' -> return true
            }
            i++
        }
        return false
    }

    @Test
    fun chaveSoltaReconheceOsCasos() {
        assertTrue(chaveSolta("a}"))
        assertTrue(chaveSolta("{a"))
        assertTrue(!chaveSolta("a{2,3}"))
        assertTrue(!chaveSolta("\"x\":\\{\"y\""))
        assertTrue(!chaveSolta("[{}]"))
        assertTrue(!chaveSolta("^\\s*\\p{L}[\\p{L}\\d]{0,24}:"))
    }

    // ---- Busca: um erro que escapa de um site chega a quem coleta (a tela mostra aviso), não à thread

    @Test
    fun erroGraveNumSiteChegaAQuemColetaEmVezDeFecharOApp() = runBlocking {
        // Foi o que fechava o app em toda busca: um ExceptionInInitializerError (não é Exception) dentro de um
        // site. No supervisorScope ele ia direto para a thread; agora chega ao collect, onde a tela trata.
        val quebrada: suspend (String) -> List<Achado> = { throw ExceptionInInitializerError("regex") }
        val erro = runCatching { Fontes.buscarAosPoucos("asa branca", listOf(quebrada)).toList() }.exceptionOrNull()
        assertTrue("o erro devia chegar a quem coleta, veio: $erro", erro is ExceptionInInitializerError)
    }

    @Test
    fun siteComErroComumNaoAtrapalhaOsOutros() = runBlocking {
        val quebra: suspend (String) -> List<Achado> = { throw IllegalStateException("site mudou") }
        val boa: suspend (String) -> List<Achado> = { listOf(Achado("Asa Branca", "Luiz Gonzaga", listOf(app.orfeu.data.Versao("cifraclub", "https://www.cifraclub.com.br/luiz-gonzaga/asa-branca/", "Principal")))) }
        val envios = Fontes.buscarAosPoucos("asa branca", listOf(quebra, boa)).toList()
        assertTrue(envios.last().terminou)
        assertEquals("Asa Branca", envios.last().achados.single().titulo)
    }
}
