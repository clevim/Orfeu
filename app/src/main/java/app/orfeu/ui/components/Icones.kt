package app.orfeu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Ícones de traço do Orfeu: grade de 24, traço de 2, pontas e cantos arredondados.
 * Baseados no Lucide (https://lucide.dev, licença ISC).
 * Use com `Icon(Icones.X, tint = ...)`: a cor vem do tint.
 */
object Icones {
    private fun traco(nome: String, vararg caminhos: String): ImageVector = desenhar(nome, false, *caminhos)

    /** O mesmo traço, com o miolo pintado (para o "já está salva"). */
    private fun cheio(nome: String, vararg caminhos: String): ImageVector = desenhar(nome, true, *caminhos)

    private fun desenhar(nome: String, pintado: Boolean, vararg caminhos: String): ImageVector {
        val b = ImageVector.Builder(name = nome, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in caminhos) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = if (pintado) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    /** Círculo como caminho (o PathParser não tem <circle>). */
    private fun circulo(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    /** Lucide "house". */
    val Casa = traco(
        "casa",
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
        "M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
    )

    /** Lucide "search". */
    val Lupa = traco("lupa", circulo(11f, 11f, 8f), "M21 21l-4.3-4.3")

    /** Medidor de afinador (Lucide "gauge"): o mesmo arco com ponteiro da tela de afinar. */
    val Afinar = traco("afinar", "M12 14l4-4", "M3.34 19a10 10 0 1 1 17.32 0")

    /** Lucide "heart". */
    val Coracao = traco(
        "coracao",
        "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7z",
    )

    /** Lucide "file-text". */
    val Pdf = traco(
        "pdf",
        "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7z",
        "M14 2v4a2 2 0 0 0 2 2h4",
        "M10 9H8",
        "M16 13H8",
        "M16 17H8",
    )

    /** Lucide "mic". */
    val Microfone = traco(
        "mic",
        "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3z",
        "M19 10v2a7 7 0 0 1-14 0v-2",
        "M12 19v3",
    )

    /** Lucide "music". */
    val Nota = traco("nota", "M9 18V5l12-2v13", circulo(6f, 18f, 3f), circulo(18f, 16f, 3f))

    /** Lucide "guitar". */
    val Violao = traco(
        "violao",
        "M11.9 12.1l4.514-4.514",
        "M20.1 2.3a1 1 0 0 0-1.4 0l-1.114 1.114A2 2 0 0 0 17 4.828v1.344a2 2 0 0 1-.586 1.414A2 2 0 0 1 17.828 7h1.344a2 2 0 0 0 1.414-.586L21.7 5.3a1 1 0 0 0 0-1.4z",
        "M6 16l2 2",
        "M8.2 9.9C8.7 8.8 9.8 8 11 8c2.8 0 5 2.2 5 5 0 1.2-.8 2.3-1.9 2.8l-.9.4A2 2 0 0 0 12 18a4 4 0 0 1-4 4c-3.3 0-6-2.7-6-6a4 4 0 0 1 4-4 2 2 0 0 0 1.8-1.2z",
    )

    /** Lucide "settings". */
    val Engrenagem = traco(
        "eng",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        circulo(12f, 12f, 3f),
    )

    /** Lucide "play". */
    val Tocar = traco("tocar", "M6 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 6 19z")

    /** Lucide "pause". */
    val Pausar = traco(
        "pausar",
        "M7 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
        "M15 4h2a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z",
    )

    /** Lucide "volume-2". */
    val Som = traco(
        "som",
        "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
        "M16 9a5 5 0 0 1 0 6",
        "M19.364 18.364a9 9 0 0 0 0-12.728",
    )

    /** Lucide "rotate-ccw". */
    val Recomecar = traco("recomecar", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5")

    /** Lucide "star": o símbolo de salvar no repertório (o mesmo na aba Repertório). */
    private const val ESTRELA = "M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"
    val Estrela = traco("estrela", ESTRELA)
    val EstrelaCheia = cheio("estrela-cheia", ESTRELA)

    /** Lucide "trash-2". */
    val Lixeira = traco(
        "lixeira",
        "M3 6h18", "M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6", "M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2", "M10 11v6", "M14 11v6",
    )

    /** Folha com uma nota (no estilo do Lucide "file-music"): abrir a cifra. */
    val Cifra = traco(
        "cifra",
        "M14.5 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7.5z",
        "M14 2v6h6",
        circulo(10f, 17f, 2f),
        "M12 17v-6l3 1",
    )

    /** Lucide "monitor-play": "Vídeo com a cifra" (o mesmo ícone na página da música e na cifra). */
    val Video = traco(
        "video",
        "M10 7.75a.75.75 0 0 1 1.142-.638l3.664 2.249a.75.75 0 0 1 0 1.278l-3.664 2.25a.75.75 0 0 1-1.142-.64z",
        "M12 17v4", "M8 21h8",
        "M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
    )

    /** Lucide "sliders-horizontal": "Opções" da cifra (diferente da engrenagem dos Ajustes do app). */
    val Controles = traco(
        "controles",
        "M21 4h-7", "M10 4H3", "M21 12h-9", "M8 12H3", "M21 20h-5", "M12 20H3", "M14 2v4", "M8 10v4", "M16 18v4",
    )

    /** Lucide "chevrons-down-up": recolher o vídeo numa faixa. */
    val Recolher = traco("recolher", "M7 20l5-5 5 5", "M7 4l5 5 5-5")

    /** Lucide "chevrons-up-down": mostrar o vídeo inteiro de novo. */
    val Expandir = traco("expandir", "M7 15l5 5 5-5", "M7 9l5-5 5 5")
}
