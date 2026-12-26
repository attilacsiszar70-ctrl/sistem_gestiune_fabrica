package screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import firebase.FirestoreRestApi
import kotlinx.coroutines.launch

@Composable
fun WebFisaZilnicaOperatoriScreen(
    api: FirestoreRestApi,
    onBackClick: () -> Unit
) {
    var istoricProductie by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var operatorSelectat by remember { mutableStateOf<String?>(null) }
    var seIncarca by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        istoricProductie = api.getCollection("istoric_productie")
        seIncarca = false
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
                    text = "Fișă Zilnică Operatori",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Centralizator piese realizate și randament per angajat",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }
            OutlinedButton(onClick = onBackClick) {
                Text("Înapoi")
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (seIncarca) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            val operatoriUnici = istoricProductie
                .mapNotNull { it["operator"]?.toString() }
                .filter { it.isNotEmpty() }
                .distinct()

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Filtru Operator:", fontWeight = FontWeight.Bold, color = Color(0xFF212529))
                FilterChip(
                    selected = operatorSelectat == null,
                    onClick = { operatorSelectat = null },
                    label = { Text("Toți Operatorii") }
                )
                operatoriUnici.forEach { op ->
                    FilterChip(
                        selected = operatorSelectat == op,
                        onClick = { operatorSelectat = op },
                        label = { Text(op) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val dateFiltrate = if (operatorSelectat == null) {
                istoricProductie
            } else {
                istoricProductie.filter { it["operator"]?.toString() == operatorSelectat }
            }

            val totalPieseOk = dateFiltrate.sumOf { (it["cantitateOk"] as? Number)?.toLong() ?: 0L }
            val totalRebuturi = dateFiltrate.sumOf { (it["cantitateRebut"] as? Number)?.toLong() ?: 0L }

            // Card Sumar
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TOTAL PIESE OK", fontSize = 13.sp, color = Color(0xFF5C636A), fontWeight = FontWeight.Bold)
                        Text("$totalPieseOk buc", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF1B5E20))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TOTAL REBUTURI", fontSize = 13.sp, color = Color(0xFF5C636A), fontWeight = FontWeight.Bold)
                        Text("$totalRebuturi buc", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFFC53030))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TOTAL DECLARĂRI", fontSize = 13.sp, color = Color(0xFF5C636A), fontWeight = FontWeight.Bold)
                        Text("${dateFiltrate.size} operațiuni", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF212529))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text("Raportări Detaliate:", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF212529))
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dateFiltrate) { item ->
                    val op = item["operator"]?.toString() ?: "Operator"
                    val art = item["articolId"]?.toString() ?: item["modelId"]?.toString() ?: "Piesă"
                    val atelier = item["atelier"]?.toString() ?: "Atelier"
                    val ok = item["cantitateOk"] ?: 0
                    val reb = item["cantitateRebut"] ?: 0

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(art, fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 15.sp)
                                Text("Operator: $op  •  Sector: $atelier", fontSize = 13.sp, color = Color(0xFF5C636A))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("OK: $ok buc", fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20), fontSize = 15.sp)
                                if ((reb as? Number)?.toLong() ?: 0L > 0L) {
                                    Text("Rebut: $reb buc", fontWeight = FontWeight.Bold, color = Color(0xFFC53030), fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
