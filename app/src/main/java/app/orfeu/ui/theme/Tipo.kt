package app.orfeu.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Escala tipográfica da Bancada. Seis degraus (14 · 16 · 19 · 22 · 28 · 40) mais a nota do afinador (72)
 * e os números grandes do tom e da velocidade (32). Nenhum fontSize solto fora daqui no código novo.
 *
 * Os estilos não têm cor: a cor vem de quem usa (ex.: `color = c.apoio`) ou do conteúdo (botão).
 * O tamanho em sp cresce com o "Tamanho do texto" do app (via LocalDensity no OrfeuTheme).
 * A cota é sempre em caixa-alta: passe o texto com `.uppercase()` (ou use o componente Cota).
 */
object Tipo {
    // Literata: títulos e nomes de música
    /** Nome da música na página da música e na etiqueta grande. 40 sp. */
    val tituloMusica = TextStyle(fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 46.sp)
    /** Título de tela ("Boa noite.", "Repertório"). 38 sp. */
    val tituloTela = TextStyle(fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 38.sp, lineHeight = 44.sp)
    /** Título de folha menor (cifra, afinador) e da etiqueta "Continuar tocando". 28 sp. */
    val titulo28 = TextStyle(fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp)
    /** Nome da música numa linha de lista (busca, repertório, versões). 22 sp. */
    val tituloLinha = TextStyle(fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp)
    /** Marca ORFEU ao lado do símbolo: caixa-alta espaçada 0,20 em. 19 sp. */
    val marca = TextStyle(fontFamily = Literata, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, letterSpacing = 0.2.em)

    // Atkinson Hyperlegible Next: interface
    /** Texto corrido e linhas de ferramenta. 19 sp. */
    val corpo = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 19.sp, lineHeight = 27.sp)
    /** Título de linha de ferramenta e texto com peso ("Afinar o instrumento"). 19 sp, 700. */
    val corpoForte = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp)
    /** Texto de apoio (cantor, explicação). 16 sp. */
    val apoio = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp)
    /** Rótulo de botão. 19 sp, 700. */
    val botao = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp)
    /** Rótulo pequeno (barra de abas, chip compacto). 14 sp, 600 (700 quando ativo). Mínimo do app. */
    val rotulo = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp)
    /** Instrução do afinador ("Aperte a corda um pouco"). 22 sp, 700. */
    val instrucao = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp)
    /** Nota grande dentro da boca da roseta ("Lá"). 72 sp, 700. */
    val notaAfinador = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 72.sp, lineHeight = 76.sp)

    // Atkinson Hyperlegible Mono: cifra, números, cotas
    /** Cota: rótulo de seção em caixa-alta espaçada (INTRO, TOM, CONTINUAR TOCANDO). 14 sp, 500. */
    val cota = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.1.em)
    /** Ficha técnica numa linha ("4 VERSÕES · CIFRA CLUB", "TOM G"). Igual à cota. */
    val ficha = cota
    /** Acorde na cifra e nos diagramas. 20 sp, 700. Cor: c.bronze. */
    val acorde = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp)
    /** Letra da música na cifra. 20 sp, 500. */
    val letraCifra = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp)
    /** Valor da ficha técnica (G, 3, 1/4) e números médios. 22 sp, 700. */
    val numero = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp)
    /** Número grande do tom e da velocidade no dock da cifra. 32 sp, 700. */
    val numeroGrande = TextStyle(fontFamily = AtkinsonMono, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp)
}
