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
)

val Escuro = Cores(
    fundo = Color(0xFF0F172E), barra = Color(0xFF16203F), cartao = Color(0xFF1E2A52), linha = Color(0xFF5E70AC),
    ouro = Color(0xFFC5A04F), ouroClaro = Color(0xFFE6CB86), texto = Color(0xFFF6F1E4), apoio = Color(0xFFB8C0DA),
    sobreOuro = Color(0xFF0F172E), acorde = Color(0xFFE6CB86),
    grave = Color(0xFF8DB8FF), agudo = Color(0xFFFFA45C), afinado = Color(0xFF7EE0A1), ouvindo = Color(0xFFAEB8DE),
    corda = Color(0xFF9AA3C4), folhaApagada = Color(0xFF2E3B6E), tarraxaOk = Color(0xFF2E2A1C),
    madeira1 = Color(0xFF3A2618), madeira2 = Color(0xFF22160D), braco = Color(0xFF2A1C12), claro = false,
)

val Claro = Cores(
    fundo = Color(0xFFF6F2E9), barra = Color(0xFFFFFFFF), cartao = Color(0xFFFFFFFF), linha = Color(0xFF9C8A63),
    ouro = Color(0xFF8A6A1F), ouroClaro = Color(0xFF8A6A1F), texto = Color(0xFF0F172E), apoio = Color(0xFF4A5275),
    sobreOuro = Color(0xFFFFFFFF), acorde = Color(0xFF7A4A0A),
    grave = Color(0xFF1F5FBF), agudo = Color(0xFFA64E00), afinado = Color(0xFF1E7A3C), ouvindo = Color(0xFF5B6488),
    corda = Color(0xFF8C8470), folhaApagada = Color(0xFFE3D9C2), tarraxaOk = Color(0xFFF3E7C6),
    madeira1 = Color(0xFF6B4A2E), madeira2 = Color(0xFF4A3220), braco = Color(0xFF5A3D25), claro = true,
)

/** Alto contraste escuro: fundo mais fundo, texto branco, ouro mais claro e bordas bem visíveis. */
private val EscuroContraste = Escuro.copy(
    fundo = Color(0xFF060B1C), barra = Color(0xFF0B1228), cartao = Color(0xFF121B3A), linha = Color(0xFF9AA3C4),
    ouro = Color(0xFFE6CB86), ouroClaro = Color(0xFFF4E2B0), texto = Color(0xFFFFFFFF), apoio = Color(0xFFE4E8F5),
    sobreOuro = Color(0xFF060B1C), acorde = Color(0xFFFFDD8F),
    grave = Color(0xFFA9CBFF), agudo = Color(0xFFFFB680), afinado = Color(0xFF93F0B4), ouvindo = Color(0xFFD0D6EE),
    // folhas apagadas e cordas ainda visíveis sobre o fundo (3:1 ou mais)
    corda = Color(0xFFC4CAE0), folhaApagada = Color(0xFF56679F), tarraxaOk = Color(0xFF3A3420),
    contraste = true,
)

/** Alto contraste claro: branco puro, texto preto, ouro mais escuro e bordas escuras. */
private val ClaroContraste = Claro.copy(
    fundo = Color(0xFFFFFFFF), barra = Color(0xFFFFFFFF), cartao = Color(0xFFFFFFFF), linha = Color(0xFF0F172E),
    ouro = Color(0xFF654A0E), ouroClaro = Color(0xFF654A0E), texto = Color(0xFF000000), apoio = Color(0xFF1A2040),
    sobreOuro = Color(0xFFFFFFFF), acorde = Color(0xFF6B3F00),
    grave = Color(0xFF0F4A9E), agudo = Color(0xFF8F4300), afinado = Color(0xFF145A2B), ouvindo = Color(0xFF2E3658),
    corda = Color(0xFF5E5746), folhaApagada = Color(0xFF8C8470), tarraxaOk = Color(0xFFF3E7C6),
    contraste = true,
)

val LocalCores = staticCompositionLocalOf { Escuro }

/** Raio dos botões e campos (todos iguais). Pílula só em filtros e chips. */
val RAIO_BOTAO = 14.dp

/** Raio dos cartões, painéis e avisos. */
val RAIO_CARTAO = 20.dp

/** Espessura única das bordas (cartões, botões, campos). Seleção usa [BORDA_SELECAO]. */
val BORDA = 1.5.dp

/** Borda do item escolhido (chip, aba, versão): ouro sólido. */
val BORDA_SELECAO = 2.dp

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

val Cinzel = FontFamily(Font(R.font.cinzel_bold, FontWeight.Bold))
val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)
val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono_regular, FontWeight.Normal),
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
        displayLarge = p.displayLarge.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
        displayMedium = p.displayMedium.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
        displaySmall = t.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 30.sp),
        headlineLarge = p.headlineLarge.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
        headlineMedium = p.headlineMedium.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold),
        headlineSmall = t.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 26.sp),
        titleLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleSmall = p.titleSmall.atk().copy(fontWeight = FontWeight.Bold),
        bodyLarge = t.copy(fontSize = 20.sp, lineHeight = 28.sp),
        bodyMedium = t.copy(fontSize = 18.sp, lineHeight = 25.sp),
        bodySmall = t.copy(fontSize = 16.sp, lineHeight = 22.sp),
        labelLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
        labelMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
        labelSmall = p.labelSmall.atk().copy(fontWeight = FontWeight.Bold),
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
