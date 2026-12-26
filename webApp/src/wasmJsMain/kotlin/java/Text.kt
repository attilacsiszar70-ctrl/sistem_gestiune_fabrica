package java.text

import compat.formateazaData
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class SimpleDateFormat(private val model: String, @Suppress("UNUSED_PARAMETER") limba: Locale = Locale.getDefault()) {
    var timeZone: TimeZone = TimeZone.getDefault()
    fun format(data: Date) = formateazaData(model, data.time)
}

object Normalizer {
    enum class Form { NFD, NFC }
    fun normalize(text: CharSequence, forma: Form): String = normalizeaza(text.toString(), forma.name)
}

private fun normalizeaza(text: String, forma: String): String = js("text.normalize(forma)")
