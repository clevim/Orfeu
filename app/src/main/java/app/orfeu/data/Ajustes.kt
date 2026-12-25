package app.orfeu.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class Ajustes(
    /** tamanho da letra da cifra (índice em [Tamanhos.cifraSp]) */
    val fonte: Int = 0,
    val claro: Boolean = false,
    val contraste: Boolean = false,
    val voz: Boolean = true,
    val la: Int = 440,
    val automatico: Boolean = true,
    val velocidade: Int = 2,
    /** tamanho das letras do app inteiro (índice em [Tamanhos.letraApp]) */
    val letra: Int = 0,
)

private val Context.dataStore by preferencesDataStore(name = "ajustes")

private object K {
    val fonte = intPreferencesKey("fonte")
    val claro = booleanPreferencesKey("claro")
    val contraste = booleanPreferencesKey("contraste")
    val voz = booleanPreferencesKey("voz")
    val la = intPreferencesKey("la")
    val automatico = booleanPreferencesKey("automatico")
    val velocidade = intPreferencesKey("velocidade")
    val letra = intPreferencesKey("letra")
}

class AjustesRepo(private val ctx: Context) {
    val fluxo: Flow<Ajustes> = ctx.dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { ler(it) }
        .distinctUntilChanged()

    suspend fun salvar(a: Ajustes) {
        ctx.dataStore.edit { p -> escrever(p, a) }
    }

    /** Muda a partir do valor gravado agora (dois toques rápidos não se perdem). */
    suspend fun mudar(f: (Ajustes) -> Ajustes) {
        ctx.dataStore.edit { p -> escrever(p, f(ler(p))) }
    }

    private fun ler(p: Preferences) = Ajustes(
        fonte = (p[K.fonte] ?: 0).coerceIn(0, Tamanhos.cifraSp.size - 1),
        claro = p[K.claro] ?: false,
        contraste = p[K.contraste] ?: false,
        voz = p[K.voz] ?: true,
        la = (p[K.la] ?: 440).coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX),
        automatico = p[K.automatico] ?: true,
        velocidade = (p[K.velocidade] ?: 2).coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX),
        letra = (p[K.letra] ?: 0).coerceIn(0, Tamanhos.letraApp.size - 1),
    )

    private fun escrever(p: MutablePreferences, a: Ajustes) {
        p[K.fonte] = a.fonte.coerceIn(0, Tamanhos.cifraSp.size - 1)
        p[K.claro] = a.claro
        p[K.contraste] = a.contraste
        p[K.voz] = a.voz
        p[K.la] = a.la.coerceIn(Tamanhos.LA_MIN, Tamanhos.LA_MAX)
        p[K.automatico] = a.automatico
        p[K.velocidade] = a.velocidade.coerceIn(Tamanhos.VEL_MIN, Tamanhos.VEL_MAX)
        p[K.letra] = a.letra.coerceIn(0, Tamanhos.letraApp.size - 1)
    }
}

object Tamanhos {
    val cifraSp = listOf(18, 22, 26, 30)
    val nomes = listOf("Normal", "Grande", "Muito grande", "Enorme")

    /** Aumento das letras do app inteiro, por cima do tamanho escolhido no Android. */
    val letraApp = listOf(1f, 1.15f, 1.3f)
    val nomesLetraApp = listOf("Normal", "Grande", "Muito grande")

    const val LA_MIN = 430
    const val LA_MAX = 450
    const val VEL_MIN = 1
    const val VEL_MAX = 6
}
