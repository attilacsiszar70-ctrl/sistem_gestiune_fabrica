package compat

import productie.dataDinZile
import productie.decalajRomaniaMs
import productie.ziSaptamana
import productie.zileDinData

private const val ORA = 3_600_000L
private const val ZI = 24 * ORA

/** Momentul UTC pentru o oră locală din România (ora inexistentă la trecerea la ora de vară se mută înainte). */
internal fun utcDinLocal(local: Long): Long {
    val vara = local - 3 * ORA
    return if (decalajRomaniaMs(vara) == 3 * ORA) vara else local - 2 * ORA
}

/** Calculele din java.util.Calendar folosite de ecrane, pe ora României; săptămâna începe luni. */
class CalendarRomania(private var ms: Long) {
    private var an = 0
    private var luna = 0 // 0 = ianuarie
    private var zi = 0
    private var inZi = 0L
    private var saptamanaCeruta: Int? = null
    private var ziSaptCeruta: Int? = null
    var zileMinimePrimaSaptamana = 4
    private var schimbat = false

    init { citeste() }

    private fun citeste() {
        val local = ms + decalajRomaniaMs(ms)
        val (a, l, z) = dataDinZile(local.floorDiv(ZI))
        an = a; luna = l - 1; zi = z; inZi = local.mod(ZI)
        saptamanaCeruta = null; ziSaptCeruta = null; schimbat = false
    }

    private fun primaSaptamana(a: Int): Long {
        val ianuarie = zileDinData(a, 1, 1)
        val luni = ianuarie - ziSaptamana(ianuarie)
        return if (7 - ziSaptamana(ianuarie) >= zileMinimePrimaSaptamana) luni else luni + 7
    }

    private fun zile(): Long {
        val sapt = saptamanaCeruta
        val ziS = ziSaptCeruta
        val dataSimpla = zileDinData(an + luna.floorDiv(12), luna.mod(12) + 1, 1) + zi - 1
        return when {
            sapt != null -> primaSaptamana(an) + (sapt - 1) * 7L + (ziS ?: ziSaptamana(dataSimpla))
            ziS != null -> dataSimpla - ziSaptamana(dataSimpla) + ziS
            else -> dataSimpla
        }
    }

    // Ca în Java, câmpurile setate se combină abia la citire, deci ordinea lor nu contează
    fun moment(): Long {
        if (schimbat) { ms = utcDinLocal(zile() * ZI + inZi); citeste() }
        return ms
    }
    fun momentNou(valoare: Long) { ms = valoare; citeste() }
    /** 1 ianuarie 1970, ora 00:00, ca în Java. */
    fun goleste() = momentNou(utcDinLocal(0L))

    fun ia(camp: Int): Int {
        moment()
        val z = zileDinData(an, luna + 1, zi)
        return when (camp) {
            1 -> an
            2 -> luna
            3 -> when {
                z < primaSaptamana(an) -> ((z - primaSaptamana(an - 1)) / 7 + 1).toInt()
                z >= primaSaptamana(an + 1) -> 1
                else -> ((z - primaSaptamana(an)) / 7 + 1).toInt()
            }
            5 -> zi
            6 -> (z - zileDinData(an, 1, 1) + 1).toInt()
            7 -> (ziSaptamana(z) + 1) % 7 + 1 // 1 = duminică
            11 -> (inZi / ORA).toInt()
            12 -> (inZi % ORA / 60_000).toInt()
            13 -> (inZi % 60_000 / 1000).toInt()
            14 -> (inZi % 1000).toInt()
            else -> error("Câmp de calendar neacceptat: $camp")
        }
    }

    fun pune(camp: Int, v: Int) {
        val ore = inZi / ORA; val minute = inZi % ORA / 60_000; val secunde = inZi % 60_000 / 1000; val mili = inZi % 1000
        fun ora(o: Long, m: Long, s: Long, ms: Long) { inZi = o * ORA + m * 60_000 + s * 1000 + ms }
        when (camp) {
            1 -> an = v
            2 -> { luna = v; saptamanaCeruta = null }
            3 -> saptamanaCeruta = v
            5 -> { zi = v; saptamanaCeruta = null; ziSaptCeruta = null }
            6 -> { luna = 0; zi = v; saptamanaCeruta = null; ziSaptCeruta = null }
            7 -> ziSaptCeruta = (v + 5) % 7
            11 -> ora(v.toLong(), minute, secunde, mili)
            12 -> ora(ore, v.toLong(), secunde, mili)
            13 -> ora(ore, minute, v.toLong(), mili)
            14 -> ora(ore, minute, secunde, v.toLong())
            else -> error("Câmp de calendar neacceptat: $camp")
        }
        schimbat = true
    }

    fun adauga(camp: Int, v: Int) {
        moment()
        when (camp) {
            1, 2 -> {
                val total = an * 12 + luna + if (camp == 1) v * 12 else v
                an = total.floorDiv(12); luna = total.mod(12)
                val urmatoare = zileDinData(if (luna == 11) an + 1 else an, (luna + 1) % 12 + 1, 1)
                zi = minOf(zi, (urmatoare - zileDinData(an, luna + 1, 1)).toInt())
                schimbat = true
            }
            3 -> { zi += v * 7; schimbat = true }
            5, 6, 7 -> { zi += v; schimbat = true }
            11 -> momentNou(ms + v * ORA)
            12 -> momentNou(ms + v * 60_000L)
            13 -> momentNou(ms + v * 1000L)
            14 -> momentNou(ms + v)
            else -> error("Câmp de calendar neacceptat: $camp")
        }
        moment() // ca în Java, add() se aplică pe loc: altfel un set() de după ar porni de la luna veche
    }
}

private val LUNI = listOf("ianuarie", "februarie", "martie", "aprilie", "mai", "iunie", "iulie", "august", "septembrie", "octombrie", "noiembrie", "decembrie")
private val LUNI_SCURT = listOf("ian.", "feb.", "mar.", "apr.", "mai", "iun.", "iul.", "aug.", "sept.", "oct.", "nov.", "dec.")
private val ZILE = listOf("duminică", "luni", "marți", "miercuri", "joi", "vineri", "sâmbătă")
private val ZILE_SCURT = listOf("dum.", "lun.", "mar.", "mie.", "joi", "vin.", "sâm.")

/** Formatul SimpleDateFormat, în română și pe ora României. */
fun formateazaData(model: String, ms: Long): String {
    val c = CalendarRomania(ms)
    return Regex("'[^']*'|([A-Za-z])\\1*").replace(model) { m ->
        val t = m.value
        fun nr(camp: Int, plus: Int = 0) = (c.ia(camp) + plus).toString().padStart(t.length, '0')
        when (t[0]) {
            '\'' -> if (t.length == 2) "'" else t.drop(1).dropLast(1)
            'y' -> if (t.length == 2) (c.ia(1) % 100).toString().padStart(2, '0') else nr(1)
            'M' -> when { t.length >= 4 -> LUNI[c.ia(2)]; t.length == 3 -> LUNI_SCURT[c.ia(2)]; else -> nr(2, 1) }
            'd' -> nr(5)
            'E' -> if (t.length >= 4) ZILE[c.ia(7) - 1] else ZILE_SCURT[c.ia(7) - 1]
            'H' -> nr(11)
            'm' -> nr(12)
            's' -> nr(13)
            'S' -> nr(14)
            'w' -> nr(3)
            else -> error("Format de dată neacceptat: $model")
        }
    }
}
