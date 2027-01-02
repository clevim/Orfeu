package app.orfeu.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Ícones do Orfeu no estilo "Bancada": desenho técnico, grade de 24, traço de 1,75 (detalhes finos de 1,2),
 * pontas retas e cantos vivos, sem preenchimento (só o play, a pausa e os cursores são cheios), sem brilho.
 * Sempre com rótulo ao lado. Use com `Icon(Icones.X, tint = ...)`: a cor vem do tint.
 * Ícones do ofício: [Afinar] é o diapasão, [Repertorio] é o caderno de cifras, [Lupa] é a lupa do luthier.
 */
object Icones {
    /** Um traço do ícone: [d] caminho SVG, [w] espessura, [cheio] pintado por dentro. */
    private class P(val d: String, val w: Float = 1.75f, val cheio: Boolean = false)

    private fun fino(d: String) = P(d, 1.2f)
    private fun cheio(d: String) = P(d, 0f, true)

    private fun icone(nome: String, vararg partes: Any): ImageVector {
        val b = ImageVector.Builder(name = nome, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (x in partes) {
            val p = if (x is P) x else P(x as String)
            b.addPath(
                pathData = PathParser().parsePathString(p.d).toNodes(),
                fill = if (p.cheio) SolidColor(Color.Black) else null,
                stroke = if (p.w > 0f) SolidColor(Color.Black) else null,
                strokeLineWidth = p.w,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
            )
        }
        return b.build()
    }

    /** Círculo como caminho (o PathParser não tem <circle>). */
    private fun circulo(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    /** Mira: "Acertar" (a cifra acerta o passo com a música na linha tocada). */
    val Alvo = icone("alvo", circulo(12f, 12f, 6.5f), cheio(circulo(12f, 12f, 1.8f)), "M12 2.5v3.5M12 18v3.5M2.5 12H6M18 12h3.5")

    /** Seta para baixo: "Esconder" o vídeo (ele recolhe para cima e some). */
    val Abaixo = icone("abaixo", "M6 9.5l6 6 6-6")

    /** Seta para cima: "Mostrar e ouvir" (o vídeo volta). */
    val Acima = icone("acima", "M6 14.5l6-6 6 6")

    /** Casa: Início. */
    val Casa = icone("casa", "M4 11.5L12 5l8 6.5V20h-5.5v-5.5h-5V20H4z")

    /** Lupa do luthier, com a cruz de mira: Cifras e Procurar. */
    val Lupa = icone("lupa", circulo(10.5f, 10.5f, 6f), "M15 15l5 5", fino("M8 10.5h5M10.5 8v5"))

    /** Diapasão (garfo de afinação): Afinar. */
    val Afinar = icone("afinar", "M8 3v8.5a4 4 0 0 0 8 0V3", "M12 15.5V21", fino("M4 6.5h2M18 6.5h2M3.5 10h2.5M18 10h2.5"))

    /** Caderno de cifras com espiral: Repertório. */
    val Repertorio = icone(
        "repertorio",
        "M7 3.5h11v17H7z",
        "M4.5 6.5h4M4.5 10.5h4M4.5 14.5h4M4.5 18.5h4",
        fino("M11 8h4.5M11 11.5h4.5"),
    )

    /** Coração (pouco usado). */
    val Coracao = icone(
        "coracao",
        "M12 20l-7.5-7.5a4.6 4.6 0 0 1 6.5-6.5l1 1 1-1a4.6 4.6 0 0 1 6.5 6.5z",
    )

    /** Folha com canto dobrado e linhas: PDF. */
    val Pdf = icone("pdf", "M6 3.5h8.5L18 7v13.5H6z", "M14 3.5V7h4", fino("M9 12h6M9 15h6M9 18h4"))

    /** Microfone: Falar. */
    val Microfone = icone("mic", "M9 6.5a3 3 0 0 1 6 0v4.5a3 3 0 0 1-6 0z", "M6 11a6 6 0 0 0 12 0", "M12 17v3.5M9 20.5h6")

    /** Nota musical. */
    val Nota = icone("nota", "M9 17.5V5.5l11-2v12", circulo(6.5f, 17.5f, 2.5f), circulo(17.5f, 15.5f, 2.5f))

    /** Violão de perfil (pouco usado). */
    val Violao = icone(
        "violao",
        "M14 10l5.5-5.5", "M18 3.5l2.5 2.5",
        "M9.5 8.5a3.5 3.5 0 0 1 5.5 4.3 3 3 0 0 1-2.3 2.7 4.5 4.5 0 1 1-6.2-6.2 3 3 0 0 1 3-.8z",
        fino("M8 16l1 1"),
    )

    /** Três réguas com cursor: Ajustes do app. */
    val Engrenagem = icone(
        "ajustes",
        "M4 7h16M4 12h16M4 17h16",
        cheio("M13 5h3v4h-3z"), cheio("M7 10h3v4H7z"), cheio("M15 15h3v4h-3z"),
    )

    /** Play (cheio). */
    val Tocar = icone("tocar", cheio("M8 5v14l11-7z"))

    /** Pausa (cheia). */
    val Pausar = icone("pausar", cheio("M7 5h3.5v14H7z"), cheio("M13.5 5H17v14h-3.5z"))

    /** Alto-falante: Ouvir a nota (afinador). */
    val Som = icone("som", "M4 9h3.5L12 5v14l-4.5-4H4z", "M16 9a4.5 4.5 0 0 1 0 6", "M18.5 6.5a8 8 0 0 1 0 11")

    /** Seta em volta: Recomeçar. */
    val Recomecar = icone("recomecar", "M4.5 12a7.5 7.5 0 1 0 2.2-5.3L4.5 9", "M4.5 4.5V9H9")

    /** Marcador de página: Salvar no repertório. */
    private const val MARCADOR = "M7 3.5h10v17l-5-4-5 4z"
    val Marcador = icone("marcador", MARCADOR)
    val MarcadorCheio = icone("marcador-cheio", P(MARCADOR, 1.75f, true))

    /** Nome antigo: o "salvar" agora é o marcador de página (o mesmo em todas as telas). */
    val Estrela = Marcador
    val EstrelaCheia = MarcadorCheio

    /** Lixeira: Remover. */
    val Lixeira = icone("lixeira", "M4 6.5h16", "M6.5 6.5v14h11v-14", "M9 6.5v-3h6v3", fino("M10 10.5v6.5M14 10.5v6.5"))

    /** Folha com uma nota: abrir a cifra. */
    val Cifra = icone("cifra", "M6 3.5h8.5L18 7v13.5H6z", "M14 3.5V7h4", cheio(circulo(10.5f, 16.5f, 1.8f)), "M12.3 16.5v-6l3 1")

    /** Tela com play: Ouvir no YouTube e Vídeo com a cifra. */
    val Video = icone("video", "M3.5 5.5h17v13h-17z", cheio("M10 9v6l5-3z"))

    /** Réguas com marcas: Opções da cifra. */
    val Controles = icone("controles", "M4 6h16M4 12h16M4 18h16", "M15 3.5v5M9 9.5v5M13 15.5v5")

    /** Recolher o vídeo numa faixa. */
    val Recolher = icone("recolher", "M7 20l5-5 5 5", "M7 4l5 5 5-5")

    /** Mostrar o vídeo inteiro de novo. */
    val Expandir = icone("expandir", "M7 15l5 5 5-5", "M7 9l5-5 5 5")

    /** Seta para a esquerda: Voltar. */
    val Voltar = icone("voltar", "M19 12H5", "M11 6l-6 6 6 6")

    /** "›": abre uma linha. */
    val Seta = icone("seta", "M9.5 6l6 6-6 6")

    /** ✓ desenhado (corda afinada, item escolhido). */
    val Check = icone("check", "M5 12.5l4.5 4.5L19 7.5")

    /** Mais e menos (tom, velocidade). */
    val Mais = icone("mais", "M12 5v14M5 12h14")
    val Menos = icone("menos", "M5 12h14")

    /** Setas do afinador: aperte (↑, nota baixa) e afrouxe (↓, nota alta). */
    val Aperte = icone("aperte", "M12 19V5", "M6 11l6-6 6 6")
    val Afrouxe = icone("afrouxe", "M12 5v14", "M6 13l6 6 6-6")

    /** Palheta com uma nota riscada: Aprender (exercícios). */
    val Aprender = icone(
        "aprender",
        "M12 21c-4.2-3.6-7.5-8.3-7.5-12 0-3.4 3.4-5.5 7.5-5.5s7.5 2.1 7.5 5.5c0 3.7-3.3 8.4-7.5 12z",
        fino("M13.5 7.5v6"), cheio(circulo(11.6f, 13.6f, 1.9f)), fino("M13.5 7.5l2 .8"),
    )

    /** Metrônomo (pirâmide com o pêndulo): Batidas. */
    val Metronomo = icone("metronomo", "M9 3.5h6l4 17H5z", "M5.8 17h12.4", "M12 14.5L16.5 6", fino("M10 8h1.5M9.5 11h1.5"))

    /** Duas setas trocando de lugar: Trocar acordes. */
    val Trocar = icone("trocar", "M4.5 8.5h14", "M15 5l3.5 3.5L15 12", "M19.5 15.5h-14", "M9 12l-3.5 3.5L9 19")

    /** Grade do braço com duas bolinhas: Conhecer acordes. */
    val Acorde = icone(
        "acorde",
        "M5.5 4h13", "M5.5 4v16.5M10 4v16.5M14.5 4v16.5M18.5 4v16.5",
        fino("M5.5 9h13M5.5 14h13"), cheio(circulo(10f, 11.5f, 2f)), cheio(circulo(14.5f, 16.5f, 2f)),
    )

    /** Orelha: Treinar o ouvido. */
    val Ouvido = icone("ouvido", "M7 9.5a5 5 0 0 1 10 0c0 3.2-3.5 4.3-3.5 7.5a3 3 0 0 1-5.5 1.6", "M10 9.5a2 2 0 0 1 4 0c0 1.3-1.5 1.7-1.5 3")

    /** "✗" desenhado: resposta errada (sempre com a palavra ao lado). */
    val Xis = icone("xis", "M6.5 6.5l11 11M17.5 6.5l-11 11")

    /** Três fichas de acorde em fila com a seta embaixo: Tocar uma sequência. */
    val Sequencia = icone(
        "sequencia",
        "M3.5 4.5H8v6H3.5z", "M9.75 4.5h4.5v6h-4.5z", "M16 4.5h4.5v6H16z",
        "M4 16.5h15", "M16 13.5l3 3-3 3",
    )

    /** Seta descendo para a bandeja: Baixar a versão nova (Atualização). */
    val Baixar = icone("baixar", "M12 3.5v11", "M7 10l5 5 5-5", "M4.5 16.5v4h15v-4")
}
