package com.example.sistem_gestiune_fabrica.screens

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val zonaFabricii: TimeZone get() = TimeZone.getTimeZone("Europe/Bucharest")

/** Suplimentarea continuă lotul activ, deci data lansării (de la care se numără realizatul) rămâne neschimbată. */
fun esteSuplimentare(lot: Map<String, Any?>): Boolean =
    lot["stare"]?.toString() == "In Lucru" && ((lot["cantitateScaune"] as? Number)?.toInt() ?: 0) > 0

/** Lotul pornește de la zero la „Modifică”, sau continuă după o pauză? Un lot șters (cantitate 0) ori finalizat începe din nou. */
fun incepeLotNou(lot: Map<String, Any?>, stareNoua: String): Boolean {
    if (stareNoua != "In Lucru") return false
    val lansare = (lot["timestampLansare"] as? Number)?.toLong() ?: 0L
    val cantitate = (lot["cantitateScaune"] as? Number)?.toInt() ?: 0
    val stare = lot["stare"]?.toString() ?: "In Asteptare"
    return lansare <= 0L || cantitate <= 0 || (stare != "In Lucru" && stare != "In Asteptare")
}

fun textDataLansare(moment: Long): String =
    if (moment <= 0L) "" else SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { timeZone = zonaFabricii }.format(Date(moment))

/** Începutul zilei scrise ca zz.ll.aaaa (ora României) sau null dacă data nu există. */
fun citesteDataLansare(text: String): Long? {
    val parti = text.trim().split(".").map { it.toIntOrNull() ?: return null }
    if (parti.size != 3) return null
    val (zi, luna, an) = parti
    if (an !in 2020..2100 || luna !in 1..12 || zi !in 1..31) return null
    val c = Calendar.getInstance(zonaFabricii)
    c.set(Calendar.DAY_OF_MONTH, 1)
    c.set(Calendar.YEAR, an)
    c.set(Calendar.MONTH, luna - 1)
    c.set(Calendar.DAY_OF_MONTH, zi)
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    val moment = c.timeInMillis
    return if (c.get(Calendar.DAY_OF_MONTH) == zi && c.get(Calendar.MONTH) == luna - 1) moment else null
}
