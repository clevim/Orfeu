package app.orfeu

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Os testes do Android (testDebugUnitTest) compilam contra o android.jar, que não tem as classes internas do JDK
 * como com.sun.net.httpserver. Um teste que as usa passa numa JVM comum e quebra o build do GitHub (aconteceu na
 * 1.1.0). Para servidor local nos testes, use java.net.ServerSocket.
 */
class ClasspathAndroidTest {
    private val raiz = listOf(File("src/test/java"), File("app/src/test/java")).firstOrNull { it.isDirectory }

    @Test
    fun testesNaoUsamClassesInternasDoJdk() {
        assumeTrue(raiz != null)
        val proibidos = listOf("import com.sun.", "import sun.", "import jdk.internal.")
        val achados = raiz!!.walkTopDown().filter { it.extension == "kt" && it.name != "ClasspathAndroidTest.kt" }
            .flatMap { f -> f.readLines().filter { l -> proibidos.any { l.trim().startsWith(it) } }.map { "${f.name}: ${it.trim()}" } }
            .toList()
        assertTrue("Classes que não existem nos testes do Android: $achados", achados.isEmpty())
    }
}
