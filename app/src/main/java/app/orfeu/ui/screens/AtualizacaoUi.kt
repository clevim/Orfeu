package app.orfeu.ui.screens

import app.orfeu.ui.components.PecaTexto
import app.orfeu.ui.components.ReservaDeTexto
import app.orfeu.ui.components.numerosFixos

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orfeu.data.Ajustes
import app.orfeu.data.Atualizacao
import app.orfeu.data.Atualizador
import app.orfeu.data.Canal
import app.orfeu.data.EstadoAtualizacao
import app.orfeu.data.Lancamento
import app.orfeu.ui.components.ALVO_MIN
import app.orfeu.ui.components.BotaoCartao
import app.orfeu.ui.components.BotaoOuro
import app.orfeu.ui.components.CaixaAviso
import app.orfeu.ui.components.Cota
import app.orfeu.ui.components.Icones
import app.orfeu.ui.components.LinhaInterruptor
import app.orfeu.ui.components.letraGrande
import app.orfeu.ui.components.spAte
import app.orfeu.ui.components.tamanhoIcone
import app.orfeu.ui.components.zeroLimpo
import app.orfeu.ui.theme.BORDA
import app.orfeu.ui.theme.LocalCores
import app.orfeu.ui.theme.RAIO_CARTAO
import app.orfeu.ui.theme.Tipo

// =============================================================================================
// Atualização pelo GitHub na tela: a seção dos Ajustes e o aviso do Início.
// Os dois mostram o mesmo estado (Atualizador.estado) com os mesmos botões grandes.
// =============================================================================================

private typealias Mudar = ((Ajustes) -> Ajustes) -> Unit

/** Abre um endereço no navegador; sem navegador, avisa em vez de fechar o app. */
internal fun abrirNoNavegador(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(ctx, "Não há navegador para abrir a página.", Toast.LENGTH_LONG).show()
    } catch (e: RuntimeException) {
        Toast.makeText(ctx, "Não deu para abrir a página.", Toast.LENGTH_LONG).show()
    }
}

/** "1.0.1" ou "de teste 8e60d53", com "versão" na frente. */
private fun versaoDe(l: Lancamento) = "versão ${l.nomeCurto}"

/** Barra do download: trilho de filete e o avanço em bronze; o leitor de tela lê a porcentagem. */
@Composable
private fun BarraDownload(e: EstadoAtualizacao.Baixando) {
    val c = LocalCores.current
    val p = if (e.porcento >= 0) e.porcento / 100f else 0f
    Box(
        Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.fundo).border(BORDA, c.filete, RoundedCornerShape(5.dp))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(p, 0f..1f) },
    ) {
        if (p > 0f) Box(Modifier.fillMaxWidth(p).height(10.dp).background(c.bronze))
    }
}

private fun mb(bytes: Long): String = "%.1f MB".format(bytes / 1_048_576.0).replace('.', ',')

/** Frase curta do estado (lida em voz alta quando muda). */
private fun frase(e: EstadoAtualizacao, inicio: Boolean): String = when (e) {
    is EstadoAtualizacao.Parado -> "Veja se já saiu uma versão nova do Orfeu."
    is EstadoAtualizacao.Procurando -> "Procurando versão nova…"
    is EstadoAtualizacao.EmDia -> "Você já tem a última versão."
    is EstadoAtualizacao.Nova -> if (inicio) "Já saiu a ${versaoDe(e.l)}. Atualizar agora?" else "Tem ${versaoDe(e.l)} do Orfeu."
    is EstadoAtualizacao.Baixando -> if (e.porcento >= 0) "Baixando a ${versaoDe(e.l)}: ${e.porcento}%" else "Baixando a ${versaoDe(e.l)}: ${mb(e.feito)}"
    is EstadoAtualizacao.Pronta -> if (inicio) "A ${versaoDe(e.l)} já está baixada. Instalar agora?" else "A ${versaoDe(e.l)} está baixada e pronta para instalar."
    is EstadoAtualizacao.PedirPermissao -> "Falta uma permissão para instalar a ${versaoDe(e.l)}."
    is EstadoAtualizacao.Confirmar -> "Confirme a instalação na janela do Android."
    is EstadoAtualizacao.OutraAssinatura -> "A ${versaoDe(e.l)} não instala por cima desta."
    is EstadoAtualizacao.Erro -> "A atualização não deu certo."
}

/**
 * As frases que a linha do estado pode mostrar a seguir, para reservar a altura da maior: ao tocar em "Buscar atualização" a frase encolhia de duas linhas para uma
 * e o botão subia debaixo do dedo; baixando, "9%" → "10%" às vezes quebrava a linha e o botão Parar pulava.
 */
private fun frasesDoCaminho(e: EstadoAtualizacao, inicio: Boolean): List<Pair<String, Boolean>> {
    val x = e.lancamento ?: Lancamento("", "88.88.88", "", "", "", null, false, false, "")
    // Só os estados que trocam entre si com a pessoa olhando: buscar → procurando → em dia (o toque no botão) e
    // a porcentagem do download. Os outros já trazem botões novos (a tela muda de qualquer jeito) e reservar a
    // frase mais comprida de todos deixaria um buraco no "Buscar atualização".
    val grupo = when (e) {
        is EstadoAtualizacao.Parado, is EstadoAtualizacao.Procurando, is EstadoAtualizacao.EmDia ->
            listOf(EstadoAtualizacao.Parado, EstadoAtualizacao.Procurando, EstadoAtualizacao.EmDia(x))
        is EstadoAtualizacao.Baixando -> listOf(EstadoAtualizacao.Baixando(x, 100, 100), EstadoAtualizacao.Baixando(x, 888L * 1_048_576, 0))
        else -> listOf(e)
    }
    return grupo.flatMap { e ->
        val f = frase(e, inicio)
        // o zero sai noutra fonte, um pouco mais alta ("versão 1.0.3", "100%")
        listOf(f to (e !is EstadoAtualizacao.Parado), f.map { if (it.isDigit()) '0' else it }.joinToString("") to (e !is EstadoAtualizacao.Parado))
    }
}

/** Os rótulos do botão de buscar (parado, procurando, em dia): todos com a altura do maior. */
private val ROTULOS_BUSCA = listOf("Buscar atualização", "Procurando…", "Buscar de novo")

/**
 * O estado com a explicação e o botão principal. [inicio]: no aviso do Início (pergunta "Atualizar agora?"
 * e põe o "Depois" ao lado). [depois] só aparece no Início.
 */
@Composable
private fun PainelEstado(e: EstadoAtualizacao, inicio: Boolean, mudar: Mudar?, depois: (() -> Unit)?) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Frase do estado: o leitor de tela avisa quando muda (procurando → achou → baixando).
        val forte = e !is EstadoAtualizacao.Parado
        val estForte = Tipo.corpoForte.numerosFixos()
        val estCorpo = Tipo.corpo.numerosFixos()
        val estados = remember(e, inicio, estForte, estCorpo) {
            frasesDoCaminho(e, inicio).map { (t, f) -> listOf(PecaTexto(t, if (f) estForte else estCorpo)) }
        }
        // A linha inteira (ícone e frase) reserva a altura da maior frase medida sempre com o lugar do ícone (o do
        // "Procurando" ou o ✓): a frase de agora não ganha nem perde linha ao trocar de estado.
        ReservaDeTexto(estados, Modifier.fillMaxWidth(), descontar = tamanhoIcone(24.dp) + 10.dp, alinhar = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                when (e) {
                    is EstadoAtualizacao.Procurando -> {
                        CircularProgressIndicator(Modifier.size(tamanhoIcone(22.dp)), color = c.bronze, strokeWidth = 2.5.dp, trackColor = c.filete)
                        Spacer(Modifier.width(10.dp))
                    }
                    is EstadoAtualizacao.EmDia -> {
                        Icon(Icones.Check, contentDescription = null, tint = c.verde, modifier = Modifier.size(tamanhoIcone(24.dp)))
                        Spacer(Modifier.width(8.dp))
                    }
                    else -> Unit
                }
                Text(zeroLimpo(frase(e, inicio)), style = if (forte) estForte else estCorpo, color = c.texto, modifier = Modifier.weight(1f))
            }
        }
        when (e) {
            // "Buscar atualização" vira "Procurando…" na hora do toque: os dois com a altura do maior rótulo (com a
            // letra grande o primeiro tem duas linhas, e o botão encolhia debaixo do dedo)
            is EstadoAtualizacao.Parado -> BotaoOuro("Buscar atualização", Modifier.fillMaxWidth(), icone = Icones.Lupa, reservar = ROTULOS_BUSCA) { Atualizador.procurar(ctx, mudar) }
            is EstadoAtualizacao.Procurando -> BotaoOuro("Procurando…", Modifier.fillMaxWidth(), habilitado = false, icone = Icones.Lupa, reservar = ROTULOS_BUSCA) {}
            is EstadoAtualizacao.EmDia -> {
                if (e.aviso.isNotEmpty()) Text(zeroLimpo(e.aviso), style = Tipo.apoio, color = c.apoio)
                BotaoCartao("Buscar de novo", Modifier.fillMaxWidth(), icone = Icones.Lupa, reservar = ROTULOS_BUSCA) { Atualizador.procurar(ctx, mudar) }
            }
            is EstadoAtualizacao.Nova -> {
                // Prévia curta das novidades (o texto inteiro fica em "Ver novidades"); no Início, some com a letra grande.
                val previa = remember(e.l.notas) { Atualizacao.previaNotas(e.l.notas) }
                if (previa.isNotEmpty() && !(inicio && letraGrande())) {
                    Text(zeroLimpo(previa), style = Tipo.apoio, color = c.apoio, maxLines = if (inicio) 2 else 4, overflow = TextOverflow.Ellipsis)
                }
                Botoes(if (inicio) "Atualizar" else "Baixar e instalar", Icones.Baixar, depois) { Atualizador.atualizar(ctx, doInicio = inicio) }
            }
            is EstadoAtualizacao.Baixando -> {
                BarraDownload(e)
                if (!inicio) Text("Pode usar o app enquanto baixa.", style = Tipo.apoio, color = c.apoio)
                BotaoCartao("Parar o download", Modifier.fillMaxWidth()) { Atualizador.parar() }
            }
            is EstadoAtualizacao.Pronta -> {
                Text(
                    if (inicio) "O Android vai pedir a sua confirmação." else "O Android vai pedir a sua confirmação. O Orfeu fecha para atualizar; depois é só abrir de novo.",
                    style = Tipo.apoio, color = c.apoio,
                )
                Botoes("Instalar agora", Icones.Baixar, depois) { Atualizador.atualizar(ctx, doInicio = inicio) }
            }
            is EstadoAtualizacao.PedirPermissao -> {
                Text(
                    "O Android só deixa o Orfeu instalar a versão nova com a sua permissão. Toque no botão, ligue \"Permitir desta fonte\" e volte para o Orfeu.",
                    style = Tipo.apoio, color = c.apoio,
                )
                Botoes("Abrir a permissão", null, depois) {
                    if (!Atualizador.abrirPermissao(ctx)) Toast.makeText(ctx, "Não deu para abrir a tela de permissão do Android.", Toast.LENGTH_LONG).show()
                }
            }
            is EstadoAtualizacao.Confirmar -> {
                Text("Na janela do Android, toque em \"Atualizar\" (ou \"Instalar\"). Se ela não apareceu, toque no botão.", style = Tipo.apoio, color = c.apoio)
                BotaoOuro("Confirmar a instalação", Modifier.fillMaxWidth()) { Atualizador.atualizar(ctx, doInicio = inicio) }
            }
            is EstadoAtualizacao.OutraAssinatura -> {
                CaixaAviso(
                    "Esta versão foi assinada de outro jeito; para instalar, desinstale o Orfeu e instale o novo pelo link. " +
                        "Atenção: desinstalar apaga as músicas salvas no Orfeu.",
                    iconePequeno = true,
                ) {
                    BotaoOuro("Abrir a página da versão", Modifier.fillMaxWidth()) { abrirNoNavegador(ctx, e.l.pagina) }
                }
                if (depois != null) BotaoCartao("Depois", Modifier.fillMaxWidth(), onClick = depois)
            }
            is EstadoAtualizacao.Erro -> {
                CaixaAviso(e.motivo, iconePequeno = true) {
                    if (e.podeTentar) {
                        BotaoOuro("Tentar de novo", Modifier.fillMaxWidth(), icone = Icones.Recomecar) {
                            if (e.l != null) Atualizador.atualizar(ctx, doInicio = inicio) else Atualizador.procurar(ctx, mudar)
                        }
                    }
                }
                if (depois != null) BotaoCartao("Depois", Modifier.fillMaxWidth(), onClick = depois)
            }
        }
    }
}

/** Botão principal (ouro) e, no Início, o "Depois" ao lado (um embaixo do outro com a letra grande). */
@Composable
private fun Botoes(texto: String, icone: androidx.compose.ui.graphics.vector.ImageVector?, depois: (() -> Unit)?, acao: () -> Unit) {
    if (depois == null) {
        BotaoOuro(texto, Modifier.fillMaxWidth(), icone = icone, onClick = acao)
    } else {
        ParDeBotoes(
            { BotaoOuro(texto, it, icone = icone, onClick = acao) },
            { BotaoCartao("Depois", it, onClick = depois) },
            pesos = 1.6f to 1f, rotulos = texto to "Depois",
        )
    }
}

/**
 * Aviso do Início: só quando a procura automática achou versão nova (ou a pessoa tocou "Atualizar" aqui)
 * e ela não tocou "Depois" nesta versão nos últimos 3 dias. Nada de aviso para "já tem a última" ou sem internet.
 */
@Composable
fun AvisoAtualizacao(a: Ajustes?, mudar: Mudar?, modifier: Modifier = Modifier) {
    val e by Atualizador.estado.collectAsState()
    val doInicio by Atualizador.doInicio.collectAsState()
    val l = e.lancamento ?: return
    if (!doInicio || a == null) return
    if (e is EstadoAtualizacao.EmDia || e is EstadoAtualizacao.Procurando || e is EstadoAtualizacao.Parado) return
    val agora = remember(e, a.adiadaEm) { System.currentTimeMillis() }
    // Baixando ou instalando: o aviso fica (a pessoa tocou em "Atualizar"); o "Depois" só esconde os outros.
    val emCurso = e is EstadoAtualizacao.Baixando || e is EstadoAtualizacao.Confirmar
    if (!emCurso && !Atualizacao.deveAvisar(l.chave, a.adiadaChave, a.adiadaEm, agora)) return
    val c = LocalCores.current
    val forma = RoundedCornerShape(RAIO_CARTAO)
    Column(
        modifier.fillMaxWidth().clip(forma).background(c.sup).border(BORDA, c.bronze, forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { heading() }) {
            Icon(Icones.Baixar, contentDescription = null, tint = c.bronze, modifier = Modifier.size(tamanhoIcone(26.dp).coerceAtMost(36.dp)))
            Spacer(Modifier.width(10.dp))
            // Título curto e com teto de tamanho: com a letra no dobro, "Versão nova do Orfeu" ocupava três linhas.
            val titulo = when {
                Atualizador.canal == Canal.TESTE -> "APK de teste novo"
                letraGrande() -> "Versão nova"
                else -> "Versão nova do Orfeu"
            }
            Text(titulo, style = Tipo.corpoForte, fontSize = spAte(19f, 1.4f), lineHeight = spAte(25f, 1.4f), color = c.bronze)
        }
        val depois: (() -> Unit)? = if (mudar != null && !emCurso) ({ Atualizador.adiar(mudar, l) }) else null
        PainelEstado(e, inicio = true, mudar = mudar, depois = depois)
    }
}

/**
 * Seção "Atualização" dos Ajustes: versão instalada, o botão "Buscar atualização" com todos os estados,
 * a chave "Atualizar sozinho", as novidades e a página de versões no GitHub.
 */
@Composable
fun SecaoAtualizacao(a: Ajustes, mudar: Mudar) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val e by Atualizador.estado.collectAsState()
    var verNovidades by rememberSaveable { mutableStateOf(false) }
    val teste = Atualizador.canal == Canal.TESTE
    val impressao = remember { Atualizador.impressaoInstalada(ctx) }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Cota("Atualização")
        val versao = Atualizador.versaoInstalada
        val commit = Atualizador.commitInstalado.take(7)
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(if (teste) "Versão de teste $versao" else "Versão $versao", style = Tipo.corpoForte, color = c.texto)
            val info = listOfNotNull(
                commit.takeIf { it.isNotEmpty() }?.let { "Commit $it" },
                impressao.takeIf { it.isNotEmpty() }?.let { "Assinatura ${Atualizacao.impressaoCurta(it)}" },
            )
            if (info.isNotEmpty()) {
                Text(info.joinToString("\n"), style = Tipo.apoio, fontSize = 15.sp, lineHeight = 20.sp, color = c.apoio)
            }
            if (teste) Text("Este é o app de teste: ele procura o APK de teste mais novo, não a versão publicada.", style = Tipo.apoio, color = c.apoio)
        }
        PainelEstado(e, inicio = false, mudar = mudar, depois = null)
        LinhaInterruptor(
            "Atualizar sozinho", a.atualizarSozinho,
            "Procura uma vez por dia e, no Wi-Fi, já baixa a versão nova. Antes de instalar, o Android sempre pede a sua confirmação.",
        ) { v -> mudar { it.copy(atualizarSozinho = v) } }
        BotaoCartao("Ver novidades", Modifier.fillMaxWidth()) {
            if (e.lancamento == null && e !is EstadoAtualizacao.Procurando) Atualizador.procurar(ctx, mudar)
            verNovidades = true
        }
        BotaoCartao("Abrir a página de versões", Modifier.fillMaxWidth(), descricao = "Abrir a página de versões do Orfeu no navegador") {
            abrirNoNavegador(ctx, e.lancamento?.pagina ?: Atualizacao.PAGINA_VERSOES)
        }
    }
    if (verNovidades) DialogoNovidades(e) { verNovidades = false }
}

/** Novidades da versão publicada, em texto simples (o corpo da Release no GitHub). */
@Composable
private fun DialogoNovidades(e: EstadoAtualizacao, fechar: () -> Unit) {
    val c = LocalCores.current
    val ctx = LocalContext.current
    val l = e.lancamento
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text(if (l != null) "Novidades da ${versaoDe(l)}" else "Novidades", style = Tipo.tituloLinha) },
        text = {
            val texto = when {
                l != null && l.notas.isNotEmpty() -> l.notas
                l != null -> "Esta versão não trouxe a lista de novidades. A página da versão pode ter mais detalhes."
                e is EstadoAtualizacao.Procurando -> "Procurando…"
                e is EstadoAtualizacao.Erro -> e.motivo
                else -> "Ainda não deu para ver as novidades. Toque em \"Buscar atualização\" e tente de novo."
            }
            Text(zeroLimpo(texto), fontSize = 18.sp, lineHeight = 25.sp, modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()))
        },
        confirmButton = {
            TextButton(onClick = fechar, modifier = Modifier.heightIn(min = ALVO_MIN)) {
                Text("Fechar", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto)
            }
        },
        dismissButton = if (l == null) null else ({
            TextButton(onClick = { abrirNoNavegador(ctx, l.pagina) }, modifier = Modifier.heightIn(min = ALVO_MIN)) {
                Text("Abrir a página", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.bronze)
            }
        }),
        containerColor = c.barra, titleContentColor = c.texto, textContentColor = c.texto,
        shape = RoundedCornerShape(RAIO_CARTAO),
    )
}
