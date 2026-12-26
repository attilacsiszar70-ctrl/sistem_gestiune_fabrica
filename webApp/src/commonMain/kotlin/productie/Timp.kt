package productie

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
fun acumMs(): Long = Clock.System.now().toEpochMilliseconds()

private const val MS_ORA = 3_600_000L
private const val MS_ZI = 24 * MS_ORA

data class DataOra(val an: Int, val luna: Int, val zi: Int, val ora: Int, val minut: Int)

// Conversii calendar gregorian <-> zile de la 1970-01-01
internal fun zileDinData(an: Int, luna: Int, zi: Int): Long {
    val y = (if (luna <= 2) an - 1 else an).toLong()
    val era = y.floorDiv(400L)
    val yoe = y - era * 400
    val doy = (153 * (luna + (if (luna > 2) -3 else 9)) + 2) / 5 + zi - 1
    return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
}

internal fun dataDinZile(zile: Long): Triple<Int, Int, Int> {
    val z = zile + 719468
    val era = z.floorDiv(146097L)
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val zi = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val luna = (if (mp < 10) mp + 3 else mp - 9).toInt()
    return Triple((yoe + era * 400 + (if (luna <= 2) 1 else 0)).toInt(), luna, zi)
}

// 0 = luni ... 6 = duminică
internal fun ziSaptamana(zile: Long): Int = (zile + 3).mod(7L).toInt()

private fun ultimaDuminica(an: Int, luna: Int): Long {
    val ultima = zileDinData(an, luna, 31) // martie și octombrie au 31 de zile
    return ultima - (ziSaptamana(ultima) + 1) % 7
}

/** Ora României: UTC+2, iar vara (ultima duminică din martie - ultima duminică din octombrie, 01:00 UTC) UTC+3. */
internal fun decalajRomaniaMs(ms: Long): Long {
    val an = dataDinZile(ms.floorDiv(MS_ZI)).first
    val vara = ms >= ultimaDuminica(an, 3) * MS_ZI + MS_ORA && ms < ultimaDuminica(an, 10) * MS_ZI + MS_ORA
    return if (vara) 3 * MS_ORA else 2 * MS_ORA
}

fun dataOraRomania(ms: Long): DataOra {
    val local = ms + decalajRomaniaMs(ms)
    val (an, luna, zi) = dataDinZile(local.floorDiv(MS_ZI))
    val inZi = local.mod(MS_ZI)
    return DataOra(an, luna, zi, (inZi / MS_ORA).toInt(), (inZi % MS_ORA / 60_000).toInt())
}

fun doua(n: Int): String = n.toString().padStart(2, '0')

/** Ex. "2026-M12", ca în raportările de pe Android. */
fun perioadaLuna(ms: Long): String = dataOraRomania(ms).let { "${it.an}-M${doua(it.luna)}" }

/** Săptămâna ISO (începe luni), ex. "2026-S52". */
fun perioadaSaptamana(ms: Long): String {
    val zile = (ms + decalajRomaniaMs(ms)).floorDiv(MS_ZI)
    val joi = zile - ziSaptamana(zile) + 3
    val an = dataDinZile(joi).first
    return "$an-S${doua(((joi - zileDinData(an, 1, 1)) / 7 + 1).toInt())}"
}

fun esteAziInRomania(ms: Long, acum: Long): Boolean {
    val a = dataOraRomania(ms)
    val b = dataOraRomania(acum)
    return a.an == b.an && a.luna == b.luna && a.zi == b.zi
}
