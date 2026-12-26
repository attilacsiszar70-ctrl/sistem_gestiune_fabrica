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
import productie.stocuriCuDenumiri

@Composable
fun WebDashboardAnalyticsScreen(
    api: FirestoreRestApi,
    onBackClick: () -> Unit
) {
    var listaStocuri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        listaStocuri = stocuriCuDenumiri(api.getCollection("stocuri_faze"), api.getCollection("comenzi_productie"))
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
                    text = "Dashboard Producție & Analytics",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Monitorizare stocuri intermediare și detecție gâtuiri",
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
            val gatuiri = listaStocuri.filter {
                val stoc = when (val s = it["stocDisponibil"]) {
                    is Number -> s.toLong()
                    is String -> s.toLongOrNull() ?: 0L
                    else -> 0L
                }
                stoc > 500
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ALERTE GÂTUIRI FLUX:",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (gatuiri.isEmpty()) Color(0xFF1B5E20) else Color(0xFFC53030)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (gatuiri.isEmpty()) {
                        Text("Flux de producție optim. Nu există stocuri intermediare blocate.", color = Color(0xFF5C636A))
                    } else {
                        gatuiri.forEach { b ->
                            Text(
                                "Blocaj la ${b["eticheta"]}! (${b["stocDisponibil"]} bucăți acumulate)",
                                color = Color(0xFFC53030),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text("Stocuri active pe faze:", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF212529))
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listaStocuri) { s ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${s["eticheta"]} (${s["detaliu"].toString().substringBefore(" •")})",
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF212529)
                            )
                            Text(
                                text = "${s["stocDisponibil"] ?: 0} buc",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }
                }
            }
        }
    }
}
