package app.orfeu

import app.orfeu.ui.components.PLAYER_MIN
import app.orfeu.ui.components.alturaDoPlayer
import app.orfeu.ui.components.fracaoVisivel
import app.orfeu.ui.components.playerPodeTocar
import app.orfeu.ui.components.textoTempoVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * O player do YouTube pelas regras do YouTube (Required Minimum Functionality e Developer Policies): no mínimo
 * 200 × 200 px CSS (1 px = 1 dp na página do player), nada do Orfeu por cima dele e nada tocando com ele escondido
 * ou fora da tela. E a barra de baixo da cifra rolando: Pausar e a velocidade (não o tom).
 */
class PlayerYouTubeTest {

    @Test
    fun alturaDoPlayerNuncaFicaAbaixoDe200() {
        // largura toda do celular em pé
        assertEquals(200f, alturaDoPlayer(320f), 0f) // 16:9 daria 180
        assertEquals(203f, alturaDoPlayer(360f), 0f) // 202,5 arredondado para cima
        assertEquals(232f, alturaDoPlayer(411f), 0f)
        assertEquals(216f, alturaDoPlayer(384f), 0f) // conta exata não sobe um a mais
        // a página da música (16 dp de cada lado): 288 de largura em 320 dp
        assertEquals(200f, alturaDoPlayer(288f), 0f)
        assertEquals(200f, alturaDoPlayer(328f), 0f) // 184,5 → 200
        for (w in 200..1000) {
            val h = alturaDoPlayer(w.toFloat())
            assertTrue("$w dp", h >= PLAYER_MIN.value && h >= w * 9f / 16f)
        }
    }

    @Test
    fun fracaoVisivelEPodeTocar() {
        // inteiro na tela
        assertEquals(1f, fracaoVisivel(100f, 300f, 0f, 360f, 0f, 800f, 0f, 360f), 0.0001f)
        // metade saiu por cima ao rolar a página
        val meio = fracaoVisivel(-100f, 100f, 0f, 360f, 0f, 800f, 0f, 360f)
        assertEquals(0.5f, meio, 0.0001f)
        assertFalse("metade à vista ainda não toca", playerPodeTocar(meio))
        assertTrue(playerPodeTocar(fracaoVisivel(-90f, 110f, 0f, 360f, 0f, 800f, 0f, 360f)))
        // fora da tela e tamanho zero (escondido)
        assertEquals(0f, fracaoVisivel(900f, 1100f, 0f, 360f, 0f, 800f, 0f, 360f), 0f)
        assertEquals(0f, fracaoVisivel(100f, 100f, 0f, 360f, 0f, 800f, 0f, 360f), 0f)
        assertFalse(playerPodeTocar(0f))
    }

    @Test
    fun tempoDoVideo() {
        assertEquals("0:00", textoTempoVideo(0f))
        assertEquals("1:12", textoTempoVideo(72.9f))
        assertEquals("12:05", textoTempoVideo(725f))
        assertEquals("1:02:03", textoTempoVideo(3723f))
        assertEquals("0:00", textoTempoVideo(-3f))
    }

    // ---- no código das telas (só roda onde o código-fonte está à mão)

    private fun fonte(rel: String): String? =
        listOf("src/main/java/app", "app/src/main/java/app", "app/app", "app")
            .map { File(it, rel) }.firstOrNull { it.isFile }?.readText()

    @Test
    fun telasComPlayerSeguemAsRegras() {
        val midia = fonte("orfeu/ui/screens/Midia.kt")
        val musica = fonte("orfeu/ui/screens/MusicaTela.kt")
        assumeTrue(midia != null && musica != null)
        midia!!; musica!!
        // o player de 180 dp e a faixa de 64 dp por cima do player saíram
        assertFalse(midia.contains("180.dp"))
        assertFalse(midia.contains("recolhido"))
        // os dois players usam o tamanho mínimo e não têm nada por cima
        assertTrue(midia.contains("tamanhoDoPlayer("))
        assertTrue(musica.contains("tamanhoDoPlayer("))
        for (t in listOf(midia, musica)) {
            assertFalse("\"Preparando\" dentro do quadro do player", Regex("""CarregandoOrfeu\("Preparando o vídeo""").containsMatchIn(t))
            assertFalse("aspectRatio no player deixava 288 × 162 em 320 dp", t.contains("aspectRatio(16f / 9f)"))
        }
        // escondido = pausado (o vídeo da cifra, VideoDaCifra.kt); a página da música pausa o player que sai da tela
        val video = fonte("orfeu/ui/components/VideoDaCifra.kt")
        assumeTrue(video != null)
        assertTrue(Regex("""fun esconder\(\) \{\s+player\?\.pause\(\)""").containsMatchIn(video!!))
        assertTrue(video.contains("tamanhoDoPlayer("))
        assertFalse(video.contains("aspectRatio(16f / 9f)"))
        assertTrue(musica.contains("vigiarVisibilidade"))
        assertTrue(musica.contains("playerPodeTocar(visivel)"))
    }

    @Test
    fun barraDaCifraRolandoMostraAVelocidade() {
        val cifra = fonte("orfeu/ui/screens/CifraTela.kt")
        assumeTrue(cifra != null)
        cifra!!
        val dock = cifra.substringAfter("val velocidade: @Composable () -> Unit = {").substringBefore("// Balão do acorde")
        // rolando (faixa de baixo, nos dois tamanhos de tela): o Pausar e a velocidade; o tom só parado
        assertTrue(dock.contains("if (rolar) velocidade() else BotaoAjustar"))
        assertTrue(Regex("""if \(!rolar\) \{\s+Row\([^\n]*\n\s+tom\(\)""").containsMatchIn(dock))
        assertTrue(Regex("""DockBotaoRolar\(rolar, descRolar, Modifier\.weight\(1f\)\) \{ alternarRolagem\(\) \}\s+velocidade\(\)""").containsMatchIn(dock))
        // os −/+ da velocidade com 56 dp
        assertTrue(cifra.contains("internal val ALVO_DOCK = 56.dp"))
    }
}
