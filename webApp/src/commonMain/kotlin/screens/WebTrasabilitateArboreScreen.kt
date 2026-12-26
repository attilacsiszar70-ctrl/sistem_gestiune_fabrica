package screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import firebase.FirestoreRestApi
import kotlinx.coroutines.launch

data class WebReperTrasabilitate(
    val reperId: String,
    val denumire: String,
    val bucPerScaun: Int,
    val tintaTotala: Int,
    val realizat: Int,
    val stocPeRaft: Int,
    val procent: Float,
    val atelier: String,
    val fazaPrelucrare: String,
    val subansambluDestinatie: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebTrasabilitateArboreScreen(
    api: FirestoreRestApi,
    onBackClick: () -> Unit,
    onExportPdf: (titluModel: String, tintaTotala: Int, repere: List<Map<String, Any?>>, istoric: List<Map<String, Any?>>) -> Unit
) {
    var listaComenzi by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var listaStocuriFaze by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var listaIstoricProductie by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }

    var modelSelectatId by remember { mutableStateOf("") }
    var reperSelectatPtDetalii by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    suspend fun incarcaDate() {
        seIncarca = true
        val comenzi = api.getCollection("comenzi_productie")
        val stocuri = api.getCollection("stocuri_faze")
        val istoric = api.getCollection("istoric_productie")

        listaComenzi = comenzi
        listaStocuriFaze = stocuri
        listaIstoricProductie = istoric

        if (comenzi.isNotEmpty() && (modelSelectatId.isEmpty() || !comenzi.any { it["modelId"]?.toString() == modelSelectatId })) {
            val primul = comenzi.find { it["stare"]?.toString() == "In Lucru" } ?: comenzi.first()
            modelSelectatId = primul["modelId"]?.toString() ?: ""
        }
        seIncarca = false
    }

    LaunchedEffect(Unit) {
        incarcaDate()
    }

    val modelActiv = listaComenzi.find { it["modelId"]?.toString() == modelSelectatId }
    val retetaBOM = (modelActiv?.get("retetaBOM") as? List<*>) ?: emptyList<Any>()
    val cantitateScauneTinta = (modelActiv?.get("cantitateScaune") as? Number)?.toInt() ?: 0
    val modelNumeText = modelActiv?.get("modelNume")?.toString() ?: "Produs"


    fun parseazaReper(nod: Any?): WebReperTrasabilitate {
        val map = nod as? Map<*, *> ?: emptyMap<Any, Any>()
        val rId = map["reperId"]?.toString() ?: ""
        val denumire = map["denumirePiesa"]?.toString() ?: rId
        val buc = (map["cantitateNecesara"] as? Number)?.toInt() ?: 1
        val atelier = map["atelierAsociat"]?.toString() ?: "Atelier1"
        val faza = map["fazaPrelucrare"]?.toString() ?: ""
        val subansamblu = map["subansambluDestinatie"]?.toString() ?: ""

        val tintaTotala = cantitateScauneTinta * buc
        val realizat = listaIstoricProductie
            .filter {
                val codDoc = it["articolId"]?.toString() ?: ""
                val denDoc = it["denumirePiesa"]?.toString() ?: ""
                val atDoc = it["atelier"]?.toString() ?: ""

                val matchArticol = codDoc.equals(rId, ignoreCase = true) ||
                                   denDoc.equals(denumire, ignoreCase = true) ||
                                   codDoc.contains(rId, ignoreCase = true) ||
                                   rId.contains(codDoc, ignoreCase = true)

                val matchAtelier = atDoc.equals(atelier, ignoreCase = true) ||
                                   (atelier == "Atelier0" && (atDoc.equals("AtelierO", ignoreCase = true) || atDoc.contains("Atelier 0")))
                matchArticol && matchAtelier
            }
            .sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }

        val idDocStoc = "${rId}_$atelier"
        val stocPeRaft = (listaStocuriFaze.find {
            it["idDoc"]?.toString()?.equals(idDocStoc, ignoreCase = true) == true ||
            it["reperId"]?.toString()?.equals(rId, ignoreCase = true) == true ||
            it["reperDenumire"]?.toString()?.equals(denumire, ignoreCase = true) == true ||
            it["denumire"]?.toString()?.equals(denumire, ignoreCase = true) == true
        }?.get("stocDisponibil") as? Number)?.toInt() ?: 0

        // Realizat strict în producție vs Procent acoperire totală
        val procentProductie = if (tintaTotala > 0) (realizat.toFloat() / tintaTotala).coerceIn(0f, 1f) else 0f

        return WebReperTrasabilitate(
            reperId = rId,
            denumire = denumire,
            bucPerScaun = buc,
            tintaTotala = tintaTotala,
            realizat = realizat,
            stocPeRaft = stocPeRaft,
            procent = procentProductie, // Arată procentul efectiv realizat în producție
            atelier = atelier,
            fazaPrelucrare = faza,
            subansambluDestinatie = subansamblu
        )
    }

    val repereParsed = retetaBOM.map { parseazaReper(it) }

    val pieseAtelier0 = repereParsed.filter { it.atelier == "Atelier0" }
    val pieseAtelier1 = repereParsed.filter { it.atelier == "Atelier1" }
    val pieseAtelier2 = repereParsed.filter { it.atelier == "Atelier2" }
    val pieseAtelier3 = repereParsed.filter { it.atelier == "Atelier3" }
    val pieseAtelier4 = repereParsed.filter { it.atelier == "Atelier4" }

    val realizatProdusFinit = listaIstoricProductie
        .filter {
            val matchModel = it["articolId"]?.toString() == modelSelectatId ||
                             it["modelId"]?.toString() == modelSelectatId ||
                             it["modelNumeScaun"]?.toString()?.equals(modelNumeText, ignoreCase = true) == true
            val matchAt = it["atelier"]?.toString() == "Atelier4"
            matchModel && matchAt
        }
        .sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }
    val procentFinal = if (cantitateScauneTinta > 0) (realizatProdusFinit.toFloat() / cantitateScauneTinta).coerceIn(0f, 1f) else 0f

    // Identificare gâtuire
    val reperCauzaGatuire = repereParsed.filter { it.procent < 1f }.minByOrNull { it.procent }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
            .padding(24.dp)
    ) {
        // HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Trasabilitate & Arbore Tehnologic Produs",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Vizualizare interactivă flux componente și detecție blocaje asamblare",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            incarcaDate()
                        }
                    },
                    enabled = !seIncarca,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Text(if (seIncarca) "⏳ Se actualizează..." else "Refresh Date", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val repereMap = repereParsed.map {
                            mapOf(
                                "reperId" to it.reperId,
                                "denumire" to it.denumire,
                                "atelier" to it.atelier,
                                "bucPerScaun" to it.bucPerScaun,
                                "tintaTotala" to it.tintaTotala,
                                "realizat" to it.realizat,
                                "stocPeRaft" to it.stocPeRaft
                            )
                        }
                        onExportPdf(modelNumeText, cantitateScauneTinta, repereMap, listaIstoricProductie)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Export PDF A4", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(onClick = onBackClick) {
                    Text("Înapoi")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Diagnostic / Debug Bar
        val primulReper = repereParsed.firstOrNull()
        if (primulReper != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {

                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Selector model produs
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listaComenzi.distinctBy { it["modelId"]?.toString() }.forEach { comanda ->
                val mId = comanda["modelId"]?.toString() ?: ""
                val mNume = comanda["modelNume"]?.toString() ?: "Produs"
                val esteSelectat = (modelSelectatId == mId)
                FilterChip(
                    selected = esteSelectat,
                    onClick = { modelSelectatId = mId },
                    label = { Text(mNume.uppercase(), fontWeight = FontWeight.Bold) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (seIncarca) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Banner Gâtuire
                if (reperCauzaGatuire != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5F5)), border = BorderStroke(1.dp, Color(0xFFF1AEB5))
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("", fontSize = 28.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("GÂTUIRE DETECTATĂ PE LINIA DE PRODUCȚIE!", fontWeight = FontWeight.Black, color = Color(0xFFC53030), fontSize = 15.sp)
                                    Text(
                                        "Piesa critică blocantă: ${reperCauzaGatuire.denumire} (Cod: ${reperCauzaGatuire.reperId}) în ${reperCauzaGatuire.atelier}. Doar ${(reperCauzaGatuire.procent * 100).toInt()}% realizat!",
                                        color = Color(0xFF5C636A),
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Atelier 0: Croi / Pregătire
                if (pieseAtelier0.isNotEmpty()) {
                    item {
                        CardEtapaArbore(
                            titlu = "ATELIERUL 0: Prelucrare",
                            repere = pieseAtelier0,
                            reperSelectatId = reperSelectatPtDetalii,
                            idReperBlocant = reperCauzaGatuire?.reperId,
                            culoare = Color(0xFF388E3C),
                            onSelectReper = { rId ->
                                reperSelectatPtDetalii = if (reperSelectatPtDetalii == rId) null else rId
                            }
                        )
                    }
                }

                // Atelier 1: Tâmplărie / Prelucrare
                if (pieseAtelier1.isNotEmpty()) {
                    item {
                        CardEtapaArbore(
                            titlu = "ATELIERUL 1: Digital print",
                            repere = pieseAtelier1,
                            reperSelectatId = reperSelectatPtDetalii,
                            idReperBlocant = reperCauzaGatuire?.reperId,
                            culoare = Color(0xFF795548),
                            onSelectReper = { rId ->
                                reperSelectatPtDetalii = if (reperSelectatPtDetalii == rId) null else rId
                            }
                        )
                    }
                }

                // Atelier 2: Montaj Subansamble
                if (pieseAtelier2.isNotEmpty()) {
                    item {
                        CardEtapaArbore(
                            titlu = "ATELIERUL 2: MONTAJ SUBANSAMBLE",
                            repere = pieseAtelier2,
                            reperSelectatId = reperSelectatPtDetalii,
                            idReperBlocant = reperCauzaGatuire?.reperId,
                            culoare = Color(0xFFE65100),
                            onSelectReper = { rId ->
                                reperSelectatPtDetalii = if (reperSelectatPtDetalii == rId) null else rId
                            }
                        )
                    }
                }

                // Atelier 3: Vopsitorie
                if (pieseAtelier3.isNotEmpty()) {
                    item {
                        CardEtapaArbore(
                            titlu = "ATELIERUL 3: FINISAJ & VOPSITORIE",
                            repere = pieseAtelier3,
                            reperSelectatId = reperSelectatPtDetalii,
                            idReperBlocant = reperCauzaGatuire?.reperId,
                            culoare = Color(0xFF00838F),
                            onSelectReper = { rId ->
                                reperSelectatPtDetalii = if (reperSelectatPtDetalii == rId) null else rId
                            }
                        )
                    }
                }

                // Atelier 4: Ambalare Finală
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("", fontSize = 24.sp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("ATELIERUL 4: TAPIȚERIE & AMBALAJ FINAL", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                                        Text("Ambalare cutii, montaj final și produs comercializat", fontSize = 13.sp, color = Color(0xFF5C636A))
                                    }
                                }
                                Text("${(procentFinal * 100).toInt()}%", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFF1D4ED8))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { procentFinal },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                trackColor = Color(0xFFE9ECEF),
                                color = Color(0xFF1D4ED8)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Realizat: $realizatProdusFinit / $cantitateScauneTinta buc ambalate complet",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF212529)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CardEtapaArbore(
    titlu: String,
    repere: List<WebReperTrasabilitate>,
    reperSelectatId: String?,
    idReperBlocant: String?,
    culoare: Color,
    onSelectReper: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(titlu, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = culoare)
            Spacer(modifier = Modifier.height(12.dp))

            repere.forEach { reper ->
                val esteBlocaj = reper.reperId == idReperBlocant
                val esteSelectat = reper.reperId == reperSelectatId

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectReper(reper.reperId) }
                        .border(
                            width = if (esteBlocaj) 2.dp else 1.dp,
                            color = if (esteBlocaj) Color(0xFFC53030) else ConturMeniu,
                            shape = RoundedCornerShape(8.dp)
                        ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (esteBlocaj) Color(0xFFFFF5F5) else Color(0xFFF8F9FA)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(reper.denumire, fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 14.sp)
                                Text("Cod: ${reper.reperId}  •  ${reper.atelier}", fontSize = 12.sp, color = Color(0xFF5C636A))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "Realizat: ${reper.realizat} / ${reper.tintaTotala} buc",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (reper.procent >= 1f) Color(0xFF1B5E20) else Color(0xFFB45309)
                                    )
                                    Text(
                                        "Stoc Raft: ${reper.stocPeRaft} buc",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                                Text(
                                    "${(reper.procent * 100).toInt()}%",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = if (reper.procent >= 1f) Color(0xFF1B5E20) else Color(0xFFB45309)
                                )
                            }
                        }

                        AnimatedVisibility(visible = esteSelectat) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .background(Color(0xFFF1F3F5), RoundedCornerShape(6.dp))
                                    .padding(10.dp)
                            ) {
                                Text("Detalii Trasabilitate & Stoc:", fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20), fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("• Bucăți necesare per scaun: ${reper.bucPerScaun} buc", fontSize = 12.sp, color = Color(0xFF5C636A))
                                Text("• Stoc fizic intermediar disponibil pe raft: ${reper.stocPeRaft} buc", fontSize = 12.sp, color = Color(0xFF5C636A))
                                Text("• Rămas de produs pentru întreg lotul: ${(reper.tintaTotala - reper.realizat).coerceAtLeast(0)} buc", fontSize = 12.sp, color = Color(0xFF5C636A))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
