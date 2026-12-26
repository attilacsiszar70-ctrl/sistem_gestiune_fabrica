package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import firebase.Scriere
import kotlinx.coroutines.launch

@Composable
fun WebNomenclatorBomScreen(
    api: FirestoreRestApi,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var listaModele by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var modelSelectat by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var seIncarca by remember { mutableStateOf(true) }

    // Dialog/Formular Reper Nou
    var arataDialogAdaugareReper by remember { mutableStateOf(false) }
    var reperIdNou by remember { mutableStateOf("") }
    var denumireReperNou by remember { mutableStateOf("") }
    var atelierSelectat by remember { mutableStateOf("Atelier1") }
    var cantitateNecesarText by remember { mutableStateOf("1") }
    var seSalveaza by remember { mutableStateOf(false) }

    fun reincarca() {
        seIncarca = true
        coroutineScope.launch {
            val docs = api.getCollection("nomenclator_modele")
            listaModele = if (docs.isNotEmpty()) docs else api.getCollection("comenzi_productie")
            if (modelSelectat != null) {
                val gasit = listaModele.find { it["idDoc"] == modelSelectat?.get("idDoc") }
                modelSelectat = gasit ?: listaModele.firstOrNull()
            } else {
                modelSelectat = listaModele.firstOrNull()
            }
            seIncarca = false
        }
    }

    LaunchedEffect(Unit) {
        reincarca()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Nomenclator Modele & Rețete BOM",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Configurare structură componente și necesar per scaun",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }
            OutlinedButton(onClick = onBackClick) {
                Text("Înapoi")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (seIncarca) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                // Coloana stângă: Listă Modele
                Card(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Modele Scaune:", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF212529))
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listaModele) { model ->
                                val nume = model["modelNume"]?.toString() ?: model["denumire"]?.toString() ?: "Model"
                                val cod = model["modelId"]?.toString() ?: model["idDoc"]?.toString() ?: ""
                                val esteSelectat = modelSelectat?.get("idDoc") == model["idDoc"]

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { modelSelectat = model },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (esteSelectat) Color(0xFFE8F5E9) else Color(0xFFF8F9FA)
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(nume, fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 16.sp)
                                        Text("Cod: $cod", fontSize = 13.sp, color = Color(0xFF5C636A))
                                    }
                                }
                            }
                        }
                    }
                }

                // Coloana dreaptă: Componente Rețetă BOM pentru modelul selectat
                Card(
                    modifier = Modifier.weight(2f).fillMaxHeight(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                ) {
                    val m = modelSelectat
                    if (m == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Selectează un model din stânga pentru a vedea rețeta BOM", color = Color(0xFF5C636A))
                        }
                    } else {
                        val numeM = m["modelNume"]?.toString() ?: m["denumire"]?.toString() ?: "Model"
                        val retetaList = (m["retetaBOM"] as? List<*>)?.filterIsInstance<Map<String, Any?>>() ?: emptyList()

                        Column(modifier = Modifier.padding(20.dp).fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Rețetă BOM: $numeM", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = Color(0xFF1B5E20))
                                    Text("Componente necesare pentru 1 bucată finită", fontSize = 13.sp, color = Color(0xFF5C636A))
                                }
                                Button(
                                    onClick = { arataDialogAdaugareReper = true }
                                ) {
                                    Text("Adaugă Piesă / Reper")
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            if (retetaList.isEmpty()) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("Nu există repere adăugate în această rețetă.", color = Color(0xFF5C636A))
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(retetaList) { reper ->
                                        val rId = reper["reperId"]?.toString() ?: ""
                                        val den = reper["denumirePiesa"]?.toString() ?: rId
                                        val atelier = reper["atelierAsociat"]?.toString() ?: "Atelier1"
                                        val cant = reper["cantitateNecesara"] ?: 1

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(den, fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 15.sp)
                                                    Text("Cod: $rId  •  $atelier", color = Color(0xFF5C636A), fontSize = 13.sp)
                                                }
                                                Text(
                                                    text = "$cant buc / scaun",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = Color(0xFF2E7D32)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (arataDialogAdaugareReper && modelSelectat != null) {
        val ateliere = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")
        AlertDialog(
            onDismissRequest = { arataDialogAdaugareReper = false },
            title = { Text("Adaugă Componentă în BOM", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = denumireReperNou,
                        onValueChange = { denumireReperNou = it },
                        label = { Text("Denumire Piesă (ex: Spătar Lemn)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reperIdNou,
                        onValueChange = { reperIdNou = it },
                        label = { Text("Cod Reper (ex: SP-01)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cantitateNecesarText,
                        onValueChange = { cantitateNecesarText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cantitate necesară per scaun") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Atelier / Sector asociat:", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ateliere.forEach { at ->
                            FilterChip(
                                selected = atelierSelectat == at,
                                onClick = { atelierSelectat = at },
                                label = { Text(at, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cant = cantitateNecesarText.toLongOrNull() ?: 1L
                        if (denumireReperNou.isEmpty() || reperIdNou.isEmpty()) return@Button
                        seSalveaza = true
                        coroutineScope.launch {
                            val idDoc = modelSelectat?.get("idDoc")?.toString() ?: ""
                            val retetaVeche = (modelSelectat?.get("retetaBOM") as? List<*>)
                                ?.filterIsInstance<Map<String, Any?>>()
                                ?: emptyList()
                            val reperNouMap = mapOf(
                                "reperId" to reperIdNou,
                                "denumirePiesa" to denumireReperNou,
                                "atelierAsociat" to atelierSelectat,
                                "cantitateNecesara" to cant
                            )
                            val nouaReteta = retetaVeche + reperNouMap
                            val colectie = if (listaModele.any { it["idDoc"] == idDoc }) "comenzi_productie" else "nomenclator_modele"
                            api.scrieAtomic(listOf(Scriere(colectie, idDoc, mapOf("retetaBOM" to nouaReteta))))

                            denumireReperNou = ""
                            reperIdNou = ""
                            seSalveaza = false
                            arataDialogAdaugareReper = false
                            reincarca()
                        }
                    },
                    enabled = !seSalveaza
                ) {
                    Text("Salvează")
                }
            },
            dismissButton = {
                TextButton(onClick = { arataDialogAdaugareReper = false }) {
                    Text("Anulează")
                }
            }
        )
    }
}
