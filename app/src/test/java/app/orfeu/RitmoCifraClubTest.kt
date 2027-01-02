package app.orfeu

import app.orfeu.data.Ritmo
import app.orfeu.data.RitmoCifraClub
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RitmoCifraClubTest {
    @Test fun daApi() {
        val json = """{"id":1,"content":"x","strumming":[{"pattern":[7,23],"bpm":87,"time_signature":["3","4"],"section":"Ritmo Padrão"},
            {"pattern":[1,2,3],"bpm":120.4,"time_signature":["1","x"],"section":"Refrão"}]}"""
        val r = RitmoCifraClub.daApi(json)
        assertEquals(2, r.size)
        assertEquals(Ritmo(87, 3, "3/4", "Ritmo Padrão", listOf(7, 23)), r[0])
        assertEquals(120, r[1].bpm)
        assertNull(r[1].tempos)
        assertEquals("", r[1].compasso)
        assertTrue(RitmoCifraClub.daApi("""{"content":"x"}""").isEmpty())
        assertTrue(RitmoCifraClub.daApi("<html>").isEmpty())
        assertTrue(RitmoCifraClub.daApi("""{"strumming":[{"bpm":9999},{"bpm":null}]}""").isEmpty())
    }

    @Test fun daPagina() {
        val html = """<script>self.__next_f.push([1,"4:[\"${'$'}\",{\"songData\":{\"id\":7,\"strummings\":[{\"pattern\":[7,23],\"bpm\":90,\"section\":\"A [1]\"}],\"x\":1}}]"])</script>"""
        val r = RitmoCifraClub.daPagina(html)
        assertEquals(1, r.size)
        assertEquals(90, r[0].bpm)
        assertEquals("A [1]", r[0].parte)
        assertTrue(RitmoCifraClub.daPagina("<html>nada</html>").isEmpty())
        assertTrue(RitmoCifraClub.daPagina("""{"strummings":null,"a":[1]}""").isEmpty())
        assertTrue(RitmoCifraClub.daPagina("""{"strummings":[{"bpm":90""").isEmpty())
    }

    @Test fun compasso() {
        assertEquals(3 to "3/4", RitmoCifraClub.compasso(JSONArray("""["3","4"]""")))
        assertEquals(2 to "6/8", RitmoCifraClub.compasso("6/8"))
        assertEquals(2 to "2", RitmoCifraClub.compasso(2))
        assertEquals(null to "", RitmoCifraClub.compasso(JSONArray("""["1","x"]""")))
        assertEquals(null to "", RitmoCifraClub.compasso(null))
    }

    @Test fun sugereUmaLevadaDoAprender() {
        assertEquals("valsa", RitmoCifraClub.sugerirLevada(Ritmo(90, 3, "3/4", "", emptyList()))?.id)
        assertEquals("guarania", RitmoCifraClub.sugerirLevada(Ritmo(60, 3, "3/4", "", emptyList()))?.id)
        assertEquals("toada", RitmoCifraClub.sugerirLevada(Ritmo(80, 2, "2/4", "", emptyList()), "viola")?.id)
        assertEquals("marcha", RitmoCifraClub.sugerirLevada(Ritmo(80, 2, "2/4", "", emptyList()))?.id)
        assertEquals("pop", RitmoCifraClub.sugerirLevada(Ritmo(null, 4, "4/4", "", emptyList()))?.id)
        assertNull(RitmoCifraClub.sugerirLevada(Ritmo(90, null, "", "", emptyList())))
        assertNull(RitmoCifraClub.sugerirLevada(null))
    }
}
