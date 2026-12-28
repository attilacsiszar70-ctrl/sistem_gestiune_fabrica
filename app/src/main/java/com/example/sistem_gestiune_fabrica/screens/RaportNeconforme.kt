package com.example.sistem_gestiune_fabrica.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.TimeZone

data class ReperNeconform(val reperId: String, val denumire: String, val conforme: Int, val neconforme: Int, val motive: List<Pair<String, Int>>)

data class AtelierNeconform(val atelier: String, val repere: List<ReperNeconform>) {
    val conforme get() = repere.sumOf { it.conforme }
    val neconforme get() = repere.sumOf { it.neconforme }
}

data class ScaunNeconform(val scaun: String, val ateliere: List<AtelierNeconform>) {
    val conforme get() = ateliere.sumOf { it.conforme }
    val neconforme get() = ateliere.sumOf { it.neconforme }
}

/** Neconformele grupate scaun -> atelier -> reper, cele mai multe primele. Conformele sunt ale acelorași repere. */
fun grupeazaNeconforme(raportari: List<Map<String, Any>>): List<ScaunNeconform> {
    fun text(r: Map<String, Any>, camp: String) = r[camp]?.toString()?.trim() ?: ""
    fun atelier(r: Map<String, Any>) = text(r, "atelier").let { if (it.equals("AtelierO", ignoreCase = true)) "Atelier0" else it }

    return raportari.groupBy { numeProdusScurt(text(it, "modelNumeScaun")).ifEmpty { "Fără produs" }.uppercase() }.map { (scaun, aleScaunului) ->
        ScaunNeconform(scaun, aleScaunului.groupBy { atelier(it) }.map { (cod, aleAtelierului) ->
            AtelierNeconform(cod, aleAtelierului.groupBy { text(it, "articolId") }.map { (id, aleReperului) ->
                val cuNeconforme = aleReperului.filter { cantitateNeconforma(it) > 0 }
                ReperNeconform(
                    reperId = id,
                    denumire = aleReperului.map { text(it, "denumirePiesa") }.firstOrNull { it.isNotEmpty() } ?: id,
                    conforme = aleReperului.sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 },
                    neconforme = cuNeconforme.sumOf { cantitateNeconforma(it) },
                    motive = cuNeconforme.groupBy { text(it, "motivNeconform").lowercase().ifEmpty { "fără motiv" } }
                        .map { (motiv, rapoarte) -> motiv to rapoarte.sumOf { cantitateNeconforma(it) } }
                        .sortedByDescending { it.second }
                )
            }.filter { it.neconforme > 0 }.sortedByDescending { it.neconforme })
        }.filter { it.repere.isNotEmpty() }.sortedBy { it.atelier })
    }.filter { it.ateliere.isNotEmpty() }.sortedByDescending { it.neconforme }
}

private fun textMotive(reper: ReperNeconform) = reper.motive.joinToString(", ") { (motiv, bucati) -> "$motiv ($bucati)" }

private fun procentSauLinie(neconforme: Int, conforme: Int) = textProcentNeconform(neconforme, conforme).ifEmpty { "–" }

internal fun tabeleNeconforme(scaune: List<ScaunNeconform>, perioada: String): List<TabelPdf> {
    fun rand(vararg texte: String) = texte.map { it to android.graphics.Color.BLACK }
    val total = TabelPdf(
        "TOTAL ${perioada.uppercase()}: ${scaune.sumOf { it.neconforme }} BUC NECONFORME",
        listOf("Scaun" to 237f, "Atelier" to 150f, "Neconforme" to 80f, "Din realizat" to 80f),
        scaune.flatMap { s -> s.ateliere.map { a -> rand(s.scaun, numeSector(a.atelier), "${a.neconforme}", procentSauLinie(a.neconforme, a.conforme)) } },
        "Nicio piesă neconformă raportată în această perioadă."
    )
    return listOf(total) + scaune.map { s ->
        val nume = if (s.scaun.length > 60) s.scaun.take(59) + "…" else s.scaun
        TabelPdf(
            "$nume (${s.neconforme} neconforme)",
            listOf("Atelier" to 95f, "Reper" to 140f, "Conforme" to 58f, "Neconforme" to 66f, "Din realizat" to 63f, "Motive" to 125f),
            s.ateliere.flatMap { a ->
                a.repere.map { r -> rand(numeSector(a.atelier), r.denumire, "${r.conforme}", "${r.neconforme}", procentSauLinie(r.neconforme, r.conforme), textMotive(r)) }
            },
            ""
        )
    }
}

private fun exportaRaportNeconforme(context: Context, scaune: List<ScaunNeconform>, perioada: String, doarVizualizare: Boolean) =
    exportaRaportPdf(context, "RAPORT PIESE NECONFORME", "Raport piese neconforme", "Raport_Neconforme", tabeleNeconforme(scaune, perioada), doarVizualizare)

private val PERIOADE = listOf("AZI" to "Azi", "SAPTAMANA" to "7 zile", "LUNA" to "30 zile", "TOT" to "Tot istoricul")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaportNeconformeScreen(firestore: FirebaseFirestore) {
    val context = LocalContext.current
    var raportari by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }
    var perioada by remember { mutableStateOf("LUNA") }
    var mesaj by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        firestore.collection("istoric_productie").addSnapshotListener { snapshot, eroare ->
            if (snapshot != null) raportari = snapshot.documents.map { it.data ?: emptyMap<String, Any>() }
            if (eroare != null) mesaj = "Raportările nu au putut fi citite. Verificați conexiunea."
            seIncarca = false
        }
    }

    val scaune = remember(raportari, perioada) {
        val inceputAzi = Calendar.getInstance(TimeZone.getTimeZone("Europe/Bucharest")).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val msPerZi = 24L * 3600L * 1000L
        val deLa = when (perioada) {
            "AZI" -> inceputAzi
            "SAPTAMANA" -> System.currentTimeMillis() - 7L * msPerZi
            "LUNA" -> System.currentTimeMillis() - 30L * msPerZi
            else -> 0L
        }
        grupeazaNeconforme(raportari.filter { ((it["timestamp"] as? Number)?.toLong() ?: 0L) >= deLa })
    }

    fun pdf(doarVizualizare: Boolean) {
        mesaj = ""
        try {
            exportaRaportNeconforme(context, scaune, PERIOADE.first { it.first == perioada }.second, doarVizualizare)
        } catch (e: Exception) {
            mesaj = "Eroare la generarea PDF: ${e.message}"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF4F7FB)).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Piese neconforme", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFFC53030))
            Text("Pe scaune, ateliere și repere", fontSize = 13.sp, color = Color.Gray)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PERIOADE.forEach { (cod, eticheta) ->
                    FilterChip(selected = perioada == cod, onClick = { perioada = cod }, label = { Text(eticheta, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) })
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pdf(doarVizualizare = true) }, enabled = !seIncarca, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Text("👁️ VEZI PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Button(onClick = { pdf(doarVizualizare = false) }, enabled = !seIncarca, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Text("📤 TRIMITE PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            if (mesaj.isNotEmpty()) Text(mesaj, fontSize = 12.sp, color = Color(0xFFC62828))
        }
        when {
            seIncarca -> item { Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            scaune.isEmpty() -> item { Text("Nicio piesă neconformă raportată în această perioadă.", fontSize = 14.sp, color = Color.Gray) }
            else -> {
                item { Text("Total: ${scaune.sumOf { it.neconforme }} buc neconforme", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212529)) }
                items(scaune) { CardScaunNeconform(it) }
            }
        }
    }
}

@Composable
private fun CardScaunNeconform(scaun: ScaunNeconform) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(scaun.scaun, fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF1B5E20))
            TextNeconforme(scaun.neconforme, scaun.conforme)
            scaun.ateliere.forEach { atelier ->
                Row(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFECEFF1), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(numeSector(atelier.atelier), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF37474F), modifier = Modifier.weight(1f))
                    Text("${atelier.neconforme} buc", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC53030))
                }
                atelier.repere.forEach { reper ->
                    Column(modifier = Modifier.fillMaxWidth().padding(start = 8.dp)) {
                        Text(reper.denumire, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                        TextNeconforme(reper.neconforme, reper.conforme)
                        Text("Conforme: ${reper.conforme} buc  •  Motive: ${textMotive(reper)}", fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF5C636A))
                    }
                }
            }
        }
    }
}
