package android.graphics

import compat.latimeTextPdf
import kotlinx.serialization.json.*
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.InputStream
import java.io.OutputStream

object Color {
    const val BLACK = 0xFF000000.toInt()
    const val DKGRAY = 0xFF444444.toInt()
    const val GRAY = 0xFF888888.toInt()
    const val LTGRAY = 0xFFCCCCCC.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()
    const val RED = 0xFFFF0000.toInt()
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
}

class Typeface private constructor(internal val bold: Boolean) {
    companion object {
        const val NORMAL = 0
        const val BOLD = 1
        val DEFAULT = Typeface(false)
        val DEFAULT_BOLD = Typeface(true)
        fun create(@Suppress("UNUSED_PARAMETER") familie: Typeface?, stil: Int) = Typeface(stil == BOLD)
    }
}

class Paint() {
    enum class Align { LEFT, CENTER, RIGHT }
    enum class Style { FILL, STROKE }

    var color = Color.BLACK
    var textSize = 12f
    var strokeWidth = 0f
    var style = Style.FILL
    var textAlign = Align.LEFT
    var isAntiAlias = false
    var typeface: Typeface? = null

    constructor(alt: Paint) : this() {
        color = alt.color; textSize = alt.textSize; strokeWidth = alt.strokeWidth
        style = alt.style; textAlign = alt.textAlign; isAntiAlias = alt.isAntiAlias; typeface = alt.typeface
    }

    internal val bold get() = typeface?.bold == true
    fun measureText(text: String) = latimeTextPdf(text, textSize, bold)
    fun breakText(text: String, @Suppress("UNUSED_PARAMETER") inainte: Boolean, latime: Float, @Suppress("UNUSED_PARAMETER") masurat: FloatArray?): Int {
        var n = 0
        while (n < text.length && measureText(text.take(n + 1)) <= latime) n++
        return n
    }
}

class Path {
    internal val pasi = StringBuilder()
    internal val puncte = mutableListOf<Float>()
    fun moveTo(x: Float, y: Float) { pasi.append('M'); puncte += listOf(x, y) }
    fun lineTo(x: Float, y: Float) { pasi.append('L'); puncte += listOf(x, y) }
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) { pasi.append('C'); puncte += listOf(x1, y1, x2, y2, x3, y3) }
    fun close() { pasi.append('Z') }
}

/** Reține comenzile de desen ale unei pagini, cu translația și scara deja aplicate. */
class Canvas internal constructor() {
    private class Stare(val scara: Float, val dx: Float, val dy: Float)
    private var stare = Stare(1f, 0f, 0f)
    private val salvate = mutableListOf<Stare>()
    internal val comenzi = mutableListOf<JsonObject>()

    fun save() { salvate.add(stare) }
    fun restore() { stare = salvate.removeAt(salvate.lastIndex) }
    fun translate(x: Float, y: Float) { stare = Stare(stare.scara, stare.dx + x * stare.scara, stare.dy + y * stare.scara) }
    fun scale(x: Float, y: Float) { require(x == y); stare = Stare(stare.scara * x, stare.dx, stare.dy) }

    private fun comanda(tip: String, puncte: List<Float>, p: Paint, contur: Boolean = p.style == Paint.Style.STROKE, extra: JsonObjectBuilder.() -> Unit = {}) {
        comenzi += buildJsonObject {
            put("tip", tip)
            putJsonArray("n") { puncte.forEachIndexed { i, v -> add(v * stare.scara + if (i % 2 == 0) stare.dx else stare.dy) } }
            put("culoare", "#" + (p.color and 0xFFFFFF).toString(16).padStart(6, '0'))
            if (contur) { put("contur", true); put("grosime", p.strokeWidth.coerceAtLeast(0.3f) * stare.scara) }
            extra()
        }
    }

    fun drawText(text: String, x: Float, y: Float, p: Paint) = comanda("text", listOf(x, y), p, contur = false) {
        put("text", text); put("marime", p.textSize * stare.scara); put("bold", p.bold); put("aliniere", p.textAlign.name)
    }
    fun drawRect(x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) = comanda("dreptunghi", listOf(x1, y1, x2, y2), p)
    fun drawRoundRect(x1: Float, y1: Float, x2: Float, y2: Float, rx: Float, @Suppress("UNUSED_PARAMETER") ry: Float, p: Paint) =
        comanda("dreptunghi", listOf(x1, y1, x2, y2), p) { put("raza", rx * stare.scara) }
    fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) = comanda("linie", listOf(x1, y1, x2, y2), p, contur = true)
    fun drawPath(cale: Path, p: Paint) = comanda("cale", cale.puncte, p) { put("pasi", cale.pasi.toString()) }
}

class Bitmap internal constructor(internal val imagine: Image) {
    enum class CompressFormat { JPEG, PNG }
    val width get() = imagine.width
    val height get() = imagine.height

    fun compress(format: CompressFormat, calitate: Int, iesire: OutputStream): Boolean {
        val date = imagine.encodeToData(if (format == CompressFormat.JPEG) EncodedImageFormat.JPEG else EncodedImageFormat.PNG, calitate) ?: return false
        iesire.write(date.bytes)
        return true
    }

    companion object {
        fun createScaledBitmap(sursa: Bitmap, latime: Int, inaltime: Int, @Suppress("UNUSED_PARAMETER") filtru: Boolean): Bitmap {
            val suprafata = Surface.makeRasterN32Premul(latime.coerceAtLeast(1), inaltime.coerceAtLeast(1))
            suprafata.canvas.clear(Color.WHITE)
            suprafata.canvas.drawImageRect(
                sursa.imagine, Rect.makeWH(sursa.width.toFloat(), sursa.height.toFloat()), Rect.makeWH(latime.toFloat(), inaltime.toFloat()),
                SamplingMode.MITCHELL, null, true
            )
            return Bitmap(suprafata.makeImageSnapshot())
        }
    }
}

object BitmapFactory {
    fun decodeByteArray(date: ByteArray, inceput: Int, lungime: Int): Bitmap? =
        runCatching { Bitmap(Image.makeFromEncoded(date.copyOfRange(inceput, inceput + lungime))) }.getOrNull()
    fun decodeStream(intrare: InputStream?): Bitmap? = intrare?.readBytes()?.let { decodeByteArray(it, 0, it.size) }
}
