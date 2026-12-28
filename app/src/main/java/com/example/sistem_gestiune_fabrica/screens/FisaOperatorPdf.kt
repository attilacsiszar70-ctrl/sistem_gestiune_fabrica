package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class PerioadaFisa(val eticheta: String) { ZI("Ziua"), SAPTAMANA("Săptămâna"), LUNA("Luna") }

private val zonaRo get() = TimeZone.getTimeZone("Europe/Bucharest")

private fun data(model: String, moment: Long) = SimpleDateFormat(model, Locale("ro", "RO")).apply { timeZone = zonaRo }.format(Date(moment))

/** Ziua, săptămâna (luni–duminică) sau luna calendaristică în care cade [moment], la ora României. */
fun intervalFisa(perioada: PerioadaFisa, moment: Long): LongRange {
    val c = Calendar.getInstance(zonaRo)
    c.timeInMillis = moment
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    when (perioada) {
        PerioadaFisa.ZI -> {}
        PerioadaFisa.SAPTAMANA -> c.add(Calendar.DAY_OF_YEAR, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7))
        PerioadaFisa.LUNA -> c.set(Calendar.DAY_OF_MONTH, 1)
    }
    val inceput = c.timeInMillis
    when (perioada) {
        PerioadaFisa.ZI -> c.add(Calendar.DAY_OF_YEAR, 1)
        PerioadaFisa.SAPTAMANA -> c.add(Calendar.DAY_OF_YEAR, 7)
        PerioadaFisa.LUNA -> { c.add(Calendar.DAY_OF_YEAR, 31); c.set(Calendar.DAY_OF_MONTH, 1) }
    }
    return inceput until c.timeInMillis
}

fun textIntervalFisa(interval: LongRange): String {
    val inceput = data("dd.MM.yyyy", interval.first)
    val sfarsit = data("dd.MM.yyyy", interval.last)
    return if (inceput == sfarsit) inceput else "$inceput – $sfarsit"
}

private fun momentRaport(r: Map<String, Any>) = (r["timestamp"] as? Number)?.toLong() ?: 0L

private fun operatorRaport(r: Map<String, Any>) = r["operator"]?.toString()?.trim()?.lowercase().orEmpty()

/** Doar raportările operatorului din interval, cele mai vechi primele. */
fun raportariFisa(istoric: List<Map<String, Any>>, operator: String, interval: LongRange): List<Map<String, Any>> {
    val cautat = operator.trim().lowercase()
    if (cautat.isEmpty()) return emptyList()
    return istoric.filter { operatorRaport(it) == cautat && momentRaport(it) in interval }.sortedBy { momentRaport(it) }
}

/** Tabelele fișei: totalul pe sectoare, totalul pe repere, apoi orele (la o zi) sau zilele (la săptămână și lună). */
internal fun tabeleFisaOperator(raportari: List<Map<String, Any>>, perioada: PerioadaFisa, textInterval: String, produsDupaReper: Map<String, String>): List<TabelPdf> {
    fun rand(vararg texte: String) = texte.map { it to android.graphics.Color.BLACK }
    fun List<Map<String, Any>>.bune() = sumOf { cantitateLucrata(it) }
    fun List<Map<String, Any>>.neconforme() = sumOf { cantitateNeconforma(it) }
    fun sector(r: Map<String, Any>) = normalizeazaAtelierRaport(r["atelier"])
    fun cod(r: Map<String, Any>) = r["articolId"]?.toString().orEmpty()
    fun reper(r: Map<String, Any>): String {
        val nume = r["denumirePiesa"]?.toString()?.trim().orEmpty().ifEmpty { cod(r) }
        return if (r["fazaIntermediara"] == true) "$nume – ${r["numeFaza"] ?: ""}" else nume
    }
    // Versiunile vechi nu salvau scaunul în raport, așa că îl luăm din rețetă după codul reperului
    fun scaun(r: Map<String, Any>) = numeProdusScurt(
        r["modelNumeScaun"]?.toString()?.trim().orEmpty()
            .ifEmpty { produsDupaReper[cod(r)] ?: produsDupaReper[cod(r).substringBefore("__")] ?: "–" }
    ).uppercase()

    val gol = "Nicio raportare în această perioadă."
    val sectoare = TabelPdf(
        "$textInterval: ${raportari.bune()} BUC CONFORME, ${raportari.neconforme()} NECONFORME",
        listOf("Sector" to 227f, "Raportări" to 100f, "Conforme" to 110f, "Neconforme" to 110f),
        raportari.groupBy { sector(it) }.entries.sortedBy { it.key }
            .map { (cod, r) -> rand(numeSector(cod), "${r.size}", "${r.bune()}", "${r.neconforme()}") },
        gol
    )
    if (raportari.isEmpty()) return listOf(sectoare)

    val repere = TabelPdf(
        "TOTAL PE REPERE",
        listOf("Scaun" to 115f, "Reper" to 157f, "Sector" to 105f, "Raportări" to 55f, "Conforme" to 55f, "Neconforme" to 60f),
        raportari.groupBy { Triple(scaun(it), sector(it), cod(it) to reper(it)) }.entries
            .sortedWith(compareBy({ it.key.first }, { it.key.second }, { -it.value.bune() }))
            .map { (k, r) -> rand(k.first, k.third.second, numeSector(k.second), "${r.size}", "${r.bune()}", "${r.neconforme()}") },
        gol
    )
    val detalii = if (perioada == PerioadaFisa.ZI) TabelPdf(
        "RAPORTĂRILE ZILEI",
        listOf("Ora" to 45f, "Scaun" to 120f, "Reper" to 162f, "Sector" to 105f, "Conforme" to 55f, "Neconforme" to 60f),
        raportari.map { r -> rand(data("HH:mm", momentRaport(r)), scaun(r), reper(r), numeSector(sector(r)), "${cantitateLucrata(r)}", "${cantitateNeconforma(r)}") },
        gol
    ) else TabelPdf(
        "TOTAL PE ZILE",
        listOf("Ziua" to 227f, "Raportări" to 100f, "Conforme" to 110f, "Neconforme" to 110f),
        raportari.groupBy { data("EEEE, dd MMMM yyyy", momentRaport(it)) }
            .map { (zi, r) -> rand(zi.replaceFirstChar { it.uppercase() }, "${r.size}", "${r.bune()}", "${r.neconforme()}") },
        gol
    )
    return listOf(sectoare, repere, detalii)
}

/**
 * Fișa PDF a unui operator. [operatori] (utilizator și nume) este gol pentru un operator obișnuit,
 * care își vede doar fișa lui; maiștrii și administratorii aleg de acolo pe altcineva.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardFisaPdf(
    istoric: List<Map<String, Any>>,
    utilizator: String,
    numeUtilizator: String,
    operatori: List<Pair<String, String>>,
    zi: Long,
    esteAstazi: Boolean,
    seIncarca: Boolean,
    produsDupaReper: Map<String, String>
) {
    val context = LocalContext.current
    var perioada by remember { mutableStateOf(PerioadaFisa.ZI) }
    var ales by remember { mutableStateOf<Pair<String, String>?>(null) }
    var meniuDeschis by remember { mutableStateOf(false) }
    var mesaj by remember { mutableStateOf("") }

    val (operator, nume) = ales?.takeIf { it in operatori } ?: (utilizator to numeUtilizator)
    val interval = remember(perioada, zi) { intervalFisa(perioada, zi) }
    val raportari = remember(istoric, operator, interval) { raportariFisa(istoric, operator, interval) }

    fun pdf(doarVizualizare: Boolean) {
        mesaj = ""
        try {
            val numeFisier = "Fisa_${operator.replace(Regex("[^A-Za-z0-9]+"), "_")}_${perioada.name.lowercase()}"
            exportaRaportPdf(
                context, "FIȘĂ OPERATOR: ${nume.uppercase().take(32)}", "Fișă operator $nume, ${textIntervalFisa(interval)}",
                numeFisier, tabeleFisaOperator(raportari, perioada, textIntervalFisa(interval), produsDupaReper), doarVizualizare
            )
        } catch (e: Exception) {
            mesaj = "Eroare la generarea PDF: ${e.message}"
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (operatori.isEmpty()) "FIȘA MEA PDF" else "FIȘĂ OPERATOR PDF", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF00695C))
            if (operatori.isNotEmpty()) Box {
                OutlinedButton(onClick = { meniuDeschis = true }, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Operator: $nume ▼", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                DropdownMenu(expanded = meniuDeschis, onDismissRequest = { meniuDeschis = false }) {
                    operatori.forEach { o -> DropdownMenuItem(text = { Text(o.second) }, onClick = { ales = o; meniuDeschis = false }) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PerioadaFisa.entries.forEach { p ->
                    FilterChip(
                        selected = perioada == p,
                        onClick = { perioada = p },
                        label = { Text(if (p == PerioadaFisa.ZI && esteAstazi) "Azi" else p.eticheta, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    )
                }
            }
            val bune = raportari.sumOf { cantitateLucrata(it) }
            Text(textIntervalFisa(interval), fontSize = 12.sp, color = Color(0xFF5C636A))
            Text("Total: $bune buc  •  ${raportari.size} raportări", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212529))
            TextNeconforme(raportari.sumOf { cantitateNeconforma(it) }, bune)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pdf(doarVizualizare = true) }, enabled = !seIncarca, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Text("👁️ VEZI PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(
                    onClick = { pdf(doarVizualizare = false) }, enabled = !seIncarca, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
                ) {
                    Text("📤 TRIMITE PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            if (mesaj.isNotEmpty()) Text(mesaj, fontSize = 12.sp, color = Color(0xFFC62828))
        }
    }
}
