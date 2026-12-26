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
import firebase.Scriere
import productie.acumMs
import kotlinx.coroutines.launch

@Composable
fun WebInventariereScreen(
    api: FirestoreRestApi,
    userData: Map<String, Any?>,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val numeOperator = userData["nume"]?.toString() ?: userData["username"]?.toString() ?: "Operator"

    var listaStocuri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }

    var idStocInventariat by remember { mutableStateOf<String?>(null) }
    var stocFapticText by remember { mutableStateOf("") }
    var observatiiInventar by remember { mutableStateOf("") }
    var seSalveaza by remember { mutableStateOf(false) }

    fun reincarca() {
        seIncarca = true
        coroutineScope.launch {
            listaStocuri = stocuriCuDenumiri(api.getCollection("stocuri_faze"), api.getCollection("comenzi_productie"))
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
                    text = "Inventariere Depozit & Faze de Lucru",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Responsabil inventar: $numeOperator  •  Comparare stoc scriptic cu cel faptic",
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
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(listaStocuri) { item ->
                    val idDoc = item["idDoc"]?.toString() ?: ""
                    val denumire = item["eticheta"].toString()
                    val detaliu = item["detaliu"].toString()
                    val stocScriptic = (item["stocDisponibil"] as? Number)?.toLong()
                        ?: (item["stoc"] as? Number)?.toLong()
                        ?: 0L

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(denumire, fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 16.sp)
                                    if (detaliu.isNotEmpty()) {
                                        Text(detaliu, fontSize = 13.sp, color = Color(0xFF5C636A))
                                    }
                                }
                                Text("Stoc Scriptic: $stocScriptic buc", fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20), fontSize = 15.sp)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            if (idStocInventariat == idDoc) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = stocFapticText,
                                        onValueChange = { stocFapticText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Stoc Faptic (numărat)") },
                                        modifier = Modifier.width(180.dp),
                                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF212529), unfocusedTextColor = Color(0xFF212529))
                                    )
                                    OutlinedTextField(
                                        value = observatiiInventar,
                                        onValueChange = { observatiiInventar = it },
                                        label = { Text("Motiv diferență / Observații") },
                                        modifier = Modifier.weight(1f),
                                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF212529), unfocusedTextColor = Color(0xFF212529))
                                    )
                                    Button(
                                        onClick = {
                                            val faptic = stocFapticText.toLongOrNull() ?: return@Button
                                            seSalveaza = true
                                            coroutineScope.launch {
                                                // Înregistrare proces verbal inventar
                                                val docPV = mapOf(
                                                    "articolId" to idDoc,
                                                    "stocVechiScriptic" to stocScriptic,
                                                    "stocNouFaptic" to faptic,
                                                    "diferenta" to (faptic - stocScriptic),
                                                    "responsabil" to numeOperator,
                                                    "observatii" to observatiiInventar,
                                                    "timestamp" to acumMs()
                                                )
                                                api.addDocument("istoric_inventariere", docPV)

                                                // Actualizare stoc la valoarea faptică
                                                val campStoc = if (item.containsKey("stocDisponibil")) "stocDisponibil" else "stoc"
                                                // Se scrie doar stocul, ca să nu suprascriem restul documentului cu date vechi
                                                api.scrieAtomic(listOf(Scriere("stocuri_faze", idDoc, mapOf(campStoc to faptic))))

                                                idStocInventariat = null
                                                stocFapticText = ""
                                                observatiiInventar = ""
                                                seSalveaza = false
                                                reincarca()
                                            }
                                        },
                                        enabled = !seSalveaza
                                    ) {
                                        Text("Validează")
                                    }
                                    OutlinedButton(
                                        onClick = { idStocInventariat = null },
                                        enabled = !seSalveaza
                                    ) {
                                        Text("Anulează", color = Color(0xFF5C636A))
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        idStocInventariat = idDoc
                                        stocFapticText = stocScriptic.toString()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF495057))
                                ) {
                                    Text("Numără / Înregistrează Inventar Faptic")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
