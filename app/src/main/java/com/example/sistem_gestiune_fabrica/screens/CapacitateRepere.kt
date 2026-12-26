package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Sectoarele fabricii, cu numele de pe ecranul principal. */
val SECTOARE_FABRICA = listOf(
    "Atelier0" to "Prelucrare",
    "Atelier1" to "Digital print",
    "Atelier2" to "Montaj",
    "Atelier3" to "Finisaj și vopsitorie",
    "Atelier4" to "Tapițerie și ambalaj"
)

/** Sectoarele pe care le vede utilizatorul, după aceeași regulă ca la raportarea producției. */
fun sectoareVizibile(userData: Map<String, Any?>): List<String> {
    fun bifat(drepturi: Any?, cheie: String) = (drepturi as? Map<*, *>)?.get(cheie)?.toString() == "true"
    val functie = userData["functie"]?.toString().orEmpty()
    val toate = functie.contains("ADMIN", ignoreCase = true) || functie.contains("MAISTRU", ignoreCase = true) ||
        bifat(userData["drepturiFerestre"], "doar_citire")
    val drepturi = userData["drepturiAteliere"]
    return SECTOARE_FABRICA.map { it.first }.filter { toate || bifat(drepturi, it) || (it == "Atelier0" && bifat(drepturi, "AtelierO")) }
}

/** Produsul are de lucru în sector: repere în atelierul respectiv; la ambalare ajunge orice produs cu rețetă. */
fun produsInSector(lot: Map<String, Any?>, atelier: String): Boolean {
    val reteta = (lot["retetaBOM"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
    return if (atelier == "Atelier4") reteta.isNotEmpty() else reteta.any { atelierPiesa(it).equals(atelier, ignoreCase = true) }
}

data class SursaReper(val denumire: String, val atelier: String, val stoc: Int)

/** Ce se poate lucra la un reper: cât ajung piesele din sectorul sau faza dinainte și cât mai e până la plan. */
data class ReperDeLucrat(val id: String, val denumire: String, val surse: List<SursaReper>, val tinta: Int, val realizat: Int) {
    val ramas: Int get() = (tinta - realizat).coerceAtLeast(0)

    /** null = rețeta nu are o piesă sursă, deci stocul nu limitează lucrul. */
    val dinStoc: Int? get() = surse.minOfOrNull { it.stoc.coerceAtLeast(0) }
}

/** Bucățile conforme raportate la un articol de la lansarea lotului. */
fun realizatDeLaLansare(lot: Map<String, Any?>, articolId: String, atelier: String, raportari: List<Map<String, Any?>>): Int {
    val lansare = (lot["timestampLansare"] as? Number)?.toLong() ?: 0L
    val model = lot["modelId"]?.toString().orEmpty()
    return raportari.filter { r ->
        val modelRaport = r["modelId"]?.toString().orEmpty()
        r["articolId"]?.toString() == articolId && r["atelier"]?.toString() == atelier &&
            (modelRaport.isEmpty() || modelRaport == model) && ((r["timestamp"] as? Number)?.toLong() ?: 0L) >= lansare
    }.sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }
}

/**
 * Piesa brută [brut] din Atelier0 se scade când se raportează [reperId] în Atelier1 sau Atelier3.
 * Aceeași regulă ca în RaportareProductieScreen, ca analiza să arate exact ce va consuma raportarea.
 */
internal fun consumaPiesaBruta(brut: Map<*, *>, reperId: String, denumire: String, atelier: String): Boolean {
    if (atelierPiesa(brut) != "Atelier0" || (atelier != "Atelier1" && atelier != "Atelier3")) return false
    val idBrut = brut["reperId"]?.toString().orEmpty()
    val destinatie = brut["subansambluDestinatie"]?.toString().orEmpty()
    fun esteReperul(text: String) = text.equals(reperId, ignoreCase = true) || (text.isNotEmpty() && text.equals(denumire, ignoreCase = true))
    if (idBrut.equals(reperId, ignoreCase = true) || esteReperul(destinatie) || destinatiiReper(brut).any { esteReperul(it) }) return true

    if (atelier == "Atelier1") return destinatie.isEmpty() || destinatie.replace(" ", "").contains("atelier1", ignoreCase = true)
    val cod = idBrut.lowercase().removeSuffix("_crud").removeSuffix("_brut").removeSuffix("_at0").removeSuffix("_bruta").trim()
    val nume = brut["denumirePiesa"]?.toString().orEmpty().lowercase()
        .removeSuffix(" brut").removeSuffix(" bruta").removeSuffix(" crud").removeSuffix(" cruda").trim()
    return (cod.isNotEmpty() && reperId.lowercase().contains(cod)) || (nume.length >= 4 && denumire.lowercase().contains(nume))
}

/** Reperele unui lot într-un sector de prelucrare (Atelier0, Atelier1, Atelier3), câte unul pentru fiecare fază. */
fun repereDeLucrat(lot: Map<String, Any?>, atelier: String, stocuri: List<Map<String, Any>>, raportari: List<Map<String, Any?>>): List<ReperDeLucrat> {
    val reteta = lot["retetaBOM"] as? List<*>
    val modelId = lot["modelId"]?.toString().orEmpty()
    val scaune = (lot["cantitateScaune"] as? Number)?.toInt() ?: 0
    val repere = extindeRetetaCuFaze(reteta).filter { atelierPiesa(it) == atelier && !it["reperId"]?.toString().isNullOrEmpty() }
    return repere.map { comp ->
        val id = comp["reperId"].toString()
        val denumire = comp["denumirePiesa"]?.toString() ?: id
        val fazaAnterioara = comp["fazaAnterioaraId"]?.toString().orEmpty()
        val surse = if (fazaAnterioara.isNotEmpty()) {
            val nume = repere.find { it["reperId"]?.toString() == fazaAnterioara }?.get("denumirePiesa")?.toString() ?: fazaAnterioara
            listOf(SursaReper(nume, atelier, stocPeRaft(stocuri, fazaAnterioara, atelier, modelId)))
        } else {
            // Prima fază consumă piesa brută după codul și numele piesei din Nomenclator
            val idPiesa = comp["reperParinte"]?.toString() ?: id
            val numePiesa = comp["denumireParinte"]?.toString() ?: denumire
            reteta.orEmpty().mapNotNull { it as? Map<*, *> }.filter { consumaPiesaBruta(it, idPiesa, numePiesa, atelier) }.map { brut ->
                val idBrut = brut["reperId"]?.toString().orEmpty()
                SursaReper(brut["denumirePiesa"]?.toString() ?: idBrut, "Atelier0", stocPeRaft(stocuri, idBrut, "Atelier0", modelId))
            }
        }
        ReperDeLucrat(
            id = id,
            denumire = denumire,
            surse = surse,
            tinta = scaune * ((comp["cantitateNecesara"] as? Number)?.toInt() ?: 1),
            realizat = realizatDeLaLansare(lot, id, atelier, raportari)
        )
    }.dupaRamas { it.ramas }
}

/** Reperele din Atelier0 folosite de aceleași produse în lucru, cu ținta adunată. */
data class GrupComun(val titlu: String, val modele: Set<String>, val repere: List<ReperDeLucrat>)

private fun cheieReper(id: String) = id.trim().lowercase()

/**
 * Reperele comune din Atelier0 apar o singură dată, ca în RaportareProductieScreen: ținta este suma produselor,
 * iar realizatul se numără o dată, de la cea mai veche lansare a lor.
 */
fun repereComuneAtelier0(loturi: List<Map<String, Any?>>, stocuri: List<Map<String, Any>>, raportari: List<Map<String, Any?>>): List<GrupComun> =
    loturi.flatMap { lot -> repereDeLucrat(lot, "Atelier0", stocuri, emptyList()).map { lot to it } }
        .groupBy { (_, reper) -> cheieReper(reper.id) }
        .mapNotNull { (cheie, aparitii) ->
            val produse = aparitii.map { it.first }.distinctBy { it["modelId"] }
            if (produse.size < 2) return@mapNotNull null
            val lansare = produse.mapNotNull { (it["timestampLansare"] as? Number)?.toLong() }.minOrNull() ?: 0L
            val realizat = raportari.filter {
                cheieReper(it["articolId"]?.toString().orEmpty()) == cheie && it["atelier"]?.toString().equals("Atelier0", ignoreCase = true) &&
                    ((it["timestamp"] as? Number)?.toLong() ?: 0L) >= lansare
            }.sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }
            produse to aparitii.first().second.copy(tinta = aparitii.sumOf { it.second.tinta }, realizat = realizat)
        }
        .groupBy { (produse, _) -> produse.map { it["modelId"]?.toString().orEmpty() }.toSet() }
        .map { (modele, lista) ->
            val nume = lista.first().first.map { (it["modelNume"]?.toString() ?: "Scaun").split("(").first().trim() }.distinct().sorted()
            GrupComun(numeProdusScurt("COMUN: " + nume.joinToString(", ")), modele, lista.map { it.second }.dupaRamas { it.ramas })
        }

/** Reperele din Atelier0 care aparțin doar acestui produs. */
fun faraComune(modelId: String, repere: List<ReperDeLucrat>, comune: List<GrupComun>): List<ReperDeLucrat> {
    val iduri = comune.filter { modelId in it.modele }.flatMap { g -> g.repere.map { cheieReper(it.id) } }.toSet()
    return repere.filter { cheieReper(it.id) !in iduri }
}

/** Descrescător după cantitatea rămasă, deci cele cu planul realizat la final. */
fun <T> List<T>.dupaRamas(ramas: (T) -> Int): List<T> = sortedByDescending { ramas(it).coerceAtLeast(0) }

fun textPlan(tinta: Int, realizat: Int): String {
    val ramas = (tinta - realizat).coerceAtLeast(0)
    return "Plan: $tinta • realizat: $realizat • " + if (ramas == 0) "plan realizat ✅" else "rămas: $ramas buc"
}

/** Cardul unui reper: câte bucăți se pot lucra acum, din ce și cât mai e până la plan. */
@Composable
fun CasetaReper(reper: ReperDeLucrat) {
    val dinStoc = reper.dinStoc
    val cantitate = dinStoc ?: reper.ramas
    val culoare = when {
        cantitate > 0 -> Color(0xFF455A64)
        reper.ramas == 0 -> Color(0xFF2E7D32)
        else -> Color(0xFFD32F2F)
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .background(if (cantitate == 0 && reper.ramas > 0) Color(0xFFFFEBEE) else Color(0xFFECEFF1), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(reper.denumire, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black, modifier = Modifier.weight(1f))
            Text(
                text = when {
                    cantitate == 0 && reper.ramas == 0 -> "PLAN REALIZAT"
                    dinStoc != null -> "$dinStoc BUC POSIBILE"
                    else -> "${reper.ramas} BUC RĂMASE"
                },
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
                color = Color.White,
                modifier = Modifier.background(culoare, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        reper.surse.forEach {
            Text("▪ ${it.denumire} (${it.atelier.replace("Atelier", "Atelier ")}): ${it.stoc} buc pe raft", fontSize = 12.sp, color = if (it.stoc < 0) Color(0xFFD32F2F) else Color(0xFF424242))
        }
        Text(textPlan(reper.tinta, reper.realizat), fontSize = 12.sp, color = Color(0xFF424242))
    }
}
