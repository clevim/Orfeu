package app.orfeu.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
)

val Escuro = Cores(
    fundo = Color(0xFF0F172E), barra = Color(0xFF16203F), cartao = Color(0xFF1E2A52), linha = Color(0xFF2E3B6E),
    ouro = Color(0xFFC5A04F), ouroClaro = Color(0xFFE6CB86), texto = Color(0xFFF6F1E4), apoio = Color(0xFFB8C0DA),
    sobreOuro = Color(0xFF0F172E), acorde = Color(0xFFE6CB86),
    grave = Color(0xFF8DB8FF), agudo = Color(0xFFFFA45C), afinado = Color(0xFF7EE0A1), ouvindo = Color(0xFFAEB8DE),
    corda = Color(0xFF9AA3C4), folhaApagada = Color(0xFF2E3B6E), tarraxaOk = Color(0xFF2E2A1C),
    madeira1 = Color(0xFF3A2618), madeira2 = Color(0xFF22160D), braco = Color(0xFF2A1C12), claro = false,
)

val Claro = Cores(
    fundo = Color(0xFFF6F2E9), barra = Color(0xFFFFFFFF), cartao = Color(0xFFFFFFFF), linha = Color(0xFFDDD2BA),
    ouro = Color(0xFF8A6A1F), ouroClaro = Color(0xFF8A6A1F), texto = Color(0xFF0F172E), apoio = Color(0xFF4A5275),
    sobreOuro = Color(0xFFFFFFFF), acorde = Color(0xFF8A5A12),
    grave = Color(0xFF1F5FBF), agudo = Color(0xFFB35400), afinado = Color(0xFF1E7A3C), ouvindo = Color(0xFF5B6488),
    corda = Color(0xFF8C8470), folhaApagada = Color(0xFFE3D9C2), tarraxaOk = Color(0xFFF3E7C6),
    madeira1 = Color(0xFF6B4A2E), madeira2 = Color(0xFF4A3220), braco = Color(0xFF5A3D25), claro = true,
)

val LocalCores = staticCompositionLocalOf { Escuro }

val Cinzel = FontFamily(Font(R.font.cinzel_bold, FontWeight.Bold))
val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)
val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono_regular, FontWeight.Normal),
    Font(R.font.atkinson_mono_bold, FontWeight.Bold),
)

@Composable
fun OrfeuTheme(claro: Boolean, contraste: Boolean, content: @Composable () -> Unit) {
    val base = if (claro) Claro else Escuro
    val c = if (contraste) base.copy(apoio = base.texto, linha = base.apoio) else base
    val scheme = if (claro) {
        lightColorScheme(
            primary = c.ouro, onPrimary = c.sobreOuro, background = c.fundo, onBackground = c.texto,
            surface = c.barra, onSurface = c.texto, surfaceVariant = c.cartao, onSurfaceVariant = c.apoio, outline = c.linha,
        )
    } else {
        darkColorScheme(
            primary = c.ouro, onPrimary = c.sobreOuro, background = c.fundo, onBackground = c.texto,
            surface = c.barra, onSurface = c.texto, surfaceVariant = c.cartao, onSurfaceVariant = c.apoio, outline = c.linha,
        )
    }
    val t = TextStyle(fontFamily = Atkinson, color = c.texto)
    val typo = Typography(
        displaySmall = t.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 30.sp),
        headlineSmall = t.copy(fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 26.sp),
        titleLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
        bodyLarge = t.copy(fontSize = 20.sp, lineHeight = 28.sp),
        bodyMedium = t.copy(fontSize = 18.sp, lineHeight = 25.sp),
        bodySmall = t.copy(fontSize = 16.sp, lineHeight = 22.sp),
        labelLarge = t.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
        labelMedium = t.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
    )
    MaterialTheme(colorScheme = scheme, typography = typo) {
        CompositionLocalProvider(LocalCores provides c) { content() }
    }
}
