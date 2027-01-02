package app.orfeu.data

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorN
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor
import com.tom_roush.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.Writer
import kotlin.coroutines.coroutineContext

/**
 * Lê o texto (com a posição de cada letra) de um PDF guardado no celular, pela PdfBox-Android (Apache 2.0,
 * sem internet), e entrega ao [PdfCifra], que acha as músicas. A PdfBox só é usada aqui.
 */
object LeitorCifrasPdf {
    /** PDF maior que isso não é lido (não vale o tempo nem a memória num celular simples). */
    const val MAX_PAGINAS = 600

    /**
     * Lê o PDF de [uri] (content:// ou file://). [progresso] recebe (página lida, total). Roda em
     * Dispatchers.IO e para entre uma página e outra se a tela fechar (cancelamento). PDF com senha, danificado
     * ou grande demais lança IOException.
     */
    suspend fun ler(ctx: Context, uri: String, progresso: (Int, Int) -> Unit = { _, _ -> }): LeituraPdf = withContext(Dispatchers.IO) {
        if (!PDFBoxResourceLoader.isReady()) PDFBoxResourceLoader.init(ctx.applicationContext)
        val entrada = ctx.contentResolver.openInputStream(Uri.parse(uri)) ?: throw IOException("sem arquivo")
        // Arquivo temporário em vez de memória: um PDF de 100 páginas não precisa caber inteiro na memória.
        val doc = entrada.use { PDDocument.load(it, MemoryUsageSetting.setupTempFileOnly()) }
        doc.use { d ->
            val total = d.numberOfPages
            if (total > MAX_PAGINAS) throw IOException("PDF grande demais")
            val coletor = ColetorPdf()
            val extrator = Extrator(coletor)
            val nada = object : Writer() {
                override fun write(cbuf: CharArray, off: Int, len: Int) = Unit
                override fun flush() = Unit
                override fun close() = Unit
            }
            for (p in 1..total) {
                coroutineContext.ensureActive()
                extrator.startPage = p
                extrator.endPage = p
                extrator.writeText(d, nada)
                progresso(p, total)
            }
            PdfCifra.ler(coletor.documento())
        }
    }

    /** Entrega cada letra ao [ColetorPdf], com fonte, tamanho e cor. Não monta texto nenhum. */
    private class Extrator(private val coletor: ColetorPdf) : PDFTextStripper() {
        init {
            // Sem estes a PdfBox não acompanha a cor do texto (os acordes vêm em outra cor em muitos PDFs).
            addOperator(SetNonStrokingColorSpace())
            addOperator(SetNonStrokingColor())
            addOperator(SetNonStrokingColorN())
            addOperator(SetNonStrokingDeviceRGBColor())
            addOperator(SetNonStrokingDeviceGrayColor())
            addOperator(SetNonStrokingDeviceCMYKColor())
        }

        override fun startPage(page: PDPage) {
            super.startPage(page)
            val caixa = runCatching { page.cropBox }.getOrNull()
            val rot = runCatching { page.rotation }.getOrDefault(0)
            val altura = if (rot == 90 || rot == 270) caixa?.width else caixa?.height
            coletor.novaPagina(altura ?: 842f)
        }

        override fun processTextPosition(t: TextPosition) {
            val cor = try {
                graphicsState.nonStrokingColor.toRGB()
            } catch (e: Exception) {
                -1
            }
            coletor.letra(t.unicode.orEmpty(), t.xDirAdj, t.yDirAdj, t.widthDirAdj, t.fontSizeInPt, t.font?.name, cor)
        }

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) = Unit
    }
}

/**
 * O que a pessoa já decidiu sobre cada PDF (pelo endereço): "recusado" (só abrir como está), "importado",
 * "imagem" (escaneado, sem texto) ou "nenhuma" (texto sem cifra). Com uma decisão guardada, abrir o PDF de novo
 * não pergunta outra vez nem lê o PDF inteiro à toa. Arquivo simples dentro do celular.
 */
object PdfsDecididos {
    const val RECUSADO = "recusado"
    const val IMPORTADO = "importado"
    const val IMAGEM = "imagem"
    const val NENHUMA = "nenhuma"

    private val trava = Any()
    private var cache: MutableMap<String, String>? = null

    private fun arquivo(ctx: Context) = java.io.File(ctx.applicationContext.filesDir, "pdfs_decididos.txt")

    private fun mapa(ctx: Context): MutableMap<String, String> = cache ?: LinkedHashMap<String, String>().also { m ->
        runCatching {
            val f = arquivo(ctx)
            if (f.exists()) f.readLines().forEach { l ->
                val i = l.indexOf('\t')
                if (i > 0) m[l.substring(i + 1)] = l.substring(0, i)
            }
        }
        cache = m
    }

    fun estado(ctx: Context, url: String): String? = synchronized(trava) { mapa(ctx)[url] }

    fun marcar(ctx: Context, url: String, estado: String) {
        if (url.isEmpty()) return
        synchronized(trava) {
            val m = mapa(ctx)
            m.remove(url)
            m[url] = estado
            // Só os 300 mais recentes (um PDF apagado não precisa ficar para sempre).
            while (m.size > 300) m.remove(m.keys.first())
            runCatching { arquivo(ctx).writeText(m.entries.joinToString("\n") { "${it.value}\t${it.key}" }) }
        }
    }
}
