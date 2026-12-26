package compat

import kotlin.math.abs

/** Numărul scris fără notație științifică și fără zerouri la coadă, ca BigDecimal.stripTrailingZeros().toPlainString(). */
fun numarSimplu(valoare: Double): String {
    require(valoare.isFinite()) { "Număr nevalid" }
    val (mantisa, exp) = cifreSemnificative(valoare)
    val cifre = mantisa.trimEnd('0')
    if (cifre.isEmpty()) return "0"
    val semn = if (valoare < 0) "-" else ""
    return semn + when {
        exp <= 0 -> "0." + "0".repeat(-exp) + cifre
        exp >= cifre.length -> cifre + "0".repeat(exp - cifre.length)
        else -> cifre.take(exp) + "." + cifre.drop(exp)
    }
}

/** Cifrele semnificative și poziția virgulei: 0,<cifre> * 10^exponent. */
private fun cifreSemnificative(valoare: Double): Pair<String, Int> {
    val text = abs(valoare).toString().lowercase()
    val baza = text.substringBefore('e')
    val exponent = text.substringAfter('e', "0").removePrefix("+").toInt()
    val intreg = baza.substringBefore('.')
    val toate = intreg + baza.substringAfter('.', "")
    val fara = toate.trimStart('0')
    return fara to intreg.length + exponent - (toate.length - fara.length)
}

/** Rotunjire „jumătățile în sus” pe scrierea zecimală, ca String.format din Java. */
fun cuZecimale(valoare: Double, zecimale: Int, separator: Char): String {
    if (!valoare.isFinite()) return valoare.toString()
    val simplu = numarSimplu(abs(valoare))
    val intreg = simplu.substringBefore('.')
    val cifre = intreg + simplu.substringAfter('.', "").padEnd(zecimale + 1, '0')
    val pastrate = intreg.length + zecimale
    var r = cifre.take(pastrate)
    if (cifre[pastrate] >= '5') {
        val lista = r.toCharArray()
        var i = lista.lastIndex
        while (i >= 0 && lista[i] == '9') lista[i--] = '0'
        r = if (i < 0) "1" + lista.concatToString() else { lista[i] = lista[i] + 1; lista.concatToString() }
    }
    val semn = if (valoare < 0) "-" else ""
    return semn + if (zecimale == 0) r else r.dropLast(zecimale) + separator + r.takeLast(zecimale)
}

/** Partea din String.format folosită de ecrane: %s, %d, %02d, %.2f și %%. */
fun formateazaText(model: String, separator: Char, valori: Array<out Any?>): String {
    var i = 0
    return Regex("%(0?)(\\d*)(?:\\.(\\d+))?([sdf%])").replace(model) { m ->
        val zero = m.groupValues[1].isNotEmpty()
        val latime = m.groupValues[2].ifEmpty { "0" }.toInt()
        val precizie = m.groupValues[3].ifEmpty { "6" }.toInt()
        val text = when (m.groupValues[4]) {
            "%" -> "%"
            "s" -> valori[i++].toString()
            "d" -> (valori[i++] as Number).toLong().toString()
            else -> cuZecimale((valori[i++] as Number).toDouble(), precizie, separator)
        }
        when {
            !zero -> text.padStart(latime)
            text.startsWith("-") -> "-" + text.drop(1).padStart(latime - 1, '0')
            else -> text.padStart(latime, '0')
        }
    }
}
