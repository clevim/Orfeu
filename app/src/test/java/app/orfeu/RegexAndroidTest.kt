package app.orfeu

import app.orfeu.data.Texto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * O Android usa a regex do ICU, que não aceita a flag U (UNICODE_CHARACTER_CLASS) nem outras flags do Java.
 * No JVM dos testes ela funciona, por isso o app fechava em toda busca no celular e os testes passavam.
 * Este teste lê o código e recusa qualquer flag embutida fora de i, m, s, x.
 */
class RegexAndroidTest {
    private val raiz = listOf(File("src/main/java"), File("app/src/main/java")).firstOrNull { it.isDirectory }

    @Test
    fun nenhumaRegexUsaFlagQueOAndroidNaoAceita() {
        assumeTrue("código-fonte não está ao alcance deste teste", raiz != null)
        val ruins = mutableListOf<String>()
        val flag = Regex("""\(\?([a-zA-Z]+)(-[a-zA-Z]+)?[):]""")
        raiz!!.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            f.readLines().forEachIndexed { i, linha ->
                // comentários podem falar da flag (o do Texto.kt explica por que ela saiu)
                val t = linha.trimStart()
                if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) return@forEachIndexed
                if (linha.contains("UNICODE_CHARACTER_CLASS")) ruins += "${f.name}:${i + 1}"
                flag.findAll(linha).forEach { m ->
                    val letras = m.groupValues[1] + m.groupValues[2].drop(1)
                    if (letras.any { it !in "imsx" }) ruins += "${f.name}:${i + 1} ${m.value}"
                }
            }
        }
        assertTrue("Flags que o Android não aceita: $ruins", ruins.isEmpty())
    }

    @Test
    fun tirarRuidoComAcentoContinuaFuncionando() {
        assertEquals("Asa Branca", Texto.tirarRuido("cifra de Asa Branca"))
        assertEquals("Chão de Giz", Texto.tirarRuido("Chão de Giz música"))
        assertEquals("Trem das Onze", Texto.tirarRuido("Trem das Onze no violão"))
        // "Musicalidade" não é a palavra "música": fica.
        assertEquals("Musicalidade", Texto.tirarRuido("Musicalidade"))
    }
}
