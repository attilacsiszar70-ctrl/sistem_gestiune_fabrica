package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Un utilaj care a ajuns la intervalul de mentenanță sau se apropie de el. */
data class MentenantaScadenta(val nume: String, val ore: Float, val interval: Float) {
    val depasita: Boolean get() = mentenantaAtinsa(ore, interval)
}

/** De la 80% din interval, ca pe cardul de pe hartă, utilajul apare din timp în avertizare. */
private const val PRAG_APROAPE = 0.8f

private fun esteSef(userData: Map<String, Any?>): Boolean {
    val functie = userData["functie"]?.toString().orEmpty()
    return functie.contains("ADMIN", ignoreCase = true) || functie.contains("MAISTRU", ignoreCase = true)
}

private fun areDrept(userData: Map<String, Any?>, drept: String) =
    (userData["drepturiFerestre"] as? Map<*, *>)?.get(drept)?.toString() == "true"

/** Avertizarea o văd administratorii, maiștrii și cine are dreptul de mentenanță bifat. */
fun vedeAvertizareaMentenanta(userData: Map<String, Any?>): Boolean = esteSef(userData) || areDrept(userData, DREPT_MENTENANTA)

/** Utilajele se citesc pe ecranul principal doar pentru cine poate avea avertizări. */
fun areAvertizariUtilaje(userData: Map<String, Any?>): Boolean = vedeAvertizareaMentenanta(userData) || areDrept(userData, DREPT_SCULE)

private fun numeCard(u: UtilajModel) = listOf(u.cod, u.nume).filter { it.isNotBlank() }.distinct().joinToString(" · ")

/** Sculele ajunse la ținta de ore sau aproape: șefii le văd pe toate, responsabilul de scule doar pe cele din sectoarele lui. */
fun sculeScadente(userData: Map<String, Any?>, utilaje: List<UtilajModel>, comenzi: List<Map<String, Any?>>, raportari: List<Map<*, *>>): List<MentenantaScadenta> {
    if (!esteSef(userData) && !areDrept(userData, DREPT_SCULE)) return emptyList()
    val repere = comenzi.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
    return utilaje.filter { u -> u.scule.any { it.tintaOre > 0f } && (esteSef(userData) || poateModificaScule(userData, sectoareUtilaj(u, repere))) }
        .flatMap { u -> u.scule.filter { it.tintaOre > 0f }.map { MentenantaScadenta("${it.nume} – ${numeCard(u)}", oreScula(u, it, repere, raportari), it.tintaOre) } }
        .filter { it.ore >= it.interval * PRAG_APROAPE }
        .sortedByDescending { it.ore / it.interval }
}

/** Utilajele cu interval setat, cele mai aproape de scadență sau cele mai depășite primele. */
fun mentenanteScadente(utilaje: List<UtilajModel>, comenzi: List<Map<String, Any?>>, raportari: List<Map<*, *>>): List<MentenantaScadenta> {
    val cuInterval = utilaje.filter { it.mentenantaIntervalOre > 0f }
    if (cuInterval.isEmpty()) return emptyList()
    val repere = comenzi.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
    return cuInterval.map { u ->
        MentenantaScadenta(numeCard(u), oreDeLaMentenanta(u, repere, raportari), u.mentenantaIntervalOre)
    }.filter { it.ore >= it.interval * PRAG_APROAPE }.sortedByDescending { it.ore / it.interval }
}

/** Cardurile de pe ecranul principal, aceleași pe Android și pe web. */
@Composable
fun CardMentenantaScadenta(scadente: List<MentenantaScadenta>, onDeschide: () -> Unit) =
    CardScadente(scadente, "Mentenanță necesară la utilaje", "Se apropie mentenanța", "faceți mentenanța acum", onDeschide)

@Composable
fun CardSculeScadente(scadente: List<MentenantaScadenta>, onDeschide: () -> Unit) =
    CardScadente(scadente, "Scule de schimbat și dus la ascuțit", "Se apropie schimbarea sculelor", "schimbați scula acum", onDeschide)

@Composable
private fun CardScadente(scadente: List<MentenantaScadenta>, titluDepasit: String, titluAproape: String, indemn: String, onDeschide: () -> Unit) {
    if (scadente.isEmpty()) return
    val rosu = Color(0xFFC53030)
    val portocaliu = Color(0xFFB45309)
    val depasite = scadente.any { it.depasita }
    val culoare = if (depasite) rosu else portocaliu
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (depasite) Color(0xFFFFF5F5) else Color(0xFFFFF7ED)),
        border = BorderStroke(1.dp, if (depasite) Color(0xFFF1AEB5) else Color(0xFFFDBA74))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Build, contentDescription = null, tint = culoare, modifier = Modifier.size(22.dp))
                Text(if (depasite) titluDepasit else titluAproape, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = culoare)
            }
            scadente.forEach {
                Column {
                    Text(it.nume, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                    Text(
                        "${formatOre(it.ore)}h / ${formatOre(it.interval)}h – " +
                            if (it.depasita) indemn else "mai sunt ${formatOre(it.interval - it.ore)}h",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (it.depasita) rosu else portocaliu
                    )
                }
            }
            Button(onClick = onDeschide, colors = ButtonDefaults.buttonColors(containerColor = culoare), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Deschide harta utilajelor", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
