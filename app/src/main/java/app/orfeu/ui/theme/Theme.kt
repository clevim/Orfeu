package app.orfeu.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.R

/**
 * Cores do Orfeu, DNA "Bancada": os materiais do violão (ébano, abeto, bronze das cordas, níquel dos trastes).
 *
 * Nomes novos (use estes no código novo): [fundo] Ébano/Abeto, [sup] Jacarandá/Papel, [sup2] Cedro, [boca],
 * [texto] Abeto/Ébano, [apoio] Lixa, [filete] (bordas de controle e filetes, 3:1 ou mais), [bronze] (ação principal,
 * acordes, item ativo), [sobreBronze] (texto no botão cheio), [niquel] (trastes, pestana, cordas), [verde] (afinado,
 * sempre com ✓), [grave] tinta azul (aperte, com ↑), [agudo] vermelhão (afrouxe e erros, com ↓), [tessela] (só enfeite).
 *
 * Os nomes antigos continuam valendo e apontam para as cores novas: barra = sup, cartao = sup, linha = filete,
 * ouro = bronze, sobreOuro = sobreBronze, acorde = bronze, afinado = verde, corda = níquel, folhaApagada = tessela.
 */
data class Cores(
    val fundo: Color,
    val barra: Color,
    val cartao: Color,
    val linha: Color,
    val ouro: Color,
    val ouroClaro: Color,
    val texto: Color,
    val apoio: Color,
    val sobreOuro: Color,
    val acorde: Color,
    val grave: Color,
    val agudo: Color,
    val afinado: Color,
    val ouvindo: Color,
    val corda: Color,
    val folhaApagada: Color,
    val tarraxaOk: Color,
    val madeira1: Color,
    val madeira2: Color,
    val braco: Color,
    val claro: Boolean,
    val contraste: Boolean = false,
    /** Cedro: linha atual da cifra, tesselas, item apertado. Um tom acima de [sup]. */
    val sup2: Color = cartao,
    /** Boca do violão: o mais escuro (centro da roseta do afinador, fundo da marca). */
    val boca: Color = fundo,
    /** Níquel dos trastes: trastes dos diagramas, pestana, cordas, rastilho. */
    val niquel: Color = corda,
    /** Tesselas decorativas da roseta. Não levam informação (contraste baixo de propósito). */
    val tessela: Color = folhaApagada,
) {
    /** Jacarandá (escuro) / Papel de planta (claro): barra de baixo, dock, campos, etiqueta. */
    val sup: Color get() = barra
    /** Filete: bordas de controle e linhas de separação (3:1 ou mais sobre fundo e sup). */
    val filete: Color get() = linha
    /** Bronze da corda: ação principal, acordes, item ativo. Uma função só. */
    val bronze: Color get() = ouro
    /** Texto e ícone sobre o bronze cheio. */
    val sobreBronze: Color get() = sobreOuro
    /** Marchetaria: afinado, corda pronta (sempre com ✓). */
    val verde: Color get() = afinado
}

/** Escuro, "Ébano" (padrão). Contrastes sobre Ébano: texto 15,6; apoio 9,5; filete 3,6; bronze 8,3. */
val Escuro = Cores(
    fundo = Color(0xFF14100D), barra = Color(0xFF1F1915), cartao = Color(0xFF1F1915), linha = Color(0xFF7A6A5B),
    ouro = Color(0xFFD9A066), ouroClaro = Color(0xFFE6B886), texto = Color(0xFFF2E8D5), apoio = Color(0xFFC4B6A2),
    sobreOuro = Color(0xFF14100D), acorde = Color(0xFFD9A066),
    grave = Color(0xFF93B6EA), agudo = Color(0xFFF2906F), afinado = Color(0xFF7CCB98), ouvindo = Color(0xFFC4B6A2),
    corda = Color(0xFFB7BCC0), folhaApagada = Color(0xFF4A3E35), tarraxaOk = Color(0xFF1E2A22),
    madeira1 = Color(0xFF3A2A1E), madeira2 = Color(0xFF241B14), braco = Color(0xFF1A1410), claro = false,
    sup2 = Color(0xFF2A221C), boca = Color(0xFF0B0806), niquel = Color(0xFFB7BCC0), tessela = Color(0xFF4A3E35),
)

/** Claro, "Abeto" (tampo do violão). Contrastes sobre Abeto: texto 15,5; apoio 7,0; filete 3,6; bronze 5,3. */
val Claro = Cores(
    fundo = Color(0xFFF4ECDD), barra = Color(0xFFFBF7EF), cartao = Color(0xFFFBF7EF), linha = Color(0xFF8A7864),
    ouro = Color(0xFF8A5522), ouroClaro = Color(0xFF8A5522), texto = Color(0xFF1A1410), apoio = Color(0xFF5A4C3F),
    sobreOuro = Color(0xFFFFF8EC), acorde = Color(0xFF8A5522),
    grave = Color(0xFF2556A3), agudo = Color(0xFFB0391C), afinado = Color(0xFF276A41), ouvindo = Color(0xFF5A4C3F),
    corda = Color(0xFF575D61), folhaApagada = Color(0xFFD6C8B0), tarraxaOk = Color(0xFFE3EFE5),
    madeira1 = Color(0xFF6B4A2E), madeira2 = Color(0xFF4A3220), braco = Color(0xFF2A1F17), claro = true,
    sup2 = Color(0xFFEADFCB), boca = Color(0xFF14100D), niquel = Color(0xFF575D61), tessela = Color(0xFFD6C8B0),
)

/** Alto contraste escuro: fundo mais fundo, texto branco, filete a 6,7:1, bronze mais claro. */
private val EscuroContraste = Escuro.copy(
    fundo = Color(0xFF0A0806), barra = Color(0xFF15110E), cartao = Color(0xFF15110E), linha = Color(0xFFA39383),
    ouro = Color(0xFFEDB77F), ouroClaro = Color(0xFFF4CFA4), texto = Color(0xFFFFFFFF), apoio = Color(0xFFEDE4D6),
    sobreOuro = Color(0xFF0A0806), acorde = Color(0xFFEDB77F),
    grave = Color(0xFFB0CDF6), agudo = Color(0xFFFFAA8C), afinado = Color(0xFF96E3B1), ouvindo = Color(0xFFEDE4D6),
    // tesselas e cordas ainda visíveis sobre o fundo (3:1 ou mais)
    corda = Color(0xFFD3D7DA), folhaApagada = Color(0xFF6E5E50), tarraxaOk = Color(0xFF1E3326),
    sup2 = Color(0xFF231C16), boca = Color(0xFF000000), niquel = Color(0xFFD3D7DA), tessela = Color(0xFF6E5E50),
    contraste = true,
)

/** Alto contraste claro: branco puro, texto preto, filete escuro (8:1), bronze mais escuro. */
private val ClaroContraste = Claro.copy(
    fundo = Color(0xFFFFFFFF), barra = Color(0xFFFFFFFF), cartao = Color(0xFFFFFFFF), linha = Color(0xFF5C4E40),
    ouro = Color(0xFF6B3E14), ouroClaro = Color(0xFF6B3E14), texto = Color(0xFF000000), apoio = Color(0xFF2E241B),
    sobreOuro = Color(0xFFFFFFFF), acorde = Color(0xFF6B3E14),
    grave = Color(0xFF173F80), agudo = Color(0xFF8A2A12), afinado = Color(0xFF17502F), ouvindo = Color(0xFF2E241B),
    corda = Color(0xFF3B4044), folhaApagada = Color(0xFF9C8C78), tarraxaOk = Color(0xFFE3EFE5),
    sup2 = Color(0xFFF1E8D8), boca = Color(0xFF000000), niquel = Color(0xFF3B4044), tessela = Color(0xFF9C8C78),
    contraste = true,
)

val LocalCores = staticCompositionLocalOf { Escuro }

/** Raio dos botões e campos (12 dp, todos iguais). */
val RAIO_BOTAO = 12.dp

/** Raio de painéis e avisos que ainda têm fundo próprio. Cartões viram linhas com filete. */
val RAIO_CARTAO = 12.dp

/** Pílula: só em chips de escolha (instrumento, filtros). */
val RAIO_CHIP = 26.dp

/** Etiqueta do luthier (peça de papel colada) e peças pequenas (tom, ficha). */
val RAIO_ETIQUETA = 4.dp

/** Tarraxas da cabeça do instrumento no afinador. */
val RAIO_TARRAXA = 10.dp

/** Borda de controle (botão de contorno, campo, chip). Só controles têm borda. */
val BORDA = 1.5.dp

/** Filete: linha de separação entre itens e grupos (sem cartão, sem sombra). */
val FILETE = 1.dp

/** Borda do item escolhido (chip, versão): bronze sólido. */
val BORDA_SELECAO = 2.dp

/** Margem lateral das telas. Espaços em passos de 4: 8, 12, 16, 24, 32. */
val MARGEM = 20.dp

/**
 * Cores para uma "ilha escura" dentro do tema claro (ex.: a mão do instrumento no afinador):
 * no claro, as cordas douradas e cinzas somem na madeira; sobre o azul-marinho elas aparecem.
 * No tema escuro devolve as próprias cores.
 */
fun Cores.ilha(): Cores = when {
    !claro -> this
    contraste -> EscuroContraste
    else -> Escuro
}

/** Literata (TypeTogether, OFL): títulos de tela, nomes de música, marca ORFEU. */
val Literata = FontFamily(
    Font(R.font.literata_medium, FontWeight.Medium),
    Font(R.font.literata_semibold, FontWeight.SemiBold),
    Font(R.font.literata_semibold, FontWeight.Bold),
)

/** Atkinson Hyperlegible Next (Braille Institute, OFL): toda a interface. */
val Atkinson = FontFamily(
    Font(R.font.atkinson_next_regular, FontWeight.Normal),
    Font(R.font.atkinson_next_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_next_bold, FontWeight.Bold),
)

/** Atkinson Hyperlegible Mono (OFL): cifra, acordes, números, cotas. */
val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono_regular, FontWeight.Normal),
    Font(R.font.atkinson_mono_medium, FontWeight.Medium),
    Font(R.font.atkinson_mono_bold, FontWeight.SemiBold),
    Font(R.font.atkinson_mono_bold, FontWeight.Bold),
)

private fun TextStyle.atk() = copy(fontFamily = Atkinson)

/**
 * Tema do Orfeu.
 * @param letra aumento das letras do app inteiro (1 = como o Android está; 1.15, 1.3 = maior).
 */
@Composable
fun OrfeuTheme(claro: Boolean, contraste: Boolean, letra: Float = 1f, content: @Composable () -> Unit) {
    val c = when {
        claro && contraste -> ClaroContraste
        claro -> Claro
        contraste -> EscuroContraste
        else -> Escuro
    }
    val scheme = if (claro) {
        lightColorScheme(
            primary = c.ouro, onPrimary = c.sobreOuro, primaryContainer = c.cartao, onPrimaryContainer = c.texto,
            secondary = c.ouro, onSecondary = c.sobreOuro, tertiary = c.ouro, onTertiary = c.sobreOuro,
            background = c.fundo, onBackground = c.texto,
            surface = c.barra, onSurface = c.texto, surfaceVariant = c.cartao, onSurfaceVariant = c.apoio,
            surfaceTint = c.barra, outline = c.linha, outlineVariant = c.linha,
            surfaceContainerLowest = c.fundo, surfaceContainerLow = c.cartao, surfaceContainer = c.cartao,
            surfaceContainerHigh = c.cartao, surfaceContainerHighest = c.linha,
        )
    } else {
        darkColorScheme(
            primary = c.ouro, onPrimary = c.sobreOuro, primaryContainer = c.cartao, onPrimaryContainer = c.texto,
            secondary = c.ouro, onSecondary = c.sobreOuro, tertiary = c.ouro, onTertiary = c.sobreOuro,
            background = c.fundo, onBackground = c.texto,
            surface = c.barra, onSurface = c.texto, surfaceVariant = c.cartao, onSurfaceVariant = c.apoio,
            surfaceTint = c.barra, outline = c.linha, outlineVariant = c.linha,
            surfaceContainerLowest = c.fundo, surfaceContainerLow = c.cartao, surfaceContainer = c.cartao,
            surfaceContainerHigh = c.cartao, surfaceContainerHighest = c.linha,
        )
    }
    val p = Typography()
    // Sem cor fixa no estilo: assim o texto dos botões usa a cor do botão (ex.: azul sobre o ouro).
    val t = TextStyle(fontFamily = Atkinson)
    val typo = Typography(
        displayLarge = Tipo.tituloMusica,
        displayMedium = Tipo.tituloTela,
        displaySmall = Tipo.titulo28,
        headlineLarge = Tipo.tituloTela,
        headlineMedium = Tipo.titulo28,
        headlineSmall = Tipo.titulo28,
        titleLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
        titleSmall = p.titleSmall.atk().copy(fontWeight = FontWeight.Bold),
        bodyLarge = t.copy(fontSize = 19.sp, lineHeight = 27.sp),
        bodyMedium = t.copy(fontSize = 19.sp, lineHeight = 27.sp),
        bodySmall = t.copy(fontSize = 16.sp, lineHeight = 22.sp),
        labelLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
        labelMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
        labelSmall = t.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
    )
    val d = LocalDensity.current
    // O aumento do app vai por cima do tamanho do Android, sem passar do dobro (o máximo do próprio Android).
    val escala = (d.fontScale * letra).coerceAtMost(maxOf(d.fontScale, 2f))
    MaterialTheme(colorScheme = scheme, typography = typo) {
        CompositionLocalProvider(
            LocalCores provides c,
            LocalContentColor provides c.texto,
            LocalDensity provides Density(d.density, escala),
        ) { content() }
    }
}

