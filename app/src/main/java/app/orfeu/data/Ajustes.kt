package app.orfeu.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Ajustes(
    val fonte: Int = 1,
    val claro: Boolean = false,
    val contraste: Boolean = false,
    val voz: Boolean = true,
    val la: Int = 440,
    val automatico: Boolean = true,
    val velocidade: Int = 2,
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
}

class AjustesRepo(private val ctx: Context) {
    val fluxo: Flow<Ajustes> = ctx.dataStore.data.map { p ->
        Ajustes(
            fonte = p[K.fonte] ?: 1,
            claro = p[K.claro] ?: false,
            contraste = p[K.contraste] ?: false,
            voz = p[K.voz] ?: true,
            la = p[K.la] ?: 440,
            automatico = p[K.automatico] ?: true,
            velocidade = p[K.velocidade] ?: 2,
        )
    }

    suspend fun salvar(a: Ajustes) {
        ctx.dataStore.edit { p ->
            p[K.fonte] = a.fonte
            p[K.claro] = a.claro
            p[K.contraste] = a.contraste
            p[K.voz] = a.voz
            p[K.la] = a.la
            p[K.automatico] = a.automatico
            p[K.velocidade] = a.velocidade
        }
    }
}

object Tamanhos {
    val cifraSp = listOf(18, 22, 26, 30)
    val nomes = listOf("Normal", "Grande", "Muito grande", "Enorme")
}
