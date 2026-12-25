package app.orfeu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Ícones de traço do Orfeu, desenhados a partir dos mesmos caminhos do design. */
object Icones {
    private fun traco(nome: String, vararg caminhos: String): ImageVector {
        val b = ImageVector.Builder(name = nome, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in caminhos) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    private const val circ = "a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0"

    val Casa = traco("casa", "M3 11l9-7 9 7v9H3z", "M10 20v-6h4v6")
    val Lupa = traco("lupa", "M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0", "M20 20l-4-4")
    val Afinar = traco("afinar", "M8 2h8l-1 7H9z", "M12 9v13", "M3.4 4$circ", "M3.4 8$circ", "M17.4 4$circ", "M17.4 8$circ")
    val Coracao = traco("coracao", "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")
    val Pdf = traco("pdf", "M6 2h9l5 5v15H6z", "M14 2v6h6", "M9 13h8", "M9 17h6")
    val Microfone = traco("mic", "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1 -6 0z", "M5 11a7 7 0 0 0 14 0", "M12 18v3")
    val Nota = traco("nota", "M9 18V5l11-2v13", "M3 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M14 16a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    val Violao = traco("violao", "M4 16a5 5 0 1 0 10 0a5 5 0 1 0 -10 0", "M8.5 10a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0", "M14 8l7-6")
    val Engrenagem = traco("eng", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", "M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1")
    val Tocar = traco("tocar", "M8 5v14l11-7z")
    val Pausar = traco("pausar", "M8 5v14", "M16 5v14")
    val Som = traco("som", "M4 9v6h4l5 4V5L8 9z", "M16 9a4 4 0 0 1 0 6", "M18.5 6.5a8 8 0 0 1 0 11")
}
