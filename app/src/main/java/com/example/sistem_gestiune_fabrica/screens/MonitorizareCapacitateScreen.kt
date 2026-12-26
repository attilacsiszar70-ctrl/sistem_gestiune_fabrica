package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.min
import kotlin.collections.List

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorizareCapacitateScreen(
    firestore: FirebaseFirestore,
    userData: Map<String, Any>,
    onBackClick: () -> Unit
) {
    var comenziActive by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var listaStocuriFaze by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var raportari by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        firestore.collection("comenzi_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                comenziActive = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
            }
        }
        firestore.collection("stocuri_faze").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                listaStocuriFaze = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
                seIncarca = false
            }
        }
        firestore.collection("istoric_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) raportari = snapshot.documents.map { it.data ?: emptyMap() }
        }
    }

    val loturiActiveInLucru = remember(comenziActive) {
        comenziActive.filter { it["stare"]?.toString() == "In Lucru" }
    }

    // Filtru pe sector: fiecare vede doar sectoarele la care are drept
    val sectoare = remember(userData) { sectoareVizibile(userData) }
    var sectorSelectat by remember { mutableStateOf("TOATE") }
    val sectoareAfisate = if (sectorSelectat in sectoare) listOf(sectorSelectat) else sectoare

    // Doar produsele care au de lucru în sectoarele utilizatorului sau în sectorul ales
    val loturiSector = loturiActiveInLucru.filter { lot -> sectoareAfisate.any { produsInSector(lot, it) } }

    // Filtru pe produs ("TOATE" sau modelId); revine la toate dacă produsul ales nu are de lucru în sector
    var produsSelectat by remember { mutableStateOf("TOATE") }
    val produseDisponibile = loturiSector
        .map { (it["modelId"]?.toString() ?: "") to (it["modelNume"]?.toString() ?: "Scaun") }
        .distinctBy { it.first }
        .sortedBy { it.second.lowercase() }
    val filtruActiv = if (produseDisponibile.any { it.first == produsSelectat }) produsSelectat else "TOATE"
    val loturiAfisate = if (filtruActiv == "TOATE") loturiSector
        else loturiSector.filter { it["modelId"]?.toString() == filtruActiv }

    // Reperele din Atelier0 comune mai multor produse apar o dată, nu la fiecare produs
    val repereComune = remember(loturiActiveInLucru, listaStocuriFaze, raportari) { repereComuneAtelier0(loturiActiveInLucru, listaStocuriFaze, raportari) }
    val comuneAfisate = if ("Atelier0" !in sectoareAfisate) emptyList() else repereComune.filter { filtruActiv == "TOATE" || filtruActiv in it.modele }
    val loturiCuRepere = loturiAfisate.filter { lot ->
        sectoareAfisate.any { cod ->
            if (cod == "Atelier0") faraComune(lot["modelId"]?.toString() ?: "", repereDeLucrat(lot, cod, listaStocuriFaze, emptyList()), repereComune).isNotEmpty()
            else produsInSector(lot, cod)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // --- 1. BARĂ TITLU ȘI NAVIGARE PREMIUM ---
        item {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(text = "Analiză Predictivă", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color(0xFF4A148C))
                    Text(text = "Sistem live de calcul capacitate curentă", fontSize = 13.sp, color = Color.Gray)
                }
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f), modifier = Modifier.padding(top = 4.dp))
            }
        }

        // --- FILTRU PE SECTOARE ---
        if (sectoare.size > 1) {
            item(key = "filtru_sectoare") {
                Text("SECTOR", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("TOATE" to "Toate sectoarele") + SECTOARE_FABRICA.filter { it.first in sectoare }.map { (cod, nume) -> cod to "${cod.replace("Atelier", "At. ")} $nume" }).forEach { (cod, nume) ->
                        FilterChip(
                            selected = if (cod == "TOATE") sectorSelectat !in sectoare else sectorSelectat == cod,
                            onClick = { sectorSelectat = if (sectorSelectat == cod) "TOATE" else cod },
                            label = { Text(nume, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
        }

        // --- FILTRU PE PRODUSE ---
        if (!seIncarca && produseDisponibile.size > 1) {
            item(key = "filtru_produse") {
                Text("PRODUS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("TOATE" to "Toate produsele (${produseDisponibile.size})") + produseDisponibile).forEach { (id, nume) ->
                        FilterChip(
                            selected = filtruActiv == id,
                            onClick = { produsSelectat = if (filtruActiv == id) "TOATE" else id },
                            label = { Text(nume.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
        }

        if (sectoare.isEmpty()) {
            item {
                Text(text = "🔒 Nu aveți drepturi pe niciun sector. Cereți administratorului să le bifeze în „Drepturi operatori”.", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
            }
        } else if (seIncarca) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(50.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF673AB7), strokeWidth = 5.dp)
                }
            }
        } else if (loturiActiveInLucru.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))) {
                    Text(text = "⚠️ Nu există loturi active 'In Lucru' lansate în fabrică.", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
                }
            }
        }

        if (!seIncarca && sectoare.isNotEmpty() && loturiActiveInLucru.isNotEmpty() && loturiSector.isEmpty()) {
            item { Text("Niciun produs în lucru nu are repere în acest sector.", fontSize = 14.sp, color = Color.Gray) }
        }

        // --- STRUCTURĂ LOTURI ACTIVE ---
        if (!seIncarca) items(comuneAfisate) { grup ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().background(Color(0xFFFFF3E0), RoundedCornerShape(8.dp)).padding(8.dp)) {
                        Text(text = grup.titlu.uppercase(), fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFFE65100), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    TitluSectorRepere("Atelier0")
                    grup.repere.forEach { CasetaReper(it) }
                }
            }
        }
        if (!seIncarca && sectoare.isNotEmpty()) items(loturiCuRepere) { lot ->
            val modelId = lot["modelId"]?.toString() ?: ""
            val modelNume = lot["modelNume"]?.toString() ?: "Scaun"
            val retetaBOM = lot["retetaBOM"] as? List<*> ?: listOf<Any>()

            // Separarea inteligentă a reperelor din rețetă pe cele două secții principale
            val subansambleAtelier2 = retetaBOM.map { (it as? Map<String, Any>) ?: emptyMap() }.filter { it["atelierAsociat"]?.toString() == "Atelier2" }

            val componenteAtelier4 = retetaBOM.map { (it as? Map<String, Any>) ?: emptyMap() }.filter {
                it["atelierAsociat"]?.toString() == "Atelier4" ||
                        it["atelierAsociat"]?.toString() == "Atelier2" ||
                        (it["atelierAsociat"]?.toString() in listOf("Atelier0", "Atelier1", "Atelier3") && (it["subansambluDestinatie"]?.toString() ?: "").isEmpty() && ((it["subansambleList"] as? List<*>)?.isEmpty() ?: true))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Header Lot Unificat
                    Box(modifier = Modifier.fillMaxWidth().background(Color(0xFFF3E5F5), RoundedCornerShape(8.dp)).padding(8.dp)) {
                        Text(text = "PRODUS: ${modelNume.uppercase()}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF4A148C), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // ================= ATELIERELE 0, 1 ȘI 3: PE REPERE ȘI FAZE =================
                    listOf("Atelier0", "Atelier1", "Atelier3").filter { it in sectoareAfisate }.forEach { cod ->
                        val repere = remember(lot, listaStocuriFaze, raportari, repereComune, cod) {
                            repereDeLucrat(lot, cod, listaStocuriFaze, raportari).let { if (cod == "Atelier0") faraComune(modelId, it, repereComune) else it }
                        }
                        if (repere.isNotEmpty()) {
                            TitluSectorRepere(cod)
                            repere.forEach { CasetaReper(it) }
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }

                    // ================= ATELIERUL 2 (MONTAJ AGREGATE) =================
                    if ("Atelier2" in sectoareAfisate && subansambleAtelier2.isNotEmpty()) {
                        Text(text = "🛠️ ATELIER 2 • CAPACITATE MAXIMĂ ASAMBLARE AGREGATE:", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF37474F))
                        Spacer(modifier = Modifier.height(8.dp))

                        if (subansambleAtelier2.isEmpty()) {
                            Text(text = "   • Nu sunt definite subansamble în Nomenclatorul BOM pentru acest scaun.", fontSize = 13.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 12.dp))
                        } else {
                            val limiteAgregateDedicat = mutableMapOf<String, Int>()
                            val detaliiPiese = mutableMapOf<String, List<String>>()
                            val consumPartajatPerSubansamblu = mutableMapOf<String, Map<String, Int>>()
                            val stocPieseComunePeRaft = mutableMapOf<String, Int>()

                            for (subansamblu in subansambleAtelier2) {
                                val idAgregat = subansamblu["reperId"]?.toString() ?: ""

                                // Mapare piese din rețetă asociate acestui subansamblu (Fie prin text simplu, fie în listă)
                                val pieseAsociate = retetaBOM.map { (it as? Map<String, Any>) ?: emptyMap() }
                                    .filter { piesa ->
                                        val atelierOk = piesa["atelierAsociat"]?.toString() in listOf("Atelier0", "Atelier1", "Atelier3")
                                        val destinatieSimpla = piesa["subansambluDestinatie"]?.toString() ?: ""
                                        val listaDestinatiiDinCloud = (piesa["subansambleList"] as? List<*>)?.map { it.toString().trim().lowercase() } ?: emptyList()
                                        val listaDestinatiiDinString = destinatieSimpla.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

                                        atelierOk && (listaDestinatiiDinCloud.contains(idAgregat.lowercase()) || listaDestinatiiDinString.contains(idAgregat.lowercase()))
                                    }

                                var limitaDinPieseDedicate = if (pieseAsociate.isEmpty()) 0 else Int.MAX_VALUE
                                val detaliiTemporare = mutableListOf<String>()
                                val hartaConsumPieseMecanice = mutableMapOf<String, Int>()

                                for (piesaBruta in pieseAsociate) {
                                    val codBrut = piesaBruta["reperId"]?.toString() ?: ""
                                    val numeBrut = piesaBruta["denumirePiesa"]?.toString() ?: codBrut
                                    val necesar = necesarPerAgregat(piesaBruta, idAgregat)

                                    val atelierPiesa = piesaBruta["atelierAsociat"]?.toString() ?: "Atelier1"
                                    val cantRaft = stocPeRaft(listaStocuriFaze, codBrut, atelierPiesa, modelId)

                                    // O piesă este considerată comună/partajată dacă se duce către mai multe subansamble
                                    val destinatieSimplaPiesa = piesaBruta["subansambluDestinatie"]?.toString() ?: ""
                                    val listaDestinatiiPiesa = (piesaBruta["subansambleList"] as? List<*>)?.map { it.toString().trim() } ?: emptyList()
                                    val estePiesaPartajataGlobal = listaDestinatiiPiesa.size > 1 || destinatieSimplaPiesa.contains(",")
                                    if (estePiesaPartajataGlobal) {
                                        stocPieseComunePeRaft[codBrut] = cantRaft
                                        hartaConsumPieseMecanice[codBrut] = necesar
                                    } else {
                                        val maxPosibilDedicat = cantRaft.coerceAtLeast(0) / necesar
                                        limitaDinPieseDedicate = min(limitaDinPieseDedicate, maxPosibilDedicat)
                                        detaliiTemporare.add("      ▪ $numeBrut: $cantRaft buc pe raft ➔ Suficient pentru $maxPosibilDedicat unități")
                                    }
                                }
                                limiteAgregateDedicat[idAgregat] = if (limitaDinPieseDedicate == Int.MAX_VALUE) 999999 else limitaDinPieseDedicate
                                detaliiPiese[idAgregat] = detaliiTemporare
                                consumPartajatPerSubansamblu[idAgregat] = hartaConsumPieseMecanice
                            }
    // --- ALOCARE DINAMICĂ LIVE (ECHILIBRARE PE STOCURI COMUNE) ---
                            val capacitatiAgregateFinale = mutableMapOf<String, Int>()
                            for (sub in subansambleAtelier2) {
                                capacitatiAgregateFinale[sub["reperId"]?.toString() ?: ""] = 0
                            }
                            var saEfectuatOAsamblareNoua = true
                            while (saEfectuatOAsamblareNoua) {
                                saEfectuatOAsamblareNoua = false
                                for (subansamblu in subansambleAtelier2) {
                                    val idAgregat = subansamblu["reperId"]?.toString() ?: ""
                                    val limitaDedicata = limiteAgregateDedicat[idAgregat] ?: 0
                                    val curentAsamblat = capacitatiAgregateFinale[idAgregat] ?: 0
                                    if (curentAsamblat < limitaDedicata) {
                                        val hartaConsumPiesePartajate = consumPartajatPerSubansamblu[idAgregat] ?: emptyMap()
                                        var areToatePieselePartajatePeStoc = true
                                        for ((codPiesaPartajata, necesarUnitate) in hartaConsumPiesePartajate) {
                                            val stocRamasPeRaft = stocPieseComunePeRaft[codPiesaPartajata] ?: 0
                                            if (stocRamasPeRaft < necesarUnitate) {
                                                areToatePieselePartajatePeStoc = false
                                            }
                                        }
                                        if (areToatePieselePartajatePeStoc) {
    // Scădem stocul în mod dinamic pentru piesa partajată
                                            for ((codPiesaPartajata, necesarUnitate) in hartaConsumPiesePartajate) {
                                                val stocActual = stocPieseComunePeRaft[codPiesaPartajata] ?: 0
                                                stocPieseComunePeRaft[codPiesaPartajata] = stocActual - necesarUnitate
                                            }
                                            capacitatiAgregateFinale[idAgregat] = curentAsamblat + 1
                                            saEfectuatOAsamblareNoua = true
                                        }
                                    }
                                }
                            }
                            fun tintaAgregat(sub: Map<String, Any>) = ((lot["cantitateScaune"] as? Number)?.toInt() ?: 0) * ((sub["cantitateNecesara"] as? Number)?.toInt() ?: 1)
                            fun realizatAgregat(sub: Map<String, Any>) = realizatDeLaLansare(lot, sub["reperId"]?.toString() ?: "", "Atelier2", raportari)
                            for (subansamblu in subansambleAtelier2.dupaRamas { tintaAgregat(it) - realizatAgregat(it) }) {
                                val idAgregat = subansamblu["reperId"]?.toString() ?: ""
                                val numeAgregat = subansamblu["denumirePiesa"]?.toString() ?: idAgregat
                                val capacitateAgregatCalculata = capacitatiAgregateFinale[idAgregat] ?: 0
                                val detaliiAfisajLiniiLucru = detaliiPiese[idAgregat]?.toMutableList() ?: mutableListOf()
                                val hartaConsumPartajat = consumPartajatPerSubansamblu[idAgregat] ?: emptyMap()
                                for (codPiesaPartajata in hartaConsumPartajat.keys) {
                                    val piesaInfoBOM = retetaBOM
                                        .map { (it as? Map<*, *>) ?: emptyMap<Any, Any>() }
                                        .firstOrNull { it["reperId"]?.toString() == codPiesaPartajata }
                                    val numePiesaPartajata = piesaInfoBOM?.get("denumirePiesa")?.toString() ?: codPiesaPartajata
                                    val stocRamasDupaImpartire = stocPieseComunePeRaft[codPiesaPartajata] ?: 0
                                    detaliiAfisajLiniiLucru.add("      🔗 $numePiesaPartajata (Piesă Comună) Alocare dinamică live | Rămășiță raft: $stocRamasDupaImpartire buc")
                                }
                                detaliiAfisajLiniiLucru.add("      " + textPlan(tintaAgregat(subansamblu), realizatAgregat(subansamblu)))
                                CasetaCapacitateVizuala(
                                    titruComponenta = numeAgregat,
                                    capacitate = capacitateAgregatCalculata,
                                    detaliiLinii = detaliiAfisajLiniiLucru,
                                    etichetaUnitate = "AGREGATE"
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // ================= ATELIERUL 4 (AMBALARE & PRODUS FINIT) =================
                    if ("Atelier4" in sectoareAfisate) {
                        Text(text = "📦 SECTIA 4 • CAPACITATE PREDICTIVĂ FINISARE & AMBALARE (PRODUS FINIT):", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF004D40))
                        Spacer(modifier = Modifier.height(8.dp))
                        if (componenteAtelier4.isEmpty()) {
                            Text(text = "   • Nu sunt configurate elemente finale de asamblare în nomenclator.", fontSize = 13.sp, color = Color.Gray)
                        } else {
                            var capacitateScaunFinit = Int.MAX_VALUE
                            val detaliiScaunFinit = mutableListOf<String>()

                            for (reperFinal in componenteAtelier4) {
                                val codFinal = reperFinal["reperId"]?.toString() ?: ""
                                val numeFinal = reperFinal["denumirePiesa"]?.toString() ?: codFinal
                                val atelierProvenienta = reperFinal["atelierAsociat"]?.toString() ?: "Atelier4"
                                val necesarScaun = (reperFinal["cantitateNecesara"] as? Long)?.toInt() ?: 1
                                val cantRaftFinal = stocPeRaft(listaStocuriFaze, codFinal, atelierProvenienta, modelId)
                                val maxScaunePosibile = cantRaftFinal.coerceAtLeast(0) / necesarScaun.coerceAtLeast(1)
                                capacitateScaunFinit = min(capacitateScaunFinit, maxScaunePosibile)
                                val etichetaTipSectie = when (atelierProvenienta) {
                                    "Atelier2" -> "Stoc Subansamble Sectia 2"
                                    "Atelier1" -> "Stoc Direct din Debitari Secția 1"
                                    "Atelier3" -> "Stoc Direct din Finisaj Secția 3"
                                    "Atelier0" -> "Stoc Direct din Prelucrare Secția 0"
                                    else -> "Stoc Accesorii Sectia 4"
                                }
                                detaliiScaunFinit.add("      ▪ $numeFinal ($etichetaTipSectie): $cantRaftFinal buc existente ➔ Suficient pentru $maxScaunePosibile scaune")
                            }
                            if (capacitateScaunFinit == Int.MAX_VALUE) capacitateScaunFinit = 0
                            detaliiScaunFinit.add("      " + textPlan((lot["cantitateScaune"] as? Number)?.toInt() ?: 0, realizatDeLaLansare(lot, modelId, lot["atelierAsociat"]?.toString() ?: "Atelier4", raportari)))
                            CasetaCapacitateVizuala(
                                titruComponenta = "Scaun Complet Finisat, Tapițat și Ambalat",
                                capacitate = capacitateScaunFinit,
                                detaliiLinii = detaliiScaunFinit,
                                etichetaUnitate = "SCAUNE FINITE",
                                esteSectieFinala = true
                            )
                        }
                    }
                }
            }
        }
    }
}
// Câte bucăți dintr-o piesă intră într-un agregat. O piesă dedicată merge toată în agregatul ei;
// una comună folosește cantitatea pe agregat din Nomenclator sau, dacă lipsește, se împarte egal.
internal fun necesarPerAgregat(piesa: Map<String, Any>, idAgregat: String): Int {
    val totalPeScaun = ((piesa["cantitateNecesara"] as? Number)?.toInt() ?: 1).coerceAtLeast(1)
    val destinatii = (piesa["subansambleList"] as? List<*>)?.map { it.toString().trim() }?.filter { it.isNotEmpty() }
        ?.takeIf { it.isNotEmpty() }
        ?: (piesa["subansambluDestinatie"]?.toString() ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }
    if (destinatii.size <= 1) return totalPeScaun

    val configurat = (piesa["cantitatiSubansamble"] as? Map<*, *>)?.entries
        ?.firstOrNull { it.key?.toString()?.trim().equals(idAgregat.trim(), ignoreCase = true) }
        ?.let { (it.value as? Number)?.toInt() } ?: 0
    return if (configurat > 0) configurat else (totalPeScaun / destinatii.size).coerceAtLeast(1)
}

// Stocul piesei în atelierul din care provine, inclusiv varianta separată pe produs și cea veche, fără atelier în cod
internal fun stocPeRaft(stocuri: List<Map<String, Any>>, reperId: String, atelier: String, modelId: String): Int =
    listOf("${reperId}_$atelier", "${reperId}_${modelId}_$atelier", reperId)
        .firstNotNullOfOrNull { id -> stocuri.find { it["idDoc"]?.toString() == id }?.get("stocDisponibil") as? Long }
        ?.toInt() ?: 0

@Composable
private fun TitluSectorRepere(cod: String) {
    val pictograma = when (cod) { "Atelier0" -> "🪚"; "Atelier1" -> "🖨️"; else -> "🎨" }
    Text(
        text = "$pictograma ${cod.replace("Atelier", "ATELIER ")} • ${SECTOARE_FABRICA.first { it.first == cod }.second.uppercase()} – CE SE POATE LUCRA:",
        fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF37474F),
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
fun CasetaCapacitateVizuala(
    titruComponenta: String,
    capacitate: Int,
    detaliiLinii: List<String>,

    etichetaUnitate: String,
    esteSectieFinala: Boolean = false
) {
    val culoareFundal = if (capacitate > 0) {
        if (esteSectieFinala) Color(0xFFE0F2F1) else Color(0xFFECEFF1)
    } else {
        Color(0xFFFFEBEE)
    }
    val culoareInsigna = if (capacitate > 0) {
        if (esteSectieFinala) Color(0xFF00796B) else Color(0xFF455A64)
    } else {
        Color(0xFFD32F2F)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = culoareFundal)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, culoareInsigna.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = titruComponenta,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.5.sp,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .background(culoareInsigna, RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "$capacitate $etichetaUnitate",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))
            Spacer(modifier = Modifier.height(8.dp))
            detaliiLinii.forEach { linie ->
                Text(
                    text = linie,
                    fontSize = 12.sp,
                    color = Color(0xFF424242),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

        }
    }
}