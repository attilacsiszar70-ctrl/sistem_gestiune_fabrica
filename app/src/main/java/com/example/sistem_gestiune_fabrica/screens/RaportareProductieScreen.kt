package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone


/** Puneți true când există repere comune: reapar butoanele „Repere din comenzi” / „Repere comune” la Atelierul 0. */
private const val AFISEAZA_REPERE_COMUNE = false

data class TotalizarePiesaStatus(
    val reperId: String,
    val denumirePiesa: String,
    val tintaPlan: Int,
    val realizat: Int,
    val ramas: Int,
    val procent: Float,
    val atelierAsociat: String,
    val modelNume: String,
    val stocPeRaft: Int = 0,
    val idDocStoc: String,
    val retetaBOM: List<Any>,
    val fazaPrelucrare: String = "",
    val modelId: String = "",
    val stocSeparatPerProdus: Boolean = false,
    val fazaAnterioaraId: String = "", // faza al cărei stoc se consumă
    val reperParinte: String = "",
    val denumireParinte: String = "",
    val ordineFaza: Int = 1,
    val esteFazaIntermediara: Boolean = false,
    val neconforme: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaportareProductieScreen(
    firestore: FirebaseFirestore,
    atelierInitialCod: String,
    userData: Map<String, Any>,
    onBackClick: () -> Unit
) {
    val usernameCurent = userData["username"]?.toString() ?: "unknown"
    val drepturiAteliere = userData["drepturiAteliere"] as? Map<String, Any> ?: emptyMap()
    val drepturiFerestre = userData["drepturiFerestre"] as? Map<String, Any> ?: emptyMap()
    val esteDoarCitire = drepturiFerestre["doar_citire"] == true || drepturiFerestre["doar_citire"]?.toString() == "true"
    val functieUserText = userData["functie"]?.toString() ?: "Operator"
    val esteSefSauAdmin = functieUserText.uppercase().contains("ADMIN") || functieUserText.uppercase().contains("MAISTRU")

    val ateliereUtilizator = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4").filter {
        esteSefSauAdmin || esteDoarCitire || drepturiAteliere[it] == true || drepturiAteliere[it]?.toString() == "true"
    }
    var codAtelierSelectat by remember { mutableStateOf(atelierInitialCod) }
    var listaComenziActive by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var listaStocuriFaze by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var istoricRaportariPersonale by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    var piesaSelectataCheieUnique by remember { mutableStateOf("") }
    var cantitateNouaText by remember { mutableStateOf("") }
    var neconformeText by remember { mutableStateOf("") }
    var motivNeconformText by remember { mutableStateOf("") }

    // --- CĂUTARE ȘI FILTRE INTELIGENTE PENTRU RAPIDITATE ---
    var textCautarePiesa by remember { mutableStateOf("") }
    var filtruModelSelectat by remember { mutableStateOf("TOATE") } // Filtru pe model/scaun
    var filtruIstoricPerioada by remember { mutableStateOf("ASTAZI") } // "ASTAZI", "ULTIMELE_3_ZILE", "SAPTAMANA", "TOATE"

    var tabSelectatAtelier0 by remember { mutableStateOf("LOTURI") }
    var denumireReperGenericText by remember { mutableStateOf("") }
    var fazaGenericaText by remember { mutableStateOf("") }
    var cantitateGenericaText by remember { mutableStateOf("") }

    var esteModEditareRaport by remember { mutableStateOf(false) }
    var idRaportEditat by remember { mutableStateOf("") }
    var cantitateRaportataAnterior by remember { mutableStateOf(0) }
    var neconformeAnterior by remember { mutableStateOf(0) }
    var stocFazaConsumatAnterior by remember { mutableStateOf("") } // stocul de fază consumat de raportul corectat

    var mesajStatus by remember { mutableStateOf("") }
    var seIncarca by remember { mutableStateOf(false) }
    val listState = rememberLazyListState() // 💡 Reține poziția de scroll a listei
    val coroutineScope = rememberCoroutineScope() // 💡 Necesar pentru a rula animația de scroll

    LaunchedEffect(Unit) {
        firestore.collection("comenzi_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) listaComenziActive = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
        }
        firestore.collection("stocuri_faze").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) listaStocuriFaze = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
        }
        firestore.collection("istoric_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                istoricRaportariPersonale = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
                    .sortedByDescending { (it["timestamp"] as? Long) ?: 0L }
            }
        }
    }

    val pieseTotalizateAfisate = remember(listaComenziActive, listaStocuriFaze, ateliereUtilizator, istoricRaportariPersonale) {
        val matrixFlux = mutableListOf<TotalizarePiesaStatus>()

        listaComenziActive.forEach { comanda ->
            val starePlan = comanda["stare"]?.toString() ?: "In Lucru"
            if (starePlan == "In Lucru") {
                val cantitateScauneFinale = (comanda["cantitateScaune"] as? Long)?.toInt() ?: 0
                val modelNumeScaun = comanda["modelNume"]?.toString() ?: "Scaun"
                val retetaBOM = comanda["retetaBOM"] as? List<Any> ?: emptyList()
                val timestampLansareComanda = (comanda["timestampLansare"] as? Long) ?: 0L

                extindeRetetaCuFaze(retetaBOM).forEach { comp ->
                    val reperId = comp["reperId"]?.toString() ?: ""
                    val denumirePiesa = comp["denumirePiesa"]?.toString() ?: reperId.uppercase()
                    val rawAtelierPiesa = comp["atelierAsociat"]?.toString() ?: "Atelier1"
                    // Normalizăm dacă este AtelierO (litera O) în loc de Atelier0 (cifra 0)
                    val atelierPiesa = if (rawAtelierPiesa.equals("AtelierO", ignoreCase = true)) "Atelier0" else rawAtelierPiesa
                    val cantitateNecesaraPerScaun = (comp["cantitateNecesara"] as? Long)?.toInt() ?: 1

                    val tintaTotalaPiesa = cantitateScauneFinale * cantitateNecesaraPerScaun

                    val fazaPrelucrareInBom = comp["fazaPrelucrare"]?.toString() ?: ""

                    val areDreptPeAtelier = ateliereUtilizator.any { it.equals(atelierPiesa, ignoreCase = true) || (atelierPiesa == "Atelier0" && it.equals("AtelierO", ignoreCase = true)) }
                    if (areDreptPeAtelier && reperId.isNotEmpty()) {
                        // Verificăm dacă produsul are activată opțiunea de stoc separat per produs
                        val stocSeparatPerProdus = comanda["stocSeparatPerProdus"] as? Boolean ?: false
                        val modelIdCurent = comanda["modelId"]?.toString() ?: ""
                        // Dacă stoc separat este activ, includem modelId în idDocStoc pentru trasabilitate
                        val idDocStoc = if (stocSeparatPerProdus && modelIdCurent.isNotEmpty()) {
                            "${reperId}_${modelIdCurent}_$atelierPiesa"
                        } else {
                            "${reperId}_$atelierPiesa"
                        }

                        // Realizările se cumulează strict de la momentul lansării lotului curent și per model
                        val raportariPiesa = istoricRaportariPersonale
                            .filter {
                                it["articolId"]?.toString() == reperId &&
                                it["atelier"]?.toString() == atelierPiesa &&
                                (modelIdCurent.isEmpty() || it["modelId"]?.toString() == modelIdCurent || it["modelNumeScaun"]?.toString()?.equals(modelNumeScaun.split("(").first().trim(), ignoreCase = true) == true) &&
                                ((it["timestamp"] as? Long) ?: 0L) >= timestampLansareComanda
                            }
                        val realizatCumulatIstoric = raportariPiesa.sumOf { (it["cantitateOk"] as? Long)?.toInt() ?: 0 }

                        // Căutăm stocul căutând după idDocStoc, reperId, sau variantele cu modelId
                        val stocFizicActualInDepozit = ((listaStocuriFaze.find { it["idDoc"] == idDocStoc }?.get("stocDisponibil") as? Long)?.toInt()
                            ?: (listaStocuriFaze.find { it["idDoc"] == "${reperId}_Atelier3" }?.get("stocDisponibil") as? Long)?.toInt()
                            ?: (listaStocuriFaze.find { it["idDoc"] == "${reperId}_${modelIdCurent}_Atelier3" }?.get("stocDisponibil") as? Long)?.toInt()
                            ?: (listaStocuriFaze.find { it["idDoc"] == reperId }?.get("stocDisponibil") as? Long)?.toInt()) ?: 0

                        // NOTĂ: Am eliminat adăugarea automată a stocului din Atelier 0 în Atelier 3,
                        // astfel încât stocul de pe raft din Atelier 3 să reflecte exclusiv piesele raportate direct în Atelier 3,
                        // fără a se amesteca sau a fi suprascris de stocurile brute din Atelier 0.

                        val ramas = (tintaTotalaPiesa - realizatCumulatIstoric).coerceAtLeast(0)
                        val procent = if (tintaTotalaPiesa > 0) (realizatCumulatIstoric.toFloat() / tintaTotalaPiesa * 100).coerceAtMost(100f) else 0f

                        matrixFlux.add(
                            TotalizarePiesaStatus(
                                reperId = reperId,
                                denumirePiesa = denumirePiesa,
                                tintaPlan = tintaTotalaPiesa,
                                realizat = realizatCumulatIstoric,
                                ramas = ramas,
                                procent = procent,
                                atelierAsociat = atelierPiesa,
                                modelNume = modelNumeScaun,
                                stocPeRaft = stocFizicActualInDepozit,
                                idDocStoc = idDocStoc,
                                retetaBOM = retetaBOM,
                                fazaPrelucrare = fazaPrelucrareInBom,
                                modelId = modelIdCurent,
                                stocSeparatPerProdus = stocSeparatPerProdus,
                                fazaAnterioaraId = comp["fazaAnterioaraId"]?.toString() ?: "",
                                reperParinte = comp["reperParinte"]?.toString() ?: "",
                                denumireParinte = comp["denumireParinte"]?.toString() ?: "",
                                ordineFaza = comp["ordineFaza"] as? Int ?: 1,
                                esteFazaIntermediara = comp["esteFazaIntermediara"] == true,
                                neconforme = raportariPiesa.sumOf { cantitateNeconforma(it) }
                            )
                        )
                    }
                }

                val atelierFinalScaun = comanda["atelierAsociat"]?.toString() ?: "Atelier4"
                val modelIdScaun = comanda["modelId"]?.toString() ?: ""
                val stocSeparatPerProdusScaun = comanda["stocSeparatPerProdus"] as? Boolean ?: false
                if (ateliereUtilizator.contains(atelierFinalScaun) && modelIdScaun.isNotEmpty()) {
                    val idDocStoc = "${modelIdScaun}_$atelierFinalScaun"

                    // Realizările produsului finit se cumulează de la momentul lansării lotului curent
                    val raportariScaune = istoricRaportariPersonale
                        .filter {
                            it["articolId"]?.toString() == modelIdScaun &&
                            it["atelier"]?.toString() == atelierFinalScaun &&
                            ((it["timestamp"] as? Long) ?: 0L) >= timestampLansareComanda
                        }
                    val realizatScauneIstoric = raportariScaune.sumOf { (it["cantitateOk"] as? Long)?.toInt() ?: 0 }

                    val stocFizicScauneMags = (listaStocuriFaze.find { it["idDoc"] == idDocStoc }?.get("stocDisponibil") as? Long)?.toInt() ?: 0

                    val ramas = (cantitateScauneFinale - realizatScauneIstoric).coerceAtLeast(0)
                    val procent = if (cantitateScauneFinale > 0) (realizatScauneIstoric.toFloat() / cantitateScauneFinale * 100).coerceAtMost(100f) else 0f

                    matrixFlux.add(
                        TotalizarePiesaStatus(
                            reperId = modelIdScaun,
                            denumirePiesa = "Scaun Complet Ambalat",
                            tintaPlan = cantitateScauneFinale,
                            realizat = realizatScauneIstoric,
                            ramas = ramas,
                            procent = procent,
                            atelierAsociat = atelierFinalScaun,
                            modelNume = modelNumeScaun,
                            stocPeRaft = stocFizicScauneMags,
                            idDocStoc = idDocStoc,
                            retetaBOM = retetaBOM, // ATRIBUIT CORECT: Pasăm rețeta completă și la nivelul produsului finit
                            modelId = modelIdScaun,
                            stocSeparatPerProdus = stocSeparatPerProdusScaun,
                            neconforme = raportariScaune.sumOf { cantitateNeconforma(it) }
                        )
                    )
                }
            }
        }

        // --- CUMULARE AUTOMATĂ REPERE IDENTICE DIN ATELIERUL 0 (STOC COMUN DEBITARE / PRELUCRARE BRUTĂ) ---
        val pieseAtelier0 = matrixFlux.filter { it.atelierAsociat.equals("Atelier0", ignoreCase = true) }
        val altePiese = matrixFlux.filter { !it.atelierAsociat.equals("Atelier0", ignoreCase = true) }

        val pieseAtelier0Agregate = pieseAtelier0.groupBy { it.reperId.trim().lowercase() }.map { (reperIdCheie, listaGrup) ->
            if (listaGrup.size == 1) {
                listaGrup.first()
            } else {
                val primaPiesa = listaGrup.first()
                val tintaTotala = listaGrup.sumOf { it.tintaPlan }

                // Cel mai vechi timestamp de lansare dintre comenzile active ce conțin acest reper comun
                val timestampMinLansare = listaComenziActive
                    .filter { (it["stare"]?.toString() ?: "In Lucru") == "In Lucru" }
                    .filter { cmd ->
                        extindeRetetaCuFaze(cmd["retetaBOM"] as? List<*>).any { b -> b["reperId"]?.toString()?.trim()?.equals(reperIdCheie, ignoreCase = true) == true }
                    }
                    .mapNotNull { (it["timestampLansare"] as? Long) }
                    .minOrNull() ?: 0L

                val raportariGrup = istoricRaportariPersonale
                    .filter {
                        it["articolId"]?.toString()?.trim()?.equals(reperIdCheie, ignoreCase = true) == true &&
                        it["atelier"]?.toString()?.equals("Atelier0", ignoreCase = true) == true &&
                        ((it["timestamp"] as? Long) ?: 0L) >= timestampMinLansare
                    }
                val realizatTotal = raportariGrup.sumOf { (it["cantitateOk"] as? Long)?.toInt() ?: 0 }

                val ramasTotal = (tintaTotala - realizatTotal).coerceAtLeast(0)
                val procentTotal = if (tintaTotala > 0) (realizatTotal.toFloat() / tintaTotala * 100).coerceAtMost(100f) else 0f

                val modeleDistincte = listaGrup.map { it.modelNume.split("(").first().trim() }.distinct()
                val modelNumeComun = "COMUN: " + modeleDistincte.joinToString(", ")

                val toateRetetele = listaGrup.flatMap { it.retetaBOM }.distinct()
                val toateFazele = listaGrup
                    .map { it.fazaPrelucrare }
                    .filter { it.isNotBlank() }
                    .flatMap { it.split(",", ";").map { f -> f.trim() } }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")

                TotalizarePiesaStatus(
                    reperId = primaPiesa.reperId,
                    denumirePiesa = primaPiesa.denumirePiesa,
                    tintaPlan = tintaTotala,
                    realizat = realizatTotal,
                    ramas = ramasTotal,
                    procent = procentTotal,
                    atelierAsociat = "Atelier0",
                    modelNume = modelNumeComun,
                    stocPeRaft = primaPiesa.stocPeRaft,
                    idDocStoc = "${primaPiesa.reperId}_Atelier0",
                    retetaBOM = toateRetetele,
                    fazaPrelucrare = toateFazele,
                    modelId = "",
                    stocSeparatPerProdus = false,
                    fazaAnterioaraId = listaGrup.firstOrNull { it.fazaAnterioaraId.isNotEmpty() }?.fazaAnterioaraId ?: "",
                    reperParinte = listaGrup.firstOrNull { it.reperParinte.isNotEmpty() }?.reperParinte ?: "",
                    denumireParinte = listaGrup.firstOrNull { it.reperParinte.isNotEmpty() }?.denumireParinte ?: "",
                    ordineFaza = listaGrup.maxOf { it.ordineFaza },
                    esteFazaIntermediara = primaPiesa.esteFazaIntermediara,
                    neconforme = raportariGrup.sumOf { cantitateNeconforma(it) }
                )
            }
        }

        pieseAtelier0Agregate + altePiese
    }

    val afiseazaPieseLoturi = tabSelectatAtelier0 == "LOTURI" || !ateliereUtilizator.contains("Atelier0")

    val listaPieseFiltrate = remember(pieseTotalizateAfisate, textCautarePiesa, filtruModelSelectat, afiseazaPieseLoturi) {
        if (!afiseazaPieseLoturi) return@remember emptyList<TotalizarePiesaStatus>()

        pieseTotalizateAfisate.filter { p ->
            val sePotrivesteModel = (filtruModelSelectat == "TOATE") || p.modelNume.contains(filtruModelSelectat, ignoreCase = true)
            val sePotrivesteText = textCautarePiesa.isBlank() ||
                    p.denumirePiesa.contains(textCautarePiesa, ignoreCase = true) ||
                    p.reperId.contains(textCautarePiesa, ignoreCase = true)

            sePotrivesteModel && sePotrivesteText
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp) // Asigură margini libere pentru ecranele curbate / rotunjite
    ) {
        // --- ZONĂ FIXĂ (NU SCROLLABILĂ) ---
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Raportare Schimb Live", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Cont activ: $usernameCurent pe sectoarele $ateliereUtilizator", fontSize = 11.sp, color = Color.Gray)
            }

            if (mesajStatus.isNotEmpty()) {
                Text(text = mesajStatus, color = Color(0xFF198754), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }

            // --- SELECTOR TAB-URI PENTRU ATELIERUL 0: LOTURI vs. SEMIFABRICATE COMUNE ---
            if (AFISEAZA_REPERE_COMUNE && ateliereUtilizator.contains("Atelier0")) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { tabSelectatAtelier0 = "LOTURI" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tabSelectatAtelier0 == "LOTURI") MaterialTheme.colorScheme.primary else Color(0xFFE9ECEF),
                            contentColor = if (tabSelectatAtelier0 == "LOTURI") Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(35.dp)
                    ) {
                        Text("📋 REPERE DIN COMENZI", fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1,)
                    }
                    Button(
                        onClick = { tabSelectatAtelier0 = "COMUNE" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tabSelectatAtelier0 == "COMUNE") Color(0xFFE65100) else Color(0xFFE9ECEF),
                            contentColor = if (tabSelectatAtelier0 == "COMUNE") Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(35.dp)
                    ) {
                        Text("🪵 REPERE COMUNE", fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }

            // --- FILTRE INTELIGENTE ȘI BARA DE CĂUTARE RAPIDĂ ---
            if (afiseazaPieseLoturi) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 1. Căutare instant după orice literă/cuvânt
                    CautareCompacta(textCautarePiesa) { textCautarePiesa = it }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2. Filtru rapid pe Model / Comandă
                    val modeleDisponibile = remember(pieseTotalizateAfisate) {
                        pieseTotalizateAfisate.map { it.modelNume.split("(").first().trim() }.distinct()
                    }

                    if (modeleDisponibile.size > 1) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                modifier = Modifier.height(32.dp), // fără spațiul de 48 dp rezervat implicit în jurul butonului
                                selected = filtruModelSelectat == "TOATE",
                                onClick = { filtruModelSelectat = "TOATE" },
                                label = { Text("TOATE PRODUSELE", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            )
                            modeleDisponibile.forEach { modelNumeClean ->
                                FilterChip(
                                    modifier = Modifier.height(32.dp),
                                    selected = filtruModelSelectat == modelNumeClean,
                                    onClick = { filtruModelSelectat = modelNumeClean },
                                    label = { Text(numeProdusScurt(modelNumeClean).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- ZONĂ SCROLLABILĂ ---
        LazyColumn(
            state = listState, // 💡 OBLIGATORIU: Îi dăm listei statul controlabil de scroll
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (tabSelectatAtelier0 == "COMUNE" && ateliereUtilizator.contains("Atelier0")) {
            val catalogPieseComune = run {
                val docComune = listaComenziActive.find { it["modelId"]?.toString() == "semifabricate_comune" }
                val bomComune = (docComune?.get("retetaBOM") as? List<*>) ?: emptyList<Any>()
                bomComune.mapNotNull { it as? Map<*, *> }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFFFB74D))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("🪵 RAPORTARE SEMIFABRICAT COMUN (FAZA 1)", fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color(0xFFE65100))
                        Text("Alegeți piesa definită în Nomenclator și introduceți cantitatea:", fontSize = 11.sp, color = Color.DarkGray)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (catalogPieseComune.isNotEmpty()) {
                            Text("ALEGE PIESA DIN CATALOG:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            Spacer(modifier = Modifier.height(8.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                catalogPieseComune.forEach { pCom ->
                                    val dNume = pCom["denumirePiesa"]?.toString() ?: ""
                                    val fFaza = pCom["fazaPrelucrare"]?.toString() ?: ""
                                    val esteSelectat = (denumireReperGenericText == dNume)
                                    Button(
                                        onClick = {
                                            denumireReperGenericText = dNume
                                            if (fFaza.isNotEmpty()) fazaGenericaText = fFaza
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (esteSelectat) Color(0xFFE65100) else Color.White,
                                            contentColor = if (esteSelectat) Color.White else Color.Black
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFB74D)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier.height(42.dp)
                                    ) {
                                        Text(text = dNume, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        } else {
                            Text("ℹ️ Adăugați piese comune în Nomenclator la modelul '🪵 SEMIFABRICATE COMUNE'", fontSize = 12.sp, color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        if (denumireReperGenericText.isNotEmpty()) {
                            Text("Piesă selectată: $denumireReperGenericText", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color(0xFFE65100))
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        OutlinedTextField(
                            value = cantitateGenericaText,
                            onValueChange = { cantitateGenericaText = it },
                            label = { Text("Cantitate realizată (bucăți)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val qty = cantitateGenericaText.toIntOrNull() ?: 0
                                val denumire = denumireReperGenericText.trim()
                                val faza = fazaGenericaText.trim().ifEmpty { "Prelucrare Faza 1" }
                                if (denumire.isEmpty() || qty <= 0) {
                                    mesajStatus = "Selectați o piesă și introduceți cantitatea!"
                                    return@Button
                                }
                                seIncarca = true
                                val idGeneric = denumire.lowercase().replace(" ", "_").replace("-", "_")
                                val docIdProd = "generic_${usernameCurent}_${System.currentTimeMillis()}"
                                val idDocStocGeneric = "${idGeneric}_Atelier0"

                                val fisaRaport = mapOf(
                                    "articolId" to idGeneric,
                                    "denumirePiesa" to denumire,
                                    "cantitateOk" to qty,
                                    "operator" to usernameCurent,
                                    "atelier" to "Atelier0",
                                    "numarOrdineFaza" to 1,
                                    "numeFaza" to faza,
                                    "esteSemifabricatComun" to true,
                                    "timestamp" to System.currentTimeMillis()
                                )

                                firestore.collection("istoric_productie").document(docIdProd).set(fisaRaport, SetOptions.merge())
                                    .addOnSuccessListener {
                                        firestore.collection("stocuri_faze").document(idDocStocGeneric).get().addOnSuccessListener { dDoc ->
                                            val stocCurent = dDoc.getLong("stocDisponibil") ?: 0
                                            firestore.collection("stocuri_faze").document(idDocStocGeneric)
                                                .set(mapOf("stocDisponibil" to (stocCurent + qty), "faza" to "Atelier 0 - Semifabricate Comune"), SetOptions.merge())
                                        }
                                        seIncarca = false
                                        cantitateGenericaText = ""
                                        mesajStatus = "S-au adăugat $qty buc de '$denumire' în Stocul de Semifabricate!"
                                    }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            enabled = !seIncarca && denumireReperGenericText.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100))
                        ) {
                            Text("SALVEAZĂ ÎN STOCUL COMUN 📥", fontWeight = FontWeight.Black, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (listaPieseFiltrate.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F5))
                ) {
                    Text(
                        text = "Nu s-a găsit niciun reper conform căutării '$textCautarePiesa'.",
                        modifier = Modifier.padding(16.dp),
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            }
        }

        items(listaPieseFiltrate) { piesa ->
            val cheieIdentificareCard = "${piesa.reperId}_${piesa.atelierAsociat}"
            val esteCardulSelectatAcum = piesaSelectataCheieUnique == cheieIdentificareCard
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp), // Protecție sigură pentru ecrane cu margini curbate / rotunjite
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = numeProdusScurt(piesa.modelNume).uppercase(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = piesa.denumirePiesa,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF212529),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val stocNegativ = piesa.stocPeRaft < 0
                            Text(
                                text = if (stocNegativ) "🚨 Pe Raft: ${piesa.stocPeRaft} buc (NEGATIV!)" else "Pe Raft: ${piesa.stocPeRaft} buc",
                                fontSize = 14.sp,
                                fontWeight = if (stocNegativ) FontWeight.Black else FontWeight.SemiBold,
                                color = if (stocNegativ) Color(0xFFDC3545) else Color(0xFF0284C7),
                                modifier = Modifier.padding(top = 1.dp),
                            )
                            TextNeconforme(piesa.neconforme, piesa.realizat)

                        }

                        // Zona procent și badge
                        var dimensiuneFontProcent by remember(piesa.procent) { mutableStateOf(26.sp) }
                        val procentInt = piesa.procent.toInt()
                        val culoareDinamicaSolida = when {
                            procentInt in 0..19   -> Color(0xFF800020) // Bordo
                            procentInt in 20..49  -> Color(0xFF1976D2) // Albastru
                            procentInt in 50..79  -> Color(0xFFF5B041) // Muștar
                            else                  -> Color(0xFF198754) // Verde
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.wrapContentWidth()
                        ) {
                            Text(
                                text = "$procentInt%",
                                fontSize = dimensiuneFontProcent,
                                fontWeight = FontWeight.Black,
                                color = culoareDinamicaSolida,
                                maxLines = 1,
                                softWrap = false,
                                onTextLayout = { textLayoutResult ->
                                    if (textLayoutResult.didOverflowWidth || textLayoutResult.didOverflowHeight) {
                                        val dimensiuneNoua = (dimensiuneFontProcent.value - 2f)
                                        if (dimensiuneNoua >= 14f) {
                                            dimensiuneFontProcent = dimensiuneNoua.sp
                                        }
                                    }
                                }
                            )

                            AnimatedVisibility(visible = procentInt >= 100) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.ThumbUp,
                                        contentDescription = "Lot Finalizat",
                                        tint = Color(0xFF1877F2),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = piesa.procent / 100f,
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        trackColor = Color(0xFFE9ECEF),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("ȚINTĂ", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text("${piesa.tintaPlan}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("REALIZAT", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text("${piesa.realizat}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF198754))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("RĂMAS", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text("${piesa.ramas}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFDC3545))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LOCAȚIE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                Text("${piesa.atelierAsociat}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
                            }
                        }

                        val areDreptRaportarePeAcestAtelier = esteSefSauAdmin || (
                            drepturiAteliere[piesa.atelierAsociat] == true ||
                            drepturiAteliere[piesa.atelierAsociat]?.toString() == "true" ||
                            (piesa.atelierAsociat == "Atelier0" && (drepturiAteliere["AtelierO"] == true || drepturiAteliere["AtelierO"]?.toString() == "true"))
                        )

                        if (!areDreptRaportarePeAcestAtelier) {
                            Text(
                                text = "👁️ Doar Citire",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        } else {
                            Button(
                                onClick = {
                                    if (esteCardulSelectatAcum && !esteModEditareRaport) {
                                        piesaSelectataCheieUnique = ""
                                    } else {
                                        piesaSelectataCheieUnique = cheieIdentificareCard
                                        cantitateNouaText = ""
                                        neconformeText = ""
                                        motivNeconformText = ""
                                        esteModEditareRaport = false
                                    }
                                    mesajStatus = ""
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                            ) {
                                Text(
                                    text = if (esteCardulSelectatAcum && !esteModEditareRaport) "Închide" else "+",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = esteCardulSelectatAcum) {
                        Column(modifier = Modifier.padding(top = 16.dp).background(Color(0xFFF8F9FA), RoundedCornerShape(8.dp)).padding(12.dp)) {
                            Text(
                                text = if (esteModEditareRaport) "📝 CORECTEAZĂ ACEST RAPORT" else "🏭 RAPORTEAZĂ PRODUCȚIE NOUĂ",
                                fontSize = 11.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary
                            )
                            if (piesa.fazaPrelucrare.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("⚙️ FAZA DE LUCRU: ${piesa.fazaPrelucrare}", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF673AB7))
                                if (piesa.fazaAnterioaraId.isNotEmpty()) {
                                    val fazaAnterioara = pieseTotalizateAfisate
                                        .filter { it.reperId == piesa.fazaAnterioaraId && it.atelierAsociat == piesa.atelierAsociat }
                                        .let { gasite -> gasite.find { it.modelId == piesa.modelId } ?: gasite.firstOrNull() }
                                    Text(
                                        "Se scade din: ${fazaAnterioara?.denumirePiesa ?: piesa.fazaAnterioaraId} (pe raft: ${fazaAnterioara?.stocPeRaft ?: 0} buc)",
                                        fontSize = 11.sp,
                                        color = Color.DarkGray
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = cantitateNouaText,
                                    onValueChange = { text -> cantitateNouaText = text.filter { it.isDigit() }.take(7) },
                                    label = { Text("Conforme", maxLines = 1) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = neconformeText,
                                    onValueChange = { text -> neconformeText = text.filter { it.isDigit() }.take(7) },
                                    label = { Text("Neconforme", maxLines = 1) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFC53030),
                                        focusedLabelColor = Color(0xFFC53030),
                                        unfocusedLabelColor = Color(0xFFC53030)
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            if ((neconformeText.toIntOrNull() ?: 0) > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = motivNeconformText,
                                    onValueChange = { motivNeconformText = it.take(120) },
                                    label = { Text("Motiv neconformitate (opțional)") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Text(
                                    "Nu intră pe raft și nici la realizat, dar materialul lor se scade din stoc.",
                                    fontSize = 11.sp,
                                    color = Color.DarkGray,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { piesaSelectataCheieUnique = ""; cantitateNouaText = ""; esteModEditareRaport = false },
                                    modifier = Modifier.weight(1f)
                                ) { Text("ANULEAZĂ", fontSize = 11.sp) }
                                Button(
                                    onClick = {
                                        val cantitateIntrodusa = cantitateNouaText.toIntOrNull() ?: 0
                                        val neconformeIntroduse = neconformeText.toIntOrNull() ?: 0
                                        if (cantitateIntrodusa + neconformeIntroduse <= 0) { mesajStatus = "Introduceți o cifră validă!"; return@Button }
                                        seIncarca = true
                                        // Faza următoare consumă stocul fazei dinainte. La corectare păstrăm sursa din raportul inițial.
                                        val stocFazaConsumat = when {
                                            esteModEditareRaport -> stocFazaConsumatAnterior
                                            piesa.fazaAnterioaraId.isEmpty() -> ""
                                            piesa.stocSeparatPerProdus && piesa.modelId.isNotEmpty() -> "${piesa.fazaAnterioaraId}_${piesa.modelId}_${piesa.atelierAsociat}"
                                            else -> "${piesa.fazaAnterioaraId}_${piesa.atelierAsociat}"
                                        }
                                        val calendar = java.util.Calendar.getInstance(TimeZone.getTimeZone("Europe/Bucharest"))
                                        val anCurent = calendar.get(java.util.Calendar.YEAR)
                                        val lunaCurenta = calendar.get(java.util.Calendar.MONTH) + 1
                                        val perioadaLunaStr = String.format(Locale.getDefault(), "%d-M%02d", anCurent, lunaCurenta)
                                        val docIdProductie = if (esteModEditareRaport) idRaportEditat else "${usernameCurent}_${System.currentTimeMillis()}"
                                        val fisaRaportMap = mutableMapOf<String, Any>(
                                            "articolId" to piesa.reperId,
                                            "denumirePiesa" to piesa.denumirePiesa,
                                            "cantitateOk" to cantitateIntrodusa,
                                            "cantitateRebut" to neconformeIntroduse,
                                            "motivNeconform" to if (neconformeIntroduse > 0) motivNeconformText.trim() else "",
                                            "operator" to usernameCurent,
                                            "atelier" to piesa.atelierAsociat,
                                            "modelNumeScaun" to piesa.modelNume.split("(").first().trim(),
                                            "modelId" to piesa.modelId,
                                            "timestamp" to System.currentTimeMillis(),
                                            "perioada" to perioadaLunaStr
                                        )
                                        // La corectare, faza rămâne cea din raportul inițial
                                        val numeFaza = piesa.fazaPrelucrare.ifBlank { if (piesa.atelierAsociat == "Atelier0") "Frezare / Profilare" else "" }
                                        if (!esteModEditareRaport && numeFaza.isNotEmpty()) {
                                            fisaRaportMap["numarOrdineFaza"] = piesa.ordineFaza
                                            fisaRaportMap["numeFaza"] = numeFaza
                                        }
                                        if (!esteModEditareRaport && piesa.esteFazaIntermediara) {
                                            fisaRaportMap["esteFazaIntermediara"] = true
                                        }
                                        if (!esteModEditareRaport && stocFazaConsumat.isNotEmpty()) {
                                            fisaRaportMap["consumaFazaId"] = piesa.fazaAnterioaraId
                                            fisaRaportMap["consumaStocFaza"] = stocFazaConsumat
                                        }
                                        firestore.collection("istoric_productie").document(docIdProductie).set(fisaRaportMap, SetOptions.merge())
                                            .addOnSuccessListener {
                                                val diferentaDepozit = if (esteModEditareRaport) (cantitateIntrodusa - cantitateRaportataAnterior) else cantitateIntrodusa
// Actualizăm raftul magazinajului curent
                                                // Căutăm documentul de stoc cu sufixul atelierului, dacă nu există, încercăm fără sufix
                                                val idDocStocPreferat = piesa.idDocStoc
                                                val idDocStocAlternativ = piesa.reperId

                                                if (diferentaDepozit != 0) firestore.collection("stocuri_faze").document(idDocStocPreferat).get().addOnSuccessListener { dDoc ->
                                                    if (dDoc.exists()) {
                                                        val stocCurentFizic = dDoc.getLong("stocDisponibil") ?: 0
                                                        firestore.collection("stocuri_faze").document(idDocStocPreferat)
                                                            .set(mapOf("stocDisponibil" to (stocCurentFizic + diferentaDepozit)), SetOptions.merge())
                                                    } else {
                                                        // Verificăm dacă există varianta alternativă fără sufix
                                                        firestore.collection("stocuri_faze").document(idDocStocAlternativ).get().addOnSuccessListener { dDocAlt ->
                                                            if (dDocAlt.exists()) {
                                                                val stocCurentFizic = dDocAlt.getLong("stocDisponibil") ?: 0
                                                                firestore.collection("stocuri_faze").document(idDocStocAlternativ)
                                                                    .set(mapOf("stocDisponibil" to (stocCurentFizic + diferentaDepozit)), SetOptions.merge())
                                                            } else {
                                                                // Dacă niciuna nu există, creăm documentul preferat
                                                                firestore.collection("stocuri_faze").document(idDocStocPreferat)
                                                                    .set(mapOf("stocDisponibil" to diferentaDepozit), SetOptions.merge())
                                                            }
                                                        }
                                                    }
                                                }
// --- OBLIGATORIU: CONSUM RETETĂ BOM EXTINS (VALABIL ȘI PENTRU AMBALARE FINALĂ ATELIER 4) ---
                                                // --- CONSUM RETETĂ BOM EXTINS ȘI IERARHIC (CORECTAT PENTRU ATELIERUL 4) ---
                                                // Consumul include și piesele neconforme: materialul lor a fost folosit
                                                val totalLucrat = cantitateIntrodusa + neconformeIntroduse
                                                val diferentaConsumBOM = if (esteModEditareRaport) (totalLucrat - cantitateRaportataAnterior - neconformeAnterior) else totalLucrat
                                                if (diferentaConsumBOM != 0 && stocFazaConsumat.isNotEmpty()) {
                                                    firestore.collection("stocuri_faze").document(stocFazaConsumat)
                                                        .set(mapOf("stocDisponibil" to FieldValue.increment(-diferentaConsumBOM.toLong())), SetOptions.merge())
                                                } else if (diferentaConsumBOM != 0) {
                                                    // Prima fază consumă reperul brut după codul piesei din Nomenclator
                                                    val piesaNomenclator = if (piesa.reperParinte.isEmpty()) piesa
                                                        else piesa.copy(reperId = piesa.reperParinte, denumirePiesa = piesa.denumireParinte)
                                                    piesaNomenclator.retetaBOM.forEach { nodBom ->
                                                        val piesa = piesaNomenclator
                                                        val compBom = nodBom as? Map<*, *> ?: emptyMap<Any, Any>()
                                                        val atelierAsociatReperSub = compBom["atelierAsociat"]?.toString() ?: ""
                                                        val destinatieSubansamblu = compBom["subansambluDestinatie"]?.toString() ?: ""
                                                        val rIdSub = compBom["reperId"]?.toString() ?: ""
                                                        val listaSubansamble = (compBom["subansambleList"] as? List<*>)?.map { it.toString().trim() } ?: emptyList()

                                                        // Verificăm dacă piesa din BOM este destinată subansamblului/agregatului curent raportat în Atelier 2
                                                        val destinatiiPiesaList = if (listaSubansamble.isNotEmpty()) {
                                                            listaSubansamble
                                                        } else {
                                                            destinatieSubansamblu.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                                        }

                                                        val esteDestinataAgregatuluiCurent = (piesa.atelierAsociat == "Atelier2") && (
                                                            destinatiiPiesaList.any { it.equals(piesa.reperId, ignoreCase = true) || it.equals(piesa.denumirePiesa, ignoreCase = true) } ||
                                                            destinatieSubansamblu.equals(piesa.reperId, ignoreCase = true) ||
                                                            destinatieSubansamblu.contains(piesa.reperId, ignoreCase = true)
                                                        )

                                                        // REGULĂ DE SCĂDERE DIN STOCUL FAZELOR ANTERIOARE ÎN FUNCȚIE DE NOMENCLATOR:
                                                        // 0. Dacă piesa provine din Atelierul 0:
                                                        //    - se scade când este raportată în atelierul specificat ca destinație (ex: subansambluDestinatie = "atelier 1" / "Atelier1")
                                                        //    - sau când piesa din atelierul următor are același reperId (flux consecutiv pe același reper: At0 -> At1)
                                                        //    - sau dacă destinația din At0 indică reperul curent
                                                        //    - sau dacă suntem în Atelier3 și destinația din At0 indică spre vopsitorie/atelier3
                                                        val estePiesaDinAt0PentruCurent = (atelierAsociatReperSub == "Atelier0") && (
                                                            destinatieSubansamblu.equals(piesa.reperId, ignoreCase = true) ||
                                                            destinatieSubansamblu.equals(piesa.denumirePiesa, ignoreCase = true) ||
                                                            destinatiiPiesaList.any { it.equals(piesa.reperId, ignoreCase = true) || (it.isNotEmpty() && it.equals(piesa.denumirePiesa, ignoreCase = true)) } ||
                                                            (rIdSub == piesa.reperId && piesa.atelierAsociat != "Atelier0") ||
                                                            (piesa.atelierAsociat != "Atelier3" && destinatieSubansamblu.replace(" ", "").equals(piesa.atelierAsociat, ignoreCase = true))
                                                        )

                                                        val trebuieScazutAcum = if (estePiesaDinAt0PentruCurent) {
                                                            true
                                                        } else if (piesa.atelierAsociat == "Atelier1") {
                                                            atelierAsociatReperSub == "Atelier0" && (destinatieSubansamblu.isEmpty() || destinatieSubansamblu.replace(" ", "").contains("atelier1", ignoreCase = true))
                                                        } else if (piesa.atelierAsociat == "Atelier2") {
                                                            esteDestinataAgregatuluiCurent || (atelierAsociatReperSub == "Atelier3" && (
                                                                destinatieSubansamblu.equals(piesa.reperId, ignoreCase = true) ||
                                                                destinatieSubansamblu.contains(piesa.reperId, ignoreCase = true) ||
                                                                piesa.reperId.contains(rIdSub, ignoreCase = true)
                                                            ))
                                                        } else if (piesa.atelierAsociat == "Atelier3") {
                                                            // În Atelier3 (vopsitorie) se consumă strict reperul brut din Atelier0 corespunzător:
                                                            // - Reperul brut are destinația specificată chiar reperul vopsit (ID sau denumire)
                                                            // - SAU au același reperId (flux direct)
                                                            // - SAU reperId-ul vopsit conține reperId-ul brut din Atelier0 curățat de sufixe
                                                            // - SAU denumirea reperului vopsit conține denumirea piesei brute
                                                            val rIdSubCurat = rIdSub.lowercase().removeSuffix("_crud").removeSuffix("_brut").removeSuffix("_at0").removeSuffix("_bruta").trim()
                                                            val denSubCurata = (compBom["denumirePiesa"]?.toString() ?: "").lowercase()
                                                                .removeSuffix(" brut").removeSuffix(" bruta").removeSuffix(" crud").removeSuffix(" cruda").trim()

                                                            val esteReperCorespondentAt3 = rIdSub.equals(piesa.reperId, ignoreCase = true) ||
                                                                destinatieSubansamblu.equals(piesa.reperId, ignoreCase = true) ||
                                                                destinatieSubansamblu.equals(piesa.denumirePiesa, ignoreCase = true) ||
                                                                destinatiiPiesaList.any { it.equals(piesa.reperId, ignoreCase = true) || (it.isNotEmpty() && it.equals(piesa.denumirePiesa, ignoreCase = true)) } ||
                                                                (rIdSubCurat.isNotEmpty() && piesa.reperId.lowercase().contains(rIdSubCurat)) ||
                                                                (denSubCurata.length >= 4 && piesa.denumirePiesa.lowercase().contains(denSubCurata))

                                                            atelierAsociatReperSub == "Atelier0" && esteReperCorespondentAt3
                                                        } else if (piesa.atelierAsociat == "Atelier4") {
                                                            // La ambalarea finală se consumă:
                                                            // - agregatele din Atelierul 2
                                                            // - cutiile/șezuturile din Atelierul 4 (fără destinație)
                                                            // - piesele din Atelierul 1 care merg direct în ambalaj (fără subansamblu intermediar)
                                                            // - piesele din Atelierul 3 (vopsite/finisate) care merg direct în ambalaj (fără subansamblu intermediar)
                                                            atelierAsociatReperSub == "Atelier2" ||
                                                            (atelierAsociatReperSub == "Atelier4" && destinatieSubansamblu.isEmpty()) ||
                                                            (atelierAsociatReperSub == "Atelier1" && destinatieSubansamblu.isEmpty() && listaSubansamble.isEmpty()) ||
                                                            (atelierAsociatReperSub == "Atelier3" && (destinatieSubansamblu.isEmpty() || destinatieSubansamblu.contains("ambalaj", ignoreCase = true) || destinatieSubansamblu.contains("direct", ignoreCase = true) || destinatieSubansamblu.contains("final", ignoreCase = true)))
                                                        } else {
                                                            false
                                                        }

                                                        if (trebuieScazutAcum) {
                                                            val rIdSub = compBom["reperId"]?.toString() ?: ""
                                                            // ATENȚIE RATĂ DE CONSUM:
                                                            // 1. Dacă raportăm o piesă intermediară (Atelier 1, etc.), cantitatea raportată este chiar numărul de PIESE prelucrate (1 la 1 cu At0).
                                                            // 2. Dacă raportăm în Atelier 2 (subansamblu/agregat):
                                                            //    - Verificăm dacă există o cantitate specifică definită pentru acest subansamblu în "cantitatiSubansamble".
                                                            //    - Dacă nu există, dar piesa este partajată între mai multe subansamble (destinatiiPiesaList.size > 1),
                                                            //      împărțim cantitatea totală per scaun la numărul de subansamble (ex: 2 traverse / 2 agregate = 1 buc/agregat).
                                                            //    - Altfel, folosim cantitateNecesara per scaun.
                                                            val cantitateNecesaraTotala = (compBom["cantitateNecesara"] as? Long)?.toInt() ?: 1
                                                            val cantitatiSubansambleMap = (compBom["cantitatiSubansamble"] as? Map<*, *>) ?: emptyMap<Any, Any>()

                                                            val deConsumat = if (piesa.atelierAsociat == "Atelier1" || atelierAsociatReperSub == "Atelier0" || atelierAsociatReperSub == "Atelier3") {
                                                                1
                                                            } else if (piesa.atelierAsociat == "Atelier2") {
                                                                // Căutăm cheia corespunzătoare subansamblului curent în map-ul salvat din Nomenclator
                                                                val gasitInMap = cantitatiSubansambleMap.entries.firstOrNull { (k, _) ->
                                                                    val kStr = k?.toString()?.trim()?.lowercase() ?: ""
                                                                    kStr.isNotEmpty() && (
                                                                        kStr == piesa.reperId.trim().lowercase() ||
                                                                        kStr == piesa.denumirePiesa.trim().lowercase() ||
                                                                        piesa.reperId.trim().lowercase().contains(kStr) ||
                                                                        piesa.denumirePiesa.trim().lowercase().contains(kStr)
                                                                    )
                                                                }?.value

                                                                val cantitateConfigurata = (gasitInMap as? Long)?.toInt() ?: (gasitInMap as? Int)
                                                                if (cantitateConfigurata != null && cantitateConfigurata > 0) {
                                                                    cantitateConfigurata
                                                                } else if (destinatiiPiesaList.size > 1) {
                                                                    // Fallback inteligent: dacă sunt N subansamble destinație, împărțim în mod egal
                                                                    val impartit = cantitateNecesaraTotala / destinatiiPiesaList.size
                                                                    if (impartit > 0) impartit else 1
                                                                } else {
                                                                    cantitateNecesaraTotala
                                                                }
                                                            } else {
                                                                cantitateNecesaraTotala
                                                            }

                                                            val totalModificare = diferentaConsumBOM * deConsumat
                                                            // Verificăm dacă produsul are stoc separat per produs pentru a include modelId
                                                            val stocSeparatPerProdus = piesa.stocSeparatPerProdus
                                                            val modelIdCurent = piesa.modelId
                                                            val idDocSubFazaCuSufix = if (stocSeparatPerProdus && modelIdCurent.isNotEmpty()) {
                                                                "${rIdSub}_${modelIdCurent}_$atelierAsociatReperSub"
                                                            } else {
                                                                "${rIdSub}_${atelierAsociatReperSub}"
                                                            }

                                                            // Căutăm documentul de stoc cu sufixul atelierului, dacă nu există, încercăm fără sufix
                                                            firestore.collection("stocuri_faze").document(idDocSubFazaCuSufix).get().addOnSuccessListener { dSub ->
                                                                if (dSub.exists()) {
                                                                    val stocSubCurent = dSub.getLong("stocDisponibil") ?: 0
                                                                    val stocNou = stocSubCurent - totalModificare
                                                                    firestore.collection("stocuri_faze").document(idDocSubFazaCuSufix)
                                                                        .set(mapOf("stocDisponibil" to stocNou), SetOptions.merge())
                                                                } else {
                                                                    // Încercăm fără sufixul atelierului
                                                                    val idDocSubFazaFaraSufix = rIdSub
                                                                    firestore.collection("stocuri_faze").document(idDocSubFazaFaraSufix).get().addOnSuccessListener { dSub2 ->
                                                                        val stocSubCurent = dSub2.getLong("stocDisponibil") ?: 0
                                                                        val stocNou = stocSubCurent - totalModificare
                                                                        firestore.collection("stocuri_faze").document(idDocSubFazaFaraSufix)
                                                                            .set(mapOf("stocDisponibil" to stocNou), SetOptions.merge())
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

// --- CONSUM AUTOMAT CONSUMABILE & MATERIALE AUXILIARE (Aracet, Lac, Feronerie etc.) ---
                                                // 1. Căutăm reperul curent în BOM-ul comenzii pentru a-i găsi consumabileList asociat
                                                val compCurentInBom = piesa.retetaBOM.find { nod ->
                                                    val map = nod as? Map<*, *> ?: return@find false
                                                    map["reperId"]?.toString() == piesa.reperId && map["atelierAsociat"]?.toString() == piesa.atelierAsociat
                                                } as? Map<*, *> ?: piesa.retetaBOM.find { (it as? Map<*, *>)?.get("reperId")?.toString() == piesa.reperId } as? Map<*, *>

                                                val listaConsumabileAsociate = (compCurentInBom?.get("consumabileList") as? List<*>) ?: emptyList<Any>()

                                                if (diferentaConsumBOM != 0 && listaConsumabileAsociate.isNotEmpty()) {
                                                    val saptamanaCurenta = calendar.get(java.util.Calendar.WEEK_OF_YEAR)
                                                    val cheieSapt = String.format(java.util.Locale.getDefault(), "%d-S%02d", anCurent, saptamanaCurenta)
                                                    val cheieLuna = String.format(java.util.Locale.getDefault(), "%d-M%02d", anCurent, lunaCurenta)

                                                    listaConsumabileAsociate.forEach { cNode ->
                                                        val cMap = cNode as? Map<*, *> ?: return@forEach
                                                        val cNume = cMap["numeConsumabil"]?.toString()?.trim() ?: return@forEach
                                                        val cNorma = (cMap["normaPerBuc"] as? Number)?.toDouble() ?: 0.0
                                                        val cUM = cMap["unitate"]?.toString() ?: "buc"
                                                        if (cNorma > 0.0) {
                                                            val cantitateConsumataTotala = diferentaConsumBOM * cNorma
                                                            val idDocConsumabil = cNume.lowercase().replace(" ", "_")

                                                            // 1. Scădem din stocul live al consumabilului
                                                            val docRefStoc = firestore.collection("stocuri_consumabile").document(idDocConsumabil)
                                                            docRefStoc.get().addOnSuccessListener { dCons ->
                                                                val stocCurent = (dCons.get("stocDisponibil") as? Number)?.toDouble() ?: 0.0
                                                                val stocNou = (stocCurent - cantitateConsumataTotala).coerceAtLeast(0.0)
                                                                docRefStoc.set(
                                                                    mapOf(
                                                                        "numeConsumabil" to cNume,
                                                                        "unitate" to cUM,
                                                                        "stocDisponibil" to stocNou,
                                                                        "ultimulUpdate" to System.currentTimeMillis()
                                                                    ),
                                                                    SetOptions.merge()
                                                                )
                                                            }

                                                            // 2. Înregistrăm în istoricul de consumabile pentru rapoarte săptămânale și lunare
                                                            val istoricConsumMap = mapOf(
                                                                "tipTranzactie" to "consum",
                                                                "numeConsumabil" to cNume,
                                                                "cantitate" to cantitateConsumataTotala,
                                                                "unitate" to cUM,
                                                                "operator" to usernameCurent,
                                                                "reperSauModel" to piesa.denumirePiesa,
                                                                "articolId" to piesa.reperId,
                                                                "cantitatePieseProduse" to diferentaConsumBOM,
                                                                "atelier" to piesa.atelierAsociat,
                                                                "timestamp" to System.currentTimeMillis(),
                                                                "saptamana" to cheieSapt,
                                                                "luna" to cheieLuna
                                                            )
                                                            firestore.collection("istoric_consumabile").add(istoricConsumMap)
                                                        }
                                                    }
                                                }

                                                seIncarca = false; piesaSelectataCheieUnique = ""; cantitateNouaText = ""
                                                esteModEditareRaport = false
                                                mesajStatus = "Salvare efectuată live în Cloud!"
                                            }
                                    },
                                    modifier = Modifier.weight(1.2f),
                                    enabled = !seIncarca
                                ) { Text("CONFIRMĂ", fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Istoricul Raportărilor tale:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ASTAZI" to "Azi",
                    "ULTIMELE_3_ZILE" to "3 Zile",
                    "SAPTAMANA" to "7 Zile",
                    "TOATE" to "Toate"
                ).forEach { (cod, label) ->
                    FilterChip(
                        selected = filtruIstoricPerioada == cod,
                        onClick = { filtruIstoricPerioada = cod },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }
        val msPerZi = 24L * 3600L * 1000L
        val acumMs = System.currentTimeMillis()
        val fusOrarRo = TimeZone.getTimeZone("Europe/Bucharest")
        val calendarInceputAzi = java.util.Calendar.getInstance(fusOrarRo).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sdfOraRo = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
            timeZone = fusOrarRo
        }

        val fiseOperatorLogat = istoricRaportariPersonale.filter { fisa ->
            val matchOp = fisa["operator"]?.toString() == usernameCurent
            if (!matchOp) return@filter false
            val ts = (fisa["timestamp"] as? Long) ?: 0L
            when (filtruIstoricPerioada) {
                "ASTAZI" -> ts >= calendarInceputAzi
                "ULTIMELE_3_ZILE" -> ts >= (acumMs - 3L * msPerZi)
                "SAPTAMANA" -> ts >= (acumMs - 7L * msPerZi)
                else -> true
            }
        }
        if (fiseOperatorLogat.isEmpty()) {
            item { Text("Nu există raportări în perioada selectată.", fontSize = 13.sp, color = Color.Gray) }
        }
        items(fiseOperatorLogat) { fisa ->
            val fIdDoc = fisa["idDoc"]?.toString() ?: ""
            val fArticolId = fisa["articolId"]?.toString() ?: ""
            val fDenumire = fisa["denumirePiesa"]?.toString() ?: fArticolId
            val fQty = (fisa["cantitateOk"] as? Long)?.toInt() ?: 0 // cantitatea contorizată (0 la fazele intermediare)
            val fNeconforme = cantitateNeconforma(fisa)
            val fMotivNeconform = fisa["motivNeconform"]?.toString() ?: ""
            val fIntermediara = fisa["fazaIntermediara"] == true // raport vechi, salvat înainte ca fazele să aibă stoc propriu
            val fStocFazaConsumat = fisa["consumaStocFaza"]?.toString() ?: ""
            val fQtyLucrata = if (fIntermediara) (fisa["cantitateFaza"] as? Long)?.toInt() ?: 0 else fQty
            val fAtelier = fisa["atelier"]?.toString() ?: "Atelier1"
            val fNumeFaza = fisa["numeFaza"]?.toString() ?: ""
            val fTimestamp = (fisa["timestamp"] as? Long) ?: 0L
            val oraRaportareStr = if (fTimestamp > 0L) sdfOraRo.format(Date(fTimestamp)) else "--:--"
            val textFazaDetalii = if (fNumeFaza.isNotEmpty()) "⚙️ $fNumeFaza" else "Faza: $fAtelier"
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F5))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val fModelScaun = fisa["modelNumeScaun"]?.toString() ?: "Scaun"

                        Text(
                            text = numeProdusScurt(fModelScaun).uppercase(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                        Text(text = fDenumire, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(text = "$textFazaDetalii | Cantitate: $fQtyLucrata buc | Ora: $oraRaportareStr", fontSize = 12.sp, color = Color.DarkGray)
                        if (fNeconforme > 0) {
                            Text(
                                text = "Neconforme: $fNeconforme buc" + if (fMotivNeconform.isNotBlank()) " ($fMotivNeconform)" else "",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC53030)
                            )
                        }
                    }
                    val areDreptPeAcestAtelierIstoric = esteSefSauAdmin || (
                        drepturiAteliere[fAtelier] == true ||
                        drepturiAteliere[fAtelier]?.toString() == "true" ||
                        (fAtelier == "Atelier0" && (drepturiAteliere["AtelierO"] == true || drepturiAteliere["AtelierO"]?.toString() == "true"))
                    )

                    if (areDreptPeAcestAtelierIstoric) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (fIntermediara) {
                                        mesajStatus = "Raport vechi de fază: ștergeți-l și raportați din nou la faza potrivită."
                                        return@OutlinedButton
                                    }
                                    val fazaGasitaMatrice = pieseTotalizateAfisate.find { it.reperId == fArticolId && it.atelierAsociat == fAtelier }
                                    if (fazaGasitaMatrice != null) {
                                        piesaSelectataCheieUnique = "${fArticolId}_$fAtelier"
                                        cantitateNouaText = fQtyLucrata.toString()
                                        neconformeText = if (fNeconforme > 0) fNeconforme.toString() else ""
                                        motivNeconformText = fMotivNeconform
                                        neconformeAnterior = fNeconforme
                                        esteModEditareRaport = true
                                    idRaportEditat = fIdDoc
                                    cantitateRaportataAnterior = fQty
                                    stocFazaConsumatAnterior = fStocFazaConsumat
                                    mesajStatus = ""

                                    // 💡 ANIMĂM SCROLL-UL CORECT CĂTRE CARDUL PIESEI
                                    // Căutăm poziția (indexul) piesei în lista curentă filtrată de pe ecran
                                    val indexPiesaInLista = listaPieseFiltrate.indexOfFirst {
                                        it.reperId == fArticolId && it.atelierAsociat == fAtelier
                                    }

                                    if (indexPiesaInLista != -1) {
                                        // 💡 SOLUȚIE: Adăugat punctul salvator "." înainte de launch
                                        coroutineScope.launch {
                                            val indexDestinatieUil = if (tabSelectatAtelier0 == "COMUNE") indexPiesaInLista + 2 else indexPiesaInLista + 1

                                            // 💡 SOLUȚIE: scrollOffset trimite cardul mai jos cu un număr fix de pixeli (ex: -150 pixeli)
                                            // Valoarea negativă împinge elementul în jos pe ecran, lăsându-l complet vizibil
                                            listState.animateScrollToItem(
                                                index = indexDestinatieUil.coerceAtLeast(0),
                                                scrollOffset = -1200
                                            )
                                        }

                                    }

                                }
                            },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("Corectează ✏️", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                        Button(
                            onClick = {
                                seIncarca = true
                                if (fIntermediara) {
                                    // Faza intermediară nu a modificat stocuri, deci nu este nimic de restituit
                                    firestore.collection("istoric_productie").document(fIdDoc).delete()
                                        .addOnSuccessListener { seIncarca = false; mesajStatus = "Raportarea fazei a fost ștearsă!" }
                                        .addOnFailureListener { seIncarca = false; mesajStatus = "Eroare la ștergere!" }
                                    return@Button
                                }
                                val idDocStocOriginal = "${fArticolId}_$fAtelier"
                                firestore.collection("stocuri_faze").document(idDocStocOriginal).get().addOnSuccessListener { dDoc ->
                                    val stocCurent = dDoc.getLong("stocDisponibil") ?: 0
                                    firestore.collection("stocuri_faze").document(idDocStocOriginal)
                                        .set(mapOf("stocDisponibil" to (stocCurent - fQty)), SetOptions.merge())
                                        .addOnSuccessListener {
                                            // RESTITUIRE AUTOMATĂ ÎN STOCUL PIESELOR CONSUMATE (REVERSIE CONSUM BOM)
                                            if (fStocFazaConsumat.isNotEmpty()) {
                                                firestore.collection("stocuri_faze").document(fStocFazaConsumat)
                                                    .set(mapOf("stocDisponibil" to FieldValue.increment((fQty + fNeconforme).toLong())), SetOptions.merge())
                                            }
                                            val fazaGasitaMatrice = pieseTotalizateAfisate.find { it.reperId == fArticolId && it.atelierAsociat == fAtelier }
                                            if (fazaGasitaMatrice != null) {
                                                // Prima fază a consumat reperul brut după codul piesei din Nomenclator
                                                val piesaNomenclator = if (fazaGasitaMatrice.reperParinte.isEmpty()) fazaGasitaMatrice
                                                    else fazaGasitaMatrice.copy(reperId = fazaGasitaMatrice.reperParinte, denumirePiesa = fazaGasitaMatrice.denumireParinte)
                                                if (fStocFazaConsumat.isEmpty()) piesaNomenclator.retetaBOM.forEach { nodBom ->
                                                    val fazaGasitaMatrice = piesaNomenclator
                                                    val fArticolId = piesaNomenclator.reperId
                                                    val compBom = nodBom as? Map<*, *> ?: emptyMap<Any, Any>()
                                                    val atelierAsociatReperSub = compBom["atelierAsociat"]?.toString() ?: ""
                                                    val destinatieSubansamblu = compBom["subansambluDestinatie"]?.toString() ?: ""
                                                    val rIdSub = compBom["reperId"]?.toString() ?: ""
                                                    val listaSubansamble = (compBom["subansambleList"] as? List<*>)?.map { it.toString().trim() } ?: emptyList()

                                                    val destinatiiPiesaList = if (listaSubansamble.isNotEmpty()) {
                                                        listaSubansamble
                                                    } else {
                                                        destinatieSubansamblu.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                                    }

                                                    val esteDestinataAgregatuluiCurent = (fAtelier == "Atelier2") && (
                                                        destinatiiPiesaList.any { it.equals(fArticolId, ignoreCase = true) || it.equals(fazaGasitaMatrice.denumirePiesa, ignoreCase = true) } ||
                                                        destinatieSubansamblu.equals(fArticolId, ignoreCase = true) ||
                                                        destinatieSubansamblu.contains(fArticolId, ignoreCase = true)
                                                    )

                                                    val rIdSubCurat = rIdSub.lowercase().removeSuffix("_crud").removeSuffix("_brut").removeSuffix("_at0").removeSuffix("_bruta").trim()
                                                    val denSubCurata = (compBom["denumirePiesa"]?.toString() ?: "").lowercase()
                                                        .removeSuffix(" brut").removeSuffix(" bruta").removeSuffix(" crud").removeSuffix(" cruda").trim()

                                                    val esteReperCorespondentAt3 = (fAtelier == "Atelier3") && (atelierAsociatReperSub == "Atelier0") && (
                                                        rIdSub.equals(fArticolId, ignoreCase = true) ||
                                                        destinatieSubansamblu.equals(fArticolId, ignoreCase = true) ||
                                                        destinatieSubansamblu.equals(fazaGasitaMatrice.denumirePiesa, ignoreCase = true) ||
                                                        destinatiiPiesaList.any { it.equals(fArticolId, ignoreCase = true) || (it.isNotEmpty() && it.equals(fazaGasitaMatrice.denumirePiesa, ignoreCase = true)) } ||
                                                        (rIdSubCurat.isNotEmpty() && fArticolId.lowercase().contains(rIdSubCurat)) ||
                                                        (denSubCurata.length >= 4 && fazaGasitaMatrice.denumirePiesa.lowercase().contains(denSubCurata))
                                                    )

                                                    val estePiesaDinAt0PentruCurent = (atelierAsociatReperSub == "Atelier0") && (
                                                        destinatieSubansamblu.equals(fArticolId, ignoreCase = true) ||
                                                        destinatieSubansamblu.equals(fazaGasitaMatrice.denumirePiesa, ignoreCase = true) ||
                                                        destinatiiPiesaList.any { it.equals(fArticolId, ignoreCase = true) || (it.isNotEmpty() && it.equals(fazaGasitaMatrice.denumirePiesa, ignoreCase = true)) } ||
                                                        (rIdSub == fArticolId && fAtelier != "Atelier0") ||
                                                        (fAtelier != "Atelier3" && destinatieSubansamblu.replace(" ", "").equals(fAtelier, ignoreCase = true))
                                                    )

                                                    val aFostScazut = when (fAtelier) {
                                                        "Atelier1" -> estePiesaDinAt0PentruCurent || (atelierAsociatReperSub == "Atelier0" && (destinatieSubansamblu.isEmpty() || destinatieSubansamblu.replace(" ", "").contains("atelier1", ignoreCase = true)))
                                                        "Atelier2" -> estePiesaDinAt0PentruCurent || esteDestinataAgregatuluiCurent || (atelierAsociatReperSub == "Atelier3" && (
                                                            destinatieSubansamblu.equals(fArticolId, ignoreCase = true) ||
                                                            destinatieSubansamblu.contains(fArticolId, ignoreCase = true) ||
                                                            fArticolId.contains(rIdSub, ignoreCase = true)
                                                        ))
                                                        "Atelier3" -> esteReperCorespondentAt3
                                                        "Atelier4" -> {
                                                            val destinațieCurată = destinatieSubansamblu.trim()
                                                            estePiesaDinAt0PentruCurent ||
                                                            atelierAsociatReperSub == "Atelier2" ||
                                                            atelierAsociatReperSub == "Atelier3" ||
                                                                    (atelierAsociatReperSub == "Atelier4" && destinațieCurată.isEmpty()) ||
                                                                    (atelierAsociatReperSub == "Atelier1" && destinațieCurată.isEmpty() && listaSubansamble.isEmpty())
                                                        }
                                                        else -> false
                                                    }

                                                    if (aFostScazut) {
                                                        val rIdSub = compBom["reperId"]?.toString() ?: ""
                                                        val cantitateNecesaraTotala = (compBom["cantitateNecesara"] as? Long)?.toInt() ?: 1
                                                        val cantitatiSubansambleMap = (compBom["cantitatiSubansamble"] as? Map<*, *>) ?: emptyMap<Any, Any>()

                                                        val deConsumat = if (fAtelier == "Atelier1" || atelierAsociatReperSub == "Atelier0") {
                                                            1
                                                        } else if (fAtelier == "Atelier2") {
                                                            val gasitInMap = cantitatiSubansambleMap.entries.firstOrNull { (k, _) ->
                                                                val kStr = k?.toString()?.trim()?.lowercase() ?: ""
                                                                kStr.isNotEmpty() && (
                                                                    kStr == fArticolId.trim().lowercase() ||
                                                                    kStr == fazaGasitaMatrice.denumirePiesa.trim().lowercase() ||
                                                                    fArticolId.trim().lowercase().contains(kStr) ||
                                                                    fazaGasitaMatrice.denumirePiesa.trim().lowercase().contains(kStr)
                                                                )
                                                            }?.value

                                                            val cantitateConfigurata = (gasitInMap as? Long)?.toInt() ?: (gasitInMap as? Int)
                                                            if (cantitateConfigurata != null && cantitateConfigurata > 0) {
                                                                cantitateConfigurata
                                                            } else if (destinatiiPiesaList.size > 1) {
                                                                val impartit = cantitateNecesaraTotala / destinatiiPiesaList.size
                                                                if (impartit > 0) impartit else 1
                                                            } else {
                                                                cantitateNecesaraTotala
                                                            }
                                                        } else {
                                                            cantitateNecesaraTotala
                                                        }

                                                        val totalRestituire = (fQty + fNeconforme) * deConsumat
                                                        // Verificăm dacă produsul are stoc separat per produs pentru a include modelId
                                                        val stocSeparatPerProdus = fazaGasitaMatrice.stocSeparatPerProdus
                                                        val modelIdCurent = fazaGasitaMatrice.modelId
                                                        val idDocSubFazaCuSufix = if (stocSeparatPerProdus && modelIdCurent.isNotEmpty()) {
                                                            "${rIdSub}_${modelIdCurent}_$atelierAsociatReperSub"
                                                        } else {
                                                            "${rIdSub}_${atelierAsociatReperSub}"
                                                        }

                                                        // Căutăm documentul de stoc cu sufixul atelierului, dacă nu există, încercăm fără sufix
                                                        firestore.collection("stocuri_faze").document(idDocSubFazaCuSufix).get().addOnSuccessListener { dSub ->
                                                            if (dSub.exists()) {
                                                                val stocSubCurent = dSub.getLong("stocDisponibil") ?: 0
                                                                firestore.collection("stocuri_faze").document(idDocSubFazaCuSufix)
                                                                    .set(mapOf("stocDisponibil" to (stocSubCurent + totalRestituire)), SetOptions.merge())
                                                            } else {
                                                                // Încercăm fără sufixul atelierului
                                                                val idDocSubFazaFaraSufix = rIdSub
                                                                firestore.collection("stocuri_faze").document(idDocSubFazaFaraSufix).get().addOnSuccessListener { dSub2 ->
                                                                    val stocSubCurent = dSub2.getLong("stocDisponibil") ?: 0
                                                                    firestore.collection("stocuri_faze").document(idDocSubFazaFaraSufix)
                                                                        .set(mapOf("stocDisponibil" to (stocSubCurent + totalRestituire)), SetOptions.merge())
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                // RESTITUIRE AUTOMATĂ CONSUMABILE & MATERIALE AUXILIARE
                                                val compCurentInBom = fazaGasitaMatrice.retetaBOM.find { nod ->
                                                    val map = nod as? Map<*, *> ?: return@find false
                                                    map["reperId"]?.toString() == fArticolId && map["atelierAsociat"]?.toString() == fAtelier
                                                } as? Map<*, *> ?: fazaGasitaMatrice.retetaBOM.find { (it as? Map<*, *>)?.get("reperId")?.toString() == fArticolId } as? Map<*, *>

                                                val listaConsumabileAsociate = (compCurentInBom?.get("consumabileList") as? List<*>) ?: emptyList<Any>()
                                                listaConsumabileAsociate.forEach { cNode ->
                                                    val cMap = cNode as? Map<*, *> ?: return@forEach
                                                    val cNume = cMap["numeConsumabil"]?.toString()?.trim() ?: return@forEach
                                                    val cNorma = (cMap["normaPerBuc"] as? Number)?.toDouble() ?: 0.0
                                                    val cUM = cMap["unitate"]?.toString() ?: "buc"
                                                    if (cNorma > 0.0) {
                                                        val deRestituit = (fQty + fNeconforme) * cNorma
                                                        val idDocConsumabil = cNume.lowercase().replace(" ", "_")
                                                        val docRefStoc = firestore.collection("stocuri_consumabile").document(idDocConsumabil)
                                                        docRefStoc.get().addOnSuccessListener { dCons ->
                                                            val stocCurent = (dCons.get("stocDisponibil") as? Number)?.toDouble() ?: 0.0
                                                            docRefStoc.set(
                                                                mapOf(
                                                                    "numeConsumabil" to cNume,
                                                                    "unitate" to cUM,
                                                                    "stocDisponibil" to (stocCurent + deRestituit),
                                                                    "ultimulUpdate" to System.currentTimeMillis()
                                                                ),
                                                                SetOptions.merge()
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            firestore.collection("istoric_productie").document(fIdDoc).delete()
                                                .addOnSuccessListener {
                                                    seIncarca = false
                                                    mesajStatus = "Raportarea a fost ștearsă iar stocurile consumate au fost RESTITUITE!"
                                                }
                                        }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC3545)),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            enabled = !seIncarca
                        ) { Text("Șterge 🗑️", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                    }
                }
            }
        }
        }
    }
}

/** Câmpul de căutare, mai scund decât OutlinedTextField, care taie textul sub 55 dp. */
@Composable
private fun CautareCompacta(text: String, onSchimba: (String) -> Unit) {
    androidx.compose.foundation.text.BasicTextField(
        value = text,
        onValueChange = onSchimba,
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, color = Color(0xFF212529)),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { camp ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .border(1.dp, Color(0xFF79747E), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text("🔍 Caută reperul (ex: traversa)", fontSize = 14.sp, color = Color.Gray, maxLines = 1)
                    camp()
                }
                if (text.isNotEmpty()) {
                    Text("✕", fontWeight = FontWeight.Bold, color = Color.Gray, modifier = Modifier.clickable { onSchimba("") }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
    )
}
