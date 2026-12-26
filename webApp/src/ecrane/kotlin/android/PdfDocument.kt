package android.graphics.pdf

import android.graphics.Canvas
import compat.creeazaPdf
import kotlinx.serialization.json.*
import java.io.OutputStream

class PdfDocument {
    class PageInfo private constructor(val pageWidth: Int, val pageHeight: Int, val pageNumber: Int) {
        class Builder(private val latime: Int, private val inaltime: Int, private val numar: Int) {
            fun create() = PageInfo(latime, inaltime, numar)
        }
    }
    class Page internal constructor(val info: PageInfo) {
        val canvas = Canvas()
    }

    private val pagini = mutableListOf<Page>()
    fun startPage(info: PageInfo) = Page(info)
    fun finishPage(pagina: Page) { pagini.add(pagina) }
    fun close() = pagini.clear()

    fun writeTo(iesire: OutputStream) = iesire.write(creeazaPdf(buildJsonArray {
        pagini.forEach { p ->
            addJsonObject {
                put("latime", p.info.pageWidth)
                put("inaltime", p.info.pageHeight)
                put("comenzi", JsonArray(p.canvas.comenzi))
            }
        }
    }.toString()))
}
