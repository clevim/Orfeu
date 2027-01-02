package app.orfeu.data

import app.orfeu.music.Acordes
import app.orfeu.tuner.ligado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.io.IOException
import java.net.URI
import java.net.URLDecoder

/** Uma versão de cifra de uma música, num site. */
data class Versao(
    /** id da fonte: cifraclub, cifrascombr, ultimate, web */
    val fonte: String,
    val url: String,
    /** "Principal", "Simplificada", "Viola caipira", "Versão 2"... */
    val rotulo: String,
    /** detalhe curto: nota dos usuários, tom... */
    val detalhe: String = "",
    /**
     * Endereço adivinhado a partir do que a pessoa digitou ("música - cantor"), sem o site confirmar.
     * Não conta como site no desempate e some da busca quando o teste em segundo plano diz que não abre.
     */
    val palpite: Boolean = false,
)

/** Uma música achada na busca, com todas as versões encontradas nos sites. */
data class Achado(val titulo: String, val artista: String, val versoes: List<Versao>) {
    val chave: String get() = Fontes.chave(titulo, artista)
    val sites: List<String> get() = versoes.map { Fontes.nome(it.fonte) }.distinct()
    /** Sites que de fato acharam a música (os endereços adivinhados não contam). */
    val sitesReais: List<String> get() = versoes.filter { !it.palpite }.map { Fontes.nome(it.fonte) }.distinct()
    /** Só tem endereços adivinhados. */
    val soPalpite: Boolean get() = versoes.isNotEmpty() && versoes.all { it.palpite }
}

/**
 * Um momento da busca, para mostrar os resultados aos poucos: o que já chegou, quantos sites ainda
 * faltam responder e, no fim, se nenhum site respondeu por falta de internet.
 */
data class ParcialBusca(val achados: List<Achado>, val faltam: Int, val semInternet: Boolean = false) {
    val terminou: Boolean get() = faltam == 0
}

/** Um site de cifras. Cada um sabe buscar e ler a própria página; o Orfeu mostra tudo no motor dele. */
interface Fonte {
    val id: String
    val nome: String
    fun eDaqui(url: String): Boolean
    suspend fun buscar(q: String): List<Achado>
    fun lerPagina(html: String, url: String): CifraBaixada
    fun endereco(url: String): String = url
    /** false para a fonte que só monta o endereço, sem ir à internet na busca. */
    val usaRede: Boolean get() = true
}

object Fontes {
    /** Ordem de preferência quando a mesma música aparece em vários sites. */
    val lista: List<Fonte> = listOf(FonteCifraClub, FonteCifrasComBr, FonteUltimateGuitar)

    fun nome(id: String): String = when (id) {
        "cifraclub" -> "Cifra Club"
        "cifrascombr" -> "Cifras.com.br"
        "ultimate" -> "Ultimate Guitar"
        "texto" -> "Colada"
        "pdf" -> "PDF"
        FONTE_PDF_CIFRA -> "PDF"
        else -> lista.firstOrNull { it.id == id }?.nome ?: "Outro site"
    }

    fun paraUrl(url: String): Fonte? = lista.firstOrNull { it.eDaqui(url) }

    fun idDaUrl(url: String): String = paraUrl(url)?.id ?: "web"

    /** Chave para juntar a mesma música vinda de sites diferentes. */
    fun chave(titulo: String, artista: String): String {
        val t = Rede.slug(titulo.replace(Regex("\\(.*?\\)|\\[.*?]"), " "))
        return t + "|" + Rede.slug(artista)
    }

    /** Tempo máximo de cada site na busca. */
    private const val TEMPO_SITE = 15_000L

    /**
     * Procura em todos os sites ao mesmo tempo e junta as versões da mesma música. Devolve o resultado
     * final; para mostrar aos poucos, use [buscarAosPoucos]. Sem internet em todos os sites: IOException.
     */
    suspend fun buscar(consulta: String): List<Achado> {
        var ultimo = ParcialBusca(emptyList(), 0)
        buscarAosPoucos(consulta).collect { ultimo = it }
        if (ultimo.semInternet) throw IOException("sem internet")
        return ultimo.achados
    }

    /**
     * Procura em todos os sites ao mesmo tempo e manda o que já chegou a cada site que responde
     * (o site mais lento não segura a lista). Um site fora do ar não atrapalha os outros.
     * - A consulta vai sem acento e sem "cifra", "letra", "acordes", "como tocar" ([Texto.limparConsulta]).
     * - Os endereços adivinhados ([palpites]) entram só quando nenhum resultado real tem título parecido.
     * - Nada achado: tenta de novo sem a última palavra e com a troca m/n no fim ([Texto.novasTentativas]).
     * - Nenhum site respondeu por falta de internet: o último envio vem vazio com semInternet (mesmo havendo
     *   palpite: ele não abriria).
     */
    fun buscarAosPoucos(consulta: String, fontes: List<suspend (String) -> List<Achado>> = fontesDaBusca()): Flow<ParcialBusca> = channelFlow {
        val q = consulta.trim()
        if (q.isEmpty()) {
            send(ParcialBusca(emptyList(), 0))
            return@channelFlow
        }
        // Link colado: abre direto, de qualquer site conhecido (ou tenta ler como página de cifra).
        achaLink(q)?.let { url ->
            val f = paraUrl(url)
            val limpo = f?.endereco(url) ?: url
            send(ParcialBusca(listOf(Achado("Abrir este link", nome(f?.id ?: "web"), listOf(Versao(f?.id ?: "web", limpo, "Link colado")))), 0))
            return@channelFlow
        }
        val crua = Texto.tirarRuido(q)
        val consultas = listOf(Texto.limparConsulta(q)) + Texto.novasTentativas(Texto.limparConsulta(q))
        var semRede = false
        for ((volta, termo) in consultas.withIndex()) {
            // Enquanto houver outra grafia para tentar, a busca não acabou (a tela não mostra "não achei" no meio).
            val restam = consultas.size - 1 - volta
            val reais = java.util.Collections.synchronizedList(mutableListOf<Achado>())
            val falhasDeRede = java.util.concurrent.atomic.AtomicInteger(0)
            val faltam = java.util.concurrent.atomic.AtomicInteger(fontes.size)
            val trava = kotlinx.coroutines.sync.Mutex()
            suspend fun mandar() = trava.withLock {
                val copia = synchronized(reais) { reais.toList() }
                val f = faltam.get()
                send(ParcialBusca(juntar(comPalpites(copia, palpites(crua, copia.map { it.artista }))), if (f == 0 && copia.isEmpty() && restam > 0) 1 else f))
            }
            // Os palpites aparecem logo (não dependem da internet); somem se chegar resultado real parecido.
            if (palpites(crua, emptyList()).isNotEmpty()) mandar()
            // coroutineScope (e não supervisorScope): cada site já trata os próprios erros; o que escapar é defeito
            // nosso e precisa chegar a quem coleta (a tela mostra o aviso). No supervisorScope, sem tratador, ia
            // direto para a thread e fechava o app (foi assim que o erro do Texto fechava em toda busca).
            coroutineScope {
                fontes.forEach { f ->
                    launch {
                        try {
                            withTimeoutOrNull(TEMPO_SITE) { f(termo) }?.let { reais += it }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: IOException) {
                            falhasDeRede.incrementAndGet()
                        } catch (e: Exception) {
                            // o site mudou ou respondeu com erro: os outros seguem
                        }
                        faltam.decrementAndGet()
                        mandar()
                    }
                }
            }
            if (reais.isNotEmpty()) {
                val copia = synchronized(reais) { reais.toList() }
                guardarBusca(q, juntar(comPalpites(copia, palpites(crua, copia.map { it.artista }))))
                return@channelFlow
            }
            semRede = falhasDeRede.get() >= fontes.size
            // Sem internet não adianta tentar outras grafias.
            if (semRede) break
        }
        if (semRede) {
            send(ParcialBusca(emptyList(), 0, semInternet = true))
            return@channelFlow
        }
        // Nada real em nenhuma tentativa: ficam os palpites (o teste em segundo plano tira os que não abrem).
        val final = juntar(palpites(crua, emptyList()))
        // Guarda também o "nada achado": ao voltar para a aba, a tela mostra o aviso em vez de procurar tudo de novo.
        guardarBusca(q, final)
        send(ParcialBusca(final, 0))
    }.flowOn(Dispatchers.IO)

    /** Os sites que buscam pela internet (o Cifras.com.br só monta o endereço: entra como palpite) e a busca na web. */
    fun fontesDaBusca(): List<suspend (String) -> List<Achado>> = buildList {
        lista.filter { it.usaRede }.forEach { f -> add { t -> f.buscar(t) } }
        add { t -> BuscaNaWeb.buscar(t) }
    }

    /**
     * Endereços adivinhados (Cifra Club e Cifras.com.br) a partir de "música - cantor" ou "música do cantor".
     * O "do/da/de" só separa quando o que sobra parece nome de cantor: duas palavras ou mais com
     * maiúscula ("Chão de Giz do Zé Ramalho") ou parecido com o cantor de um resultado real
     * ([artistasReais]). Assim "trem das onze adoniram" não vira a música "trem" do cantor "onze adoniram".
     */
    fun palpites(q: String, artistasReais: List<String>): List<Achado> {
        val p = CifraClub.separar(q, artistasReais) ?: return emptyList()
        val (musica, artista) = p
        val sm = Rede.slug(musica)
        val sa = Rede.slug(artista)
        if (sm.isEmpty() || sa.isEmpty()) return emptyList()
        return listOf(
            Achado(
                musica, artista,
                listOf(
                    Versao(FonteCifraClub.id, "https://www.cifraclub.com.br/$sa/$sm/", "Principal", palpite = true),
                    Versao(FonteCifrasComBr.id, "https://www.cifras.com.br/cifra/$sa/$sm", "Principal", palpite = true),
                ),
            ),
        )
    }

    /** Junta os palpites aos resultados reais, descartando o palpite quando já há resultado real de título parecido. */
    fun comPalpites(reais: List<Achado>, palpites: List<Achado>): List<Achado> {
        val ficam = palpites.filter { p -> reais.none { r -> Texto.parecido(p.titulo, r.titulo) || Texto.parecido(r.titulo, p.titulo) } }
        return reais + ficam
    }

    /**
     * Ordem na tela: antes de fixar, a viva (as que abrem sobem); depois de fixar, quem já estava fica no lugar
     * (as que sumiram saem) e o que chegou depois entra no fim, na ordem viva.
     */
    fun ordemNaTela(viva: List<Achado>, fixa: List<String>?): List<Achado> {
        if (fixa == null) return viva
        val porChave = viva.associateBy { it.chave }
        val ja = fixa.mapNotNull { porChave[it] }
        val vistas = fixa.toHashSet()
        return ja + viva.filter { it.chave !in vistas }
    }

    /** Tira da lista os endereços adivinhados que o teste disse que não abrem (e a música que ficou sem versão). */
    fun semPalpitesFechados(a: List<Achado>, estado: Map<String, Boolean>): List<Achado> =
        a.mapNotNull { ach ->
            val v = ach.versoes.filterNot { it.palpite && estado[it.url] == false }
            if (v.isEmpty()) null else if (v.size == ach.versoes.size) ach else ach.copy(versoes = v)
        }

    /** Últimas buscas feitas: ao voltar da página da música, a lista de resultados aparece de novo sem buscar outra vez. */
    private val buscas = object : LinkedHashMap<String, List<Achado>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Achado>>?) = size > 6
    }

    fun guardarBusca(consulta: String, achados: List<Achado>) {
        val q = consulta.trim()
        if (q.isNotEmpty()) synchronized(buscas) { buscas[q] = achados }
    }

    fun buscaGuardada(consulta: String): List<Achado>? =
        consulta.trim().takeIf { it.isNotEmpty() }?.let { q -> synchronized(buscas) { buscas[q] } }

    private val RE_URL = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    private fun achaLink(q: String): String? {
        RE_URL.find(q)?.let { return it.value.trimEnd('.', ',', ')') }
        CifraClub.normalizarLink(q)?.let { return it }
        return null
    }

    /** Junta achados com a mesma música (mesmo título e cantor) e tira versões repetidas. */
    fun juntar(achados: List<Achado>): List<Achado> {
        val mapa = LinkedHashMap<String, Achado>()
        for (a in achados) {
            if (a.versoes.isEmpty()) continue
            // Sem cantor (vindo da busca na web): junta com a primeira de mesmo título.
            val k = if (a.artista.isBlank()) mapa.keys.firstOrNull { it.substringBefore('|') == a.chave.substringBefore('|') } ?: a.chave else a.chave
            val ja = mapa[k]
            mapa[k] = if (ja == null) a else ja.copy(
                artista = ja.artista.ifBlank { a.artista },
                versoes = (ja.versoes + a.versoes).distinctBy { limparUrl(it.url) },
            )
        }
        val ordem = lista.map { it.id } + "web"
        return mapa.values.map { a -> a.copy(versoes = a.versoes.sortedBy { v -> ordem.indexOf(v.fonte).let { if (it < 0) 99 else it } }) }
            // Músicas achadas em mais sites tendem a ser a certa: sobem, mantendo a ordem da busca no empate.
            // Endereço adivinhado não conta como site (e a música só de palpite fica depois das reais).
            .withIndex().sortedWith(
                compareByDescending<IndexedValue<Achado>> { it.value.sitesReais.size.coerceAtMost(2) }
                    .thenBy { if (it.value.soPalpite) 1 else 0 }.thenBy { it.index },
            )
            .map { it.value }
    }

    private fun limparUrl(u: String) = u.substringBefore('#').substringBefore('?').trimEnd('/').lowercase()
        .replace("://m.", "://www.").replace("http://", "https://")

    private val _acessivel = kotlinx.coroutines.flow.MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /**
     * Endereços já testados: true = a cifra abriu, false = o site não deixou ler (ou não tem cifra).
     * A busca e a página da música usam isso para pôr primeiro as versões que abrem.
     */
    val acessivel: kotlinx.coroutines.flow.StateFlow<Map<String, Boolean>> = _acessivel

    private val testes = kotlinx.coroutines.sync.Semaphore(3)

    /** Testa se a versão abre (baixando de verdade; o resultado fica guardado e a cifra também). */
    suspend fun verificar(url: String): Boolean {
        _acessivel.value[url]?.let { return it }
        val ok = testes.withPermit {
            _acessivel.value[url] ?: try {
                baixar(url, usarCopia = false)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                // sem internet não quer dizer que a versão é ruim: não marca
                return@withPermit null
            } catch (e: Throwable) {
                // Throwable, e não só Exception: o teste roda num launch solto da busca e da página da música;
                // um erro grave ao ler a página (como o ExceptionInInitializerError de uma regex que o Android
                // não aceita) escapava dali e fechava o app. Aqui só quer dizer "não abre".
                false
            }
        } ?: return true
        _acessivel.update { it + (url to ok) }
        return ok
    }

    /** Marca o resultado de um download feito fora do teste (ex.: a pessoa abriu a versão). */
    fun marcar(url: String, ok: Boolean) {
        _acessivel.update { it + (url to ok) }
    }

    /**
     * Ordena para cima o que abre: versões testadas que abriram primeiro, depois as ainda não testadas,
     * e por último as que o site não deixou ler. Dentro de cada grupo mantém a ordem original.
     */
    fun ordenarVersoes(v: List<Versao>, estado: Map<String, Boolean>): List<Versao> =
        v.withIndex().sortedWith(compareBy<IndexedValue<Versao>> { when (estado[it.value.url]) { true -> 0; null -> 1; false -> 2 } }.thenBy { it.index }).map { it.value }

    fun ordenarAchados(a: List<Achado>, estado: Map<String, Boolean>): List<Achado> =
        a.map { it.copy(versoes = ordenarVersoes(it.versoes, estado)) }.withIndex().sortedWith(
            compareBy<IndexedValue<Achado>> { iv ->
                val ach = iv.value
                when {
                    ach.versoes.any { estado[it.url] == true } -> 0
                    ach.versoes.all { estado[it.url] == false } -> 2
                    else -> 1
                }
            }.thenBy { it.index },
        ).map { it.value }

    /** Cifras baixadas há pouco (a página da música e a tela da cifra usam a mesma, sem baixar duas vezes). */
    private val guardadas = object : LinkedHashMap<String, CifraBaixada>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CifraBaixada>?) = size > 24
    }

    /**
     * A cifra desta versão, se já foi baixada há pouco (pela pessoa ou pelo teste em segundo plano); não baixa nada.
     * O painel de versões usa para mostrar "3 acordes · Tom G" das que já abriram.
     */
    fun jaBaixada(url: String): CifraBaixada? = synchronized(guardadas) { guardadas[url] }

    /**
     * Os grupos do painel de versões, na ordem em que a pessoa procura: para começar (simplificada), completas,
     * outros instrumentos e, por último, as que não abrem agora. Dentro de cada grupo fica a ordem de [ordenadas].
     * Grupos vazios não entram.
     */
    fun agruparVersoes(ordenadas: List<Versao>, estado: Map<String, Boolean>): List<Pair<String, List<Versao>>> {
        val instrumentos = app.orfeu.tuner.INSTRUMENTOS.map { it.id }.filter { it != "violao" }
        val naoAbrem = ordenadas.filter { estado[it.url] == false }
        val abrem = ordenadas.filter { estado[it.url] != false }
        val facil = abrem.filter { it.rotulo.contains("simplificada", ignoreCase = true) }
        val outrosInst = abrem.filter { v -> v !in facil && instrumentos.any { versaoDoInstrumento(v, it) } }
        val completas = abrem.filter { it !in facil && it !in outrosInst }
        return listOf(
            "Para começar" to facil, "Completas" to completas, "Outros instrumentos" to outrosInst, "Não abrem agora" to naoAbrem,
        ).filter { it.second.isNotEmpty() }
    }

    /**
     * Baixa e lê a cifra de qualquer site, sempre mostrada no motor do Orfeu. Cada cifra baixada fica
     * gravada no aparelho ([CopiasDeCifra]); sem internet, com [usarCopia], volta a cópia gravada com
     * copiaGuardada = true (a tela avisa). O teste de "abre ou não" passa usarCopia = false.
     */
    suspend fun baixar(url: String, usarCopia: Boolean = true): CifraBaixada = withContext(Dispatchers.IO) {
        synchronized(guardadas) { guardadas[url] }?.let { return@withContext it }
        val f = paraUrl(url)
        val endereco = enderecoParaBaixar(url)
        // Cifra Club: API do app primeiro, depois a página, depois o navegador oculto.
        val b = try {
            if (f === FonteCifraClub) {
                CifraClub.baixar(endereco)
            } else {
                val html = Rede.pagina(endereco)
                if (f != null) f.lerPagina(html, endereco) else Generica.lerPagina(html, endereco)
            }
        } catch (e: IOException) {
            if (usarCopia) CopiasDeCifra.ler(url)?.let { return@withContext it.copy(copiaGuardada = true) }
            throw e
        }
        synchronized(guardadas) { guardadas[url] = b }
        CopiasDeCifra.gravar(url, b)
        b
    }

    /** Aviso para a cifra que veio da cópia gravada no aparelho. */
    const val AVISO_COPIA = "Sem internet: mostrando a cópia guardada"

    /** "Simplificada (fácil)": o nome do site e a palavra que a pessoa procura. */
    fun rotuloVisivel(v: Versao): String =
        if (v.rotulo.contains("simplificada", ignoreCase = true)) "Simplificada (fácil)" else v.rotulo

    /** A versão é para o instrumento [id] ("viola", "cavaco" ou "ukulele")? Pelo nome ou pelo endereço. */
    fun versaoDoInstrumento(v: Versao, id: String): Boolean {
        val t = Texto.normalizar(v.rotulo + " " + v.url.substringAfterLast('/'))
        return when (id) {
            "cavaco" -> t.contains("cavaco") || t.contains("cavaquinho")
            // "violão" sem acento é "violao", que também contém "viola": tira antes de procurar
            "viola" -> t.replace("violao", " ").contains("viola")
            "ukulele" -> t.contains("ukulele")
            else -> false
        }
    }

    /**
     * As versões sem as de instrumento desligado (o cavaquinho, com [app.orfeu.tuner.CAVACO_LIGADO] false).
     * [manter] é a que a pessoa abriu: essa fica, mesmo sendo de cavaquinho (a tela precisa dela).
     */
    fun versoesVisiveis(versoes: List<Versao>, manter: String? = null): List<Versao> {
        val desligados = app.orfeu.tuner.INSTRUMENTOS.filter { !it.ligado && it.id != "violao" }.map { it.id }
        if (desligados.isEmpty()) return versoes
        return versoes.filter { v -> v.url == manter || desligados.none { versaoDoInstrumento(v, it) } }
    }

    /**
     * Versão da música para o instrumento escolhido (índice em INSTRUMENTOS: 1 viola, 2 cavaquinho, 3 ukulele),
     * que não esteja marcada como "não abre". Violão: null (a principal já é de violão).
     */
    fun versaoParaInstrumento(versoes: List<Versao>, instrumento: Int, estado: Map<String, Boolean>): Versao? {
        val ins = app.orfeu.tuner.INSTRUMENTOS.getOrNull(instrumento) ?: return null
        val id = ins.id
        if (id == "violao" || !ins.ligado) return null
        return versoes.filter { versaoDoInstrumento(it, id) && estado[it.url] != false }
            .sortedBy { if (estado[it.url] == true) 0 else 1 }.firstOrNull()
    }

    /** "Tem versão para cavaquinho" / "Tem versão para viola caipira" / "Tem versão para ukulele", ou null. Para a página da música. */
    fun avisoVersaoInstrumento(versoes: List<Versao>, instrumento: Int, estado: Map<String, Boolean>): String? {
        versaoParaInstrumento(versoes, instrumento, estado) ?: return null
        val nome = app.orfeu.tuner.INSTRUMENTOS[instrumento].nome.replaceFirstChar { it.lowercase() }
        return "Tem versão para $nome"
    }

    /**
     * Endereço que de fato é baixado: o limpo do site e sempre com https. Link "http://" (vindo da busca
     * na web) o Android recusa (só https é permitido), e o erro aparecia como "sem internet".
     */
    fun enderecoParaBaixar(url: String): String =
        (paraUrl(url)?.endereco(url) ?: url).replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")

    fun mensagemDeErro(e: Throwable): String = when (e) {
        is ErroCifra -> e.message ?: "Não consegui ler esta cifra."
        is ErroHttp -> if (e.codigo == 404 || e.codigo == 410) {
            "Esta versão não existe mais no site. Escolha outra versão da música."
        } else if (e.codigo == 403 || e.codigo == 429) {
            "O site não deixou abrir agora. Escolha outra versão ou tente daqui a pouco."
        } else {
            "O site não respondeu direito agora. Tente de novo daqui a pouco."
        }
        is IOException -> "Sem internet agora, ou o site não respondeu. Confira a internet e tente de novo."
        else -> "Não consegui ler esta cifra. O site pode ter mudado a página; escolha outra versão."
    }

    /**
     * Outras versões que a página da música aponta: links para o mesmo caminho da música
     * terminando em .html (Cifra Club: simplificada.html, viola-caipira.html...).
     */
    fun versoesDaPagina(doc: Document, base: String, fonte: String, atual: String): List<Versao> {
        val caminhoBase = runCatching { URI(base).path }.getOrNull()?.trimEnd('/') ?: return emptyList()
        if (caminhoBase.count { it == '/' } < 2) return emptyList()
        val host = runCatching { URI(base).host }.getOrNull() ?: return emptyList()
        val vistos = mutableSetOf(limparUrl(atual))
        val out = mutableListOf<Versao>()
        if (limparUrl(base) !in vistos) {
            out += Versao(fonte, base, "Principal")
            vistos += limparUrl(base)
        }
        for (a in doc.select("a[href]")) {
            val abs = a.absUrl("href").substringBefore('#').substringBefore('?')
            val u = runCatching { URI(abs) }.getOrNull() ?: continue
            if (u.host == null || !u.host.endsWith(host.removePrefix("www."))) continue
            val p = u.path ?: continue
            if (!p.startsWith("$caminhoBase/") || !p.endsWith(".html")) continue
            val nomeArq = p.substringAfterLast('/').removeSuffix(".html")
            if (Regex("imprimir|letra|video|print|traducao|playlist|download", RegexOption.IGNORE_CASE).containsMatchIn(nomeArq)) continue
            val chave = limparUrl(abs)
            if (!vistos.add(chave)) continue
            val texto = a.text().trim().takeIf { it.length in 3..40 && !it.contains("http") }
            out += Versao(fonte, abs, texto ?: rotuloDoArquivo(nomeArq))
            if (out.size >= 8) break
        }
        return out
    }

    fun rotuloDoArquivo(nome: String): String = when {
        nome.contains("simplificada") -> "Simplificada"
        nome.contains("viola") -> "Viola caipira"
        nome.contains("cavaco") || nome.contains("cavaquinho") -> "Cavaquinho"
        nome.contains("ukulele") -> "Ukulele"
        nome.contains("teclado") -> "Teclado"
        else -> nome.replace('-', ' ').replaceFirstChar { it.uppercase() }
    }

    /** Separa "Asa Branca - Luiz Gonzaga - Cifra Club" em título e artista, tirando o nome do site. */
    fun tituloEArtista(bruto: String): Pair<String, String> {
        val lixo = Regex("cifra club|cifras|cifra|chords|acordes|tabs?\\b|ultimate guitar|ultimate-guitar|e-chords|letras|para violão|para guitarra|by\\b", RegexOption.IGNORE_CASE)
        val partes = bruto.split(Regex("\\s+[-–—|]\\s+|\\s+\\|\\s+"))
            .map { it.replace(Regex("(?i)\\b(cifra|chords|acordes)\\b"), " ").replace(Regex("\\s+"), " ").trim(' ', ':', '-') }
            .filter { it.isNotBlank() && lixo.replace(it, "").isNotBlank() && !it.contains(".com") }
        val t = partes.getOrNull(0).orEmpty().replace(Regex("\\s+(?i)(chords|cifra)$"), "").trim()
        val a = partes.getOrNull(1).orEmpty().removePrefix("by ").trim()
        return t to a
    }

    /** Texto de um elemento mantendo as quebras de linha (<br>, blocos) e os espaços da cifra. */
    fun textoComQuebras(e: Element): String {
        val sb = StringBuilder()
        fun anda(n: org.jsoup.nodes.Node) {
            when (n) {
                is TextNode -> sb.append(n.wholeText)
                is Element -> {
                    val nome = n.normalName()
                    if (nome == "br") { sb.append('\n'); return }
                    if (nome == "script" || nome == "style" || nome == "button") return
                    val bloco = nome in setOf("p", "div", "li", "h1", "h2", "h3", "h4", "pre", "section", "tr")
                    if (bloco && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                    n.childNodes().forEach { anda(it) }
                    if (bloco && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                }
            }
        }
        anda(e)
        return sb.toString()
    }

    /** Quantas linhas de acordes um texto tem (para saber se é mesmo uma cifra). */
    fun linhasDeAcorde(texto: String): Int = texto.lines().count { it.isNotBlank() && Acordes.linhaDeAcordes(it) }
}

/** Cifra Club: a maior biblioteca brasileira. Busca e leitura já existentes, mais as versões da página. */
object FonteCifraClub : Fonte {
    override val id = "cifraclub"
    override val nome = "Cifra Club"
    override fun eDaqui(url: String) = Regex("cifraclub\\.com(\\.br)?(/|$)", RegexOption.IGNORE_CASE).containsMatchIn(url)
    override fun endereco(url: String) = CifraClub.normalizarLink(url) ?: url
    override suspend fun buscar(q: String): List<Achado> = CifraClub.buscar(q).map { r ->
        Achado(r.titulo, r.artista, listOf(Versao(id, r.url, "Principal"), Versao(id, r.url + "simplificada.html", "Simplificada")))
    }
    override fun lerPagina(html: String, url: String) = CifraClub.lerPagina(html, url)
}

/** Cifras.com.br: endereço no formato /cifra/artista/musica. */
object FonteCifrasComBr : Fonte {
    override val id = "cifrascombr"
    override val nome = "Cifras.com.br"
    private const val SITE = "https://www.cifras.com.br"
    override fun eDaqui(url: String) = url.contains("cifras.com.br", ignoreCase = true)
    override val usaRede: Boolean get() = false

    override suspend fun buscar(q: String): List<Achado> {
        // O site não tem busca aberta conhecida: monta o endereço a partir de "música - cantor".
        // A busca na web completa com o resto.
        return CifraClub.palpites(q).map { p ->
            val partes = p.url.removePrefix("https://www.cifraclub.com.br/").trim('/').split('/')
            Achado(p.titulo, p.artista, listOf(Versao(id, "$SITE/cifra/${partes[0]}/${partes[1]}", "Principal")))
        }
    }

    override fun lerPagina(html: String, url: String): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val bloco = doc.selectFirst("pre") ?: doc.selectFirst("#cifra, .cifra, [class*=cifra]")
        val base = Generica.lerPagina(html, url, preferido = bloco)
        val comp = Regex("Composição de \\(?([^)\\n]+)\\)?").find(doc.text())?.groupValues?.get(1)?.trim().orEmpty()
        val partes = runCatching { URI(url).path.trim('/').split('/') }.getOrDefault(emptyList())
        val versoes = if (partes.size >= 3) {
            val (a, m) = partes[1] to partes[2]
            listOf("cifra" to "Violão", "cifra-viola" to "Viola caipira", "cifra-cavaco" to "Cavaquinho", "cifra-simplificada" to "Simplificada")
                .filter { it.first != partes[0] }
                .filter { (pre, _) -> doc.select("a[href]").any { el -> el.attr("href").contains("/$pre/$a/$m") } }
                .map { (pre, nome) -> Versao(id, "$SITE/$pre/$a/$m", nome) }
        } else emptyList()
        return base.copy(fonte = id, versoes = versoes, composicao = comp)
    }
}

/** Ultimate Guitar: a maior biblioteca do mundo, com várias versões e notas dos usuários. */
object FonteUltimateGuitar : Fonte {
    override val id = "ultimate"
    override val nome = "Ultimate Guitar"
    override fun eDaqui(url: String) = url.contains("ultimate-guitar.com", ignoreCase = true)

    /** Os dados da página vêm num JSON dentro de <div class="js-store" data-content="...">. */
    fun dados(html: String): JSONObject? {
        val doc = Jsoup.parse(html)
        val bruto = doc.selectFirst(".js-store")?.attr("data-content")?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { JSONObject(bruto) }.getOrNull()
    }

    override suspend fun buscar(q: String): List<Achado> = withContext(Dispatchers.IO) {
        val html = Rede.pagina("https://www.ultimate-guitar.com/search.php?search_type=title&value=${Rede.cod(q)}")
        lerBusca(html)
    }

    fun lerBusca(html: String): List<Achado> {
        val d = dados(html) ?: return emptyList()
        val res: JSONArray = d.optJSONObject("store")?.optJSONObject("page")?.optJSONObject("data")?.optJSONArray("results")
            ?: return emptyList()
        val out = mutableListOf<Achado>()
        for (i in 0 until res.length()) {
            val o = res.optJSONObject(i) ?: continue
            val tipo = o.campoTexto("type")
            if (!tipo.equals("Chords", true)) continue
            val url = o.campoTexto("tab_url")
            if (url.isEmpty()) continue
            val versao = o.optInt("version", 1)
            val nota = o.optDouble("rating", 0.0)
            val votos = o.optInt("votes", 0)
            val detalhe = buildList {
                if (nota > 0) add("★ " + String.format(java.util.Locale("pt", "BR"), "%.1f", nota))
                if (votos > 0) add("$votos votos")
                o.campoTexto("tonality_name").takeIf { it.isNotBlank() }?.let { add("tom $it") }
            }.joinToString(" · ")
            out += Achado(
                o.campoTexto("song_name").trim(), o.campoTexto("artist_name").trim(),
                listOf(Versao(id, url, if (versao <= 1) "Versão 1" else "Versão $versao", detalhe)),
            )
            if (out.size >= 25) break
        }
        return out
    }

    override fun lerPagina(html: String, url: String): CifraBaixada {
        val d = dados(html)?.optJSONObject("store")?.optJSONObject("page")?.optJSONObject("data")
            ?: throw ErroCifra("O Ultimate Guitar não mostrou a cifra agora. Escolha outra versão.")
        val tab = d.optJSONObject("tab")
        val vista = d.optJSONObject("tab_view")
        val bruto = vista?.optJSONObject("wiki_tab")?.campoTexto("content").orEmpty()
        if (bruto.isBlank()) throw ErroCifra("Esta versão do Ultimate Guitar não tem a cifra escrita. Escolha outra.")
        val texto = converter(bruto)
        val capo = vista?.optJSONObject("meta")?.optInt("capo", 0) ?: 0
        val tom = tab?.campoTexto("tonality_name").orEmpty().ifBlank { vista?.optJSONObject("meta")?.campoTexto("tonality").orEmpty() }
        val corpo = CifraClub.limparTexto(texto)
        val final = if (capo > 0) "Capotraste na ${capo}ª casa\n\n$corpo" else corpo
        return CifraBaixada(
            tab?.campoTexto("song_name").orEmpty().ifBlank { "Cifra" }, tab?.campoTexto("artist_name").orEmpty(),
            tom, final, url, id,
        )
    }

    /** "[ch]C[/ch]" vira "C"; tira [tab], [Verse] fica como título de parte. */
    fun converter(bruto: String): String = bruto
        .replace("\r\n", "\n")
        .replace(Regex("\\[/?tab]"), "")
        .replace(Regex("\\[ch](.*?)\\[/ch]"), "$1")
}

/** Leitor genérico: acha a cifra em qualquer página (o maior bloco com linhas de acordes). */
object Generica {
    fun lerPagina(html: String, url: String, preferido: Element? = null): CifraBaixada {
        val doc = Jsoup.parse(html, url)
        val candidatos = buildList {
            preferido?.let { add(it) }
            addAll(doc.select("pre"))
            addAll(doc.select("[class*=cifra], [id*=cifra], [class*=chord], [id*=chord], [class*=tab-content], article"))
        }.distinct()
        var melhor: String? = null
        var nota = 0
        for (c in candidatos) {
            val t = CifraClub.limparTexto(if (c.normalName() == "pre") c.wholeText() else Fontes.textoComQuebras(c))
            if (t.length > 20_000) continue
            val n = Fontes.linhasDeAcorde(t)
            if (n > nota) { nota = n; melhor = t }
        }
        if (melhor == null || nota < 2) throw ErroCifra("Esta página não tem uma cifra que eu consiga ler. Escolha outra versão.")
        val og = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
        val (t, a) = Fontes.tituloEArtista(og.ifBlank { doc.title() })
        val titulo = doc.selectFirst("h1")?.text()?.trim()?.takeIf { it.isNotEmpty() && it.length < 80 } ?: t.ifBlank { "Cifra" }
        val artista = doc.selectFirst("h2 a, h2")?.text()?.trim()?.takeIf { it.isNotEmpty() && it.length < 60 } ?: a
        val tom = Regex("(?i)\\btom:?\\s*([A-G][#b]?m?)\\b").find(doc.text())?.groupValues?.get(1).orEmpty()
        return CifraBaixada(titulo, artista, tom, melhor, url, Fontes.idDaUrl(url))
    }
}

/**
 * Busca de cifras na web (DuckDuckGo, com o Bing como reserva): acha versões em sites que não têm busca aberta.
 * Só ficam os sites de cifra conhecidos, para não trazer página qualquer.
 */
object BuscaNaWeb {
    private val SITES = listOf("cifraclub.com.br", "cifraclub.com", "cifras.com.br", "ultimate-guitar.com", "e-chords.com", "cifrasonline.com.br")

    suspend fun buscar(q: String): List<Achado> = withContext(Dispatchers.IO) {
        val termo = "cifra $q"
        // Os dois buscadores sem internet: avisa (antes virava "nada encontrado" e nunca "sem internet").
        var semRede = 0
        suspend fun tentar(f: suspend () -> List<Pair<String, String>>): List<Pair<String, String>> = try {
            f()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            semRede++
            emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        val links = tentar { duck(termo) }.ifEmpty { tentar { bing(termo) } }
        if (links.isEmpty() && semRede == 2) throw IOException("sem internet")
        links.mapNotNull { (url, titulo) -> paraAchado(url, titulo) }.take(12)
    }

    private suspend fun pedir(url: String): String = Rede.executar(
        Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36")
            .header("Accept-Language", "pt-BR,pt;q=0.9")
            .build(),
    )

    suspend fun duck(q: String): List<Pair<String, String>> = lerDuck(pedir("https://html.duckduckgo.com/html/?q=${Rede.cod(q)}&kl=br-pt"))

    fun lerDuck(html: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(html, "https://html.duckduckgo.com/")
        return doc.select("a.result__a").mapNotNull { a ->
            val href = a.attr("href")
            val real = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") }
                ?: href.takeIf { it.startsWith("http") } ?: return@mapNotNull null
            real to a.text()
        }
    }

    suspend fun bing(q: String): List<Pair<String, String>> {
        val doc = Jsoup.parse(pedir("https://www.bing.com/search?q=${Rede.cod(q)}&setlang=pt-br&cc=BR"), "https://www.bing.com/")
        return doc.select("li.b_algo h2 a[href]").map { it.absUrl("href") to it.text() }
    }

    fun paraAchado(url: String, tituloPagina: String): Achado? {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return null
        if (SITES.none { host.endsWith(it) }) return null
        val caminho = runCatching { URI(url).path }.getOrNull().orEmpty().trim('/')
        // Só página de música (tem pelo menos artista/música no caminho).
        if (caminho.count { it == '/' } < 1) return null
        if (Regex("letra|imprimir|video|artist|playlist|search|busca").containsMatchIn(caminho.substringAfterLast('/'))) return null
        val f = Fontes.paraUrl(url)
        val fid = f?.id ?: "web"
        val (t, a) = Fontes.tituloEArtista(tituloPagina)
        if (t.isBlank()) return null
        val rot = when {
            caminho.endsWith(".html") -> Fontes.rotuloDoArquivo(caminho.substringAfterLast('/').removeSuffix(".html"))
            fid == "web" -> host.removePrefix("www.")
            else -> "Principal"
        }
        return Achado(t, a, listOf(Versao(fid, f?.endereco(url) ?: url, rot)))
    }
}
