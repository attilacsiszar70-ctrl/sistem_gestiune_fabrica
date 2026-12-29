package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun atelierPiesa(comp: Map<*, *>): String {
    val atelier = comp["atelierAsociat"]?.toString() ?: "Atelier1"
    return if (atelier.equals("AtelierO", ignoreCase = true)) "Atelier0" else atelier
}

/**
 * Utilajul cu piesele atașate direct care nu există în atelierul lui, ci doar în altele. Ele se numără din atelierul lor;
 * o piesă aflată și în atelierul utilajului se numără doar de acolo, ca bucățile să nu se dubleze.
 */
fun cuPieseDinAlteAteliere(utilaj: UtilajModel, repere: List<Map<*, *>>): UtilajModel {
    if (utilaj.atelier.isEmpty()) return utilaj
    val ateliere = repere.groupBy({ it["reperId"]?.toString() ?: "" }, { atelierPiesa(it) })
    return utilaj.copy(pieseAltAtelier = utilaj.pieseAsociate.filter { id ->
        ateliere[id]?.none { it.equals(utilaj.atelier, ignoreCase = true) } == true
    }.toSet())
}

/** Piesa (din rețeta extinsă cu faze) se lucrează pe acest utilaj, direct sau prin faza ei. */
fun reperApartineUtilajului(utilaj: UtilajModel, comp: Map<*, *>): Boolean {
    val dinAltAtelier = (comp["reperId"]?.toString() ?: "") in utilaj.pieseAltAtelier
    if (utilaj.atelier.isNotEmpty() && !dinAltAtelier && !utilaj.atelier.equals(atelierPiesa(comp), ignoreCase = true)) return false

    val fazaPrelucrare = comp["fazaPrelucrare"]?.toString() ?: ""
    val apartinePiesa = utilaj.pieseAsociate.contains(comp["reperId"]?.toString() ?: "")
    val fazeSuccesive = (comp["fazeReper"] as? List<*>)?.map { it.toString() } ?: emptyList()
    if (fazeSuccesive.size > 1) {
        // Piesă cu faze succesive: utilajul care are una dintre faze lucrează doar la faza lui
        val esteFazaUtilajului = utilaj.fazeAsociate.any { it.equals(fazaPrelucrare, ignoreCase = true) }
        val areAltaFaza = utilaj.fazeAsociate.any { fz -> fazeSuccesive.any { it.equals(fz, ignoreCase = true) } }
        return esteFazaUtilajului || (apartinePiesa && (comp["esteFazaIntermediara"] == true || !areAltaFaza))
    }
    return apartinePiesa || utilaj.fazeAsociate.any { fz ->
        fazaPrelucrare.contains(fz, ignoreCase = true) || fz.contains(fazaPrelucrare, ignoreCase = true)
    }
}

/** Secunde pe bucată setate pe utilaj pentru această piesă sau fază. */
fun durataReperSecunde(utilaj: UtilajModel, comp: Map<*, *>): Double {
    val fazaPrelucrare = comp["fazaPrelucrare"]?.toString() ?: ""
    return utilaj.durateOperareSecunde[comp["reperId"]?.toString() ?: ""]
        ?: utilaj.durateOperareSecunde[fazaPrelucrare]
        ?: utilaj.durateOperareSecunde.entries.find { fazaPrelucrare.contains(it.key, ignoreCase = true) }?.value
        ?: utilaj.durateOperareSecunde[comp["reperParinte"]?.toString() ?: ""]
        ?: 0.0
}

/** Secundele pe bucată pentru fiecare piesă sau fază lucrată pe utilaj, după codul din raportări. */
fun durateLucrari(utilaj: UtilajModel, repere: List<Map<*, *>>): Map<String, Double> {
    val durate = utilaj.pieseAsociate.associateWith { utilaj.durateOperareSecunde[it] ?: 0.0 }.toMutableMap()
    repere.filter { reperApartineUtilajului(utilaj, it) }.forEach { comp ->
        val reperId = comp["reperId"]?.toString() ?: ""
        durate[reperId] = maxOf(durate[reperId] ?: 0.0, durataReperSecunde(utilaj, comp))
    }
    return durate
}

/** Orele raportate după [dupa]: bucățile fiecărei piese din [durate] × durata ei. */
fun oreLucrate(utilaj: UtilajModel, durate: Map<String, Double>, raportari: List<Map<*, *>>, dupa: Long): Float {
    val secunde = raportari.sumOf { rap ->
        val dupaResetare = ((rap["timestamp"] as? Number)?.toLong() ?: 0L) > dupa
        val inAtelier = utilaj.atelier.isEmpty() || (rap["articolId"]?.toString() ?: "") in utilaj.pieseAltAtelier ||
            (rap["atelier"]?.toString() ?: "").equals(utilaj.atelier, ignoreCase = true)
        if (!dupaResetare || !inAtelier) 0.0
        else ((rap["cantitateOk"] as? Number)?.toLong() ?: 0L) * (durate[rap["articolId"]?.toString() ?: ""] ?: 0.0)
    }
    return (secunde / 3600).toFloat()
}

/**
 * Orele lucrate de utilaj de la ultima mentenanță: bucățile raportate × durata pe bucată.
 * Fiecare raportare se numără o singură dată, indiferent de produs, lot sau perioada filtrată pe hartă.
 */
fun oreDeLaMentenanta(utilaj: UtilajModel, repere: List<Map<*, *>>, raportari: List<Map<*, *>>): Float =
    cuPieseDinAlteAteliere(utilaj, repere).let { oreLucrate(it, durateLucrari(it, repere), raportari, it.mentenantaResetTimestamp) }

internal fun formatOre(ore: Float) = String.format(Locale.getDefault(), "%.1f", ore)

/** Utilajul are interval setat și a lucrat cel puțin atâtea ore de la ultima mentenanță. */
fun mentenantaAtinsa(ore: Float, interval: Float): Boolean = interval > 0f && ore >= interval

internal fun culoareMentenanta(ore: Float, interval: Float): Color = when {
    interval <= 0f -> Color(0xFF37474F)
    mentenantaAtinsa(ore, interval) -> Color(0xFFD32F2F)
    ore >= interval * 0.8f -> Color(0xFFF57C00)
    else -> Color(0xFF2E7D32)
}

/** Rândul de pe cardul utilajului; apăsat, deschide resetarea. */
@Composable
fun RandMentenanta(utilaj: UtilajModel, ore: Float, activ: Boolean, poateReseta: Boolean, onClick: () -> Unit) {
    val interval = utilaj.mentenantaIntervalOre
    val culoare = culoareMentenanta(ore, interval)
    Column(modifier = Modifier.fillMaxWidth().then(if (activ) Modifier.clickable { onClick() } else Modifier)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🔧 Ment: ${formatOre(ore)}h" + if (interval > 0f) " / ${interval.toInt()}h" else "",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = culoare,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (activ && poateReseta) {
                Surface(color = culoare, shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = "RESET",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (interval > 0f) {
            LinearProgressIndicator(
                progress = { (ore / interval).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 1.dp).height(4.dp),
                color = culoare,
                trackColor = Color(0xFFECEFF1)
            )
        }
    }
}

@Composable
fun DialogMentenanta(
    utilaj: UtilajModel,
    ore: Float,
    poateModifica: Boolean,
    onDismiss: () -> Unit,
    onBifeaza: (String, Boolean) -> Unit,
    onSchimbaLista: (List<String>) -> Unit,
    onSalveazaInterval: (Float) -> Unit,
    onReseteaza: () -> Unit
) {
    var intervalText by remember { mutableStateOf(if (utilaj.mentenantaIntervalOre > 0f) utilaj.mentenantaIntervalOre.toInt().toString() else "") }
    var confirmareReset by remember { mutableStateOf(false) }
    val numeUtilaj = utilaj.nume.ifBlank { utilaj.cod }

    if (confirmareReset) {
        AlertDialog(
            onDismissRequest = { confirmareReset = false },
            title = { Text("Resetați contorul?", fontWeight = FontWeight.Bold) },
            text = {
                val (_, nebifate) = imparteChecklist(utilaj.checklistMentenanta, utilaj.checklistBifate)
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Contorul utilajului $numeUtilaj (${formatOre(ore)} ore) pornește din nou de la 0. Raportările de producție nu se schimbă.")
                    if (nebifate.isNotEmpty()) {
                        Text("Verificări nebifate, vor apărea așa și în raport:\n" + nebifate.joinToString("\n") { "•  $it" }, color = Color(0xFFC62828))
                    }
                }
            },
            confirmButton = {
                Button(onClick = onReseteaza, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))) { Text("Da, resetează") }
            },
            dismissButton = { TextButton(onClick = { confirmareReset = false }) { Text("Anulează") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔧 Mentenanță $numeUtilaj", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${formatOre(ore)} ore lucrate", fontSize = 24.sp, fontWeight = FontWeight.Black, color = culoareMentenanta(ore, utilaj.mentenantaIntervalOre))
                val ultima = if (utilaj.mentenantaResetTimestamp > 0L) {
                    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                        .apply { timeZone = TimeZone.getTimeZone("Europe/Bucharest") }
                        .format(Date(utilaj.mentenantaResetTimestamp))
                } else "nicio resetare (se numără toate raportările)"
                Text("Ultima mentenanță: $ultima", fontSize = 13.sp)
                if (!poateModifica) {
                    Text("Interval: " + if (utilaj.mentenantaIntervalOre > 0f) "${utilaj.mentenantaIntervalOre.toInt()} ore" else "nesetat", fontSize = 13.sp)
                    val (bifate, nebifate) = imparteChecklist(utilaj.checklistMentenanta, utilaj.checklistBifate)
                    Text((bifate.map { "✓ $it" } + nebifate.map { "✗ $it" }).joinToString("\n"), fontSize = 13.sp)
                    Text("🔒 Doar inginerul de mentenanță poate reseta sau modifica.", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                    return@Column
                }
                SectiuneChecklist(utilaj = utilaj, onBifeaza = onBifeaza, onSchimbaLista = onSchimbaLista)
                OutlinedTextField(
                    value = intervalText,
                    onValueChange = { text -> intervalText = text.filter { it.isDigit() }.take(6) },
                    label = { Text("Mentenanță la fiecare (ore) – opțional") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { confirmareReset = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Mentenanță făcută – resetează") }
            }
        },
        confirmButton = { if (poateModifica) Button(onClick = { onSalveazaInterval(intervalText.toFloatOrNull() ?: 0f) }) { Text("Salvează intervalul") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Închide") } }
    )
}
