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
import productie.acumMs
import kotlinx.coroutines.launch

@Composable
fun WebGestiuneCerneluriScreen(
    api: FirestoreRestApi,
    userData: Map<String, Any?>,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var listaTranzactii by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }

    var tipTranzactie by remember { mutableStateOf("intrare") }
    var culoareSelectata by remember { mutableStateOf("Yellow") }
    var cantitateText by remember { mutableStateOf("") }
    var observatiiText by remember { mutableStateOf("") }
    var seSalveaza by remember { mutableStateOf(false) }

    val culori = listOf("Yellow", "Magenta", "Cyan", "Black")

    fun reincarca() {
        seIncarca = true
        coroutineScope.launch {
            listaTranzactii = api.getCollection("tranzactii_cerneluri")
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
                    text = "Gestiune Cerneluri Tipografie",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Înregistrare intrări și ieșiri cerneluri (CMYK)",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }
            OutlinedButton(onClick = onBackClick) {
                Text("Înapoi")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Adăugare tranzacție nouă
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Adaugă Mișcare Cerneală:", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF1B5E20))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = tipTranzactie == "intrare",
                            onClick = { tipTranzactie = "intrare" },
                            label = { Text("Intrare (+)") }
                        )
                        FilterChip(
                            selected = tipTranzactie == "iesire",
                            onClick = { tipTranzactie = "iesire" },
                            label = { Text("Ieșire (-)") }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        culori.forEach { c ->
                            FilterChip(
                                selected = culoareSelectata == c,
                                onClick = { culoareSelectata = c },
                                label = { Text(c) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = cantitateText,
                        onValueChange = { cantitateText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Cantitate (kg/L)") },
                        modifier = Modifier.width(160.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF212529), unfocusedTextColor = Color(0xFF212529))
                    )

                    OutlinedTextField(
                        value = observatiiText,
                        onValueChange = { observatiiText = it },
                        label = { Text("Observații (opțional)") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color(0xFF212529), unfocusedTextColor = Color(0xFF212529))
                    )

                    Button(
                        onClick = {
                            val cant = cantitateText.toLongOrNull() ?: 0L
                            if (cant <= 0L) return@Button
                            seSalveaza = true
                            coroutineScope.launch {
                                val doc = mapOf(
                                    "tip" to tipTranzactie,
                                    "culoare" to culoareSelectata,
                                    "cantitate" to cant,
                                    "operator" to (userData["nume"] ?: userData["username"] ?: "WebOperator"),
                                    "timestamp" to acumMs(),
                                    "observatii" to observatiiText
                                )
                                api.addDocument("tranzactii_cerneluri", doc)
                                cantitateText = ""
                                observatiiText = ""
                                seSalveaza = false
                                reincarca()
                            }
                        },
                        enabled = !seSalveaza,
                        modifier = Modifier.height(56.dp)
                    ) {
                        Text("Înregistrează", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text("Istoric Tranzacții Cerneluri:", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF212529))
        Spacer(modifier = Modifier.height(12.dp))

        if (seIncarca) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listaTranzactii) { tr ->
                    val tip = tr["tip"]?.toString() ?: "intrare"
                    val culoare = tr["culoare"]?.toString() ?: "Yellow"
                    val cant = tr["cantitate"] ?: 0
                    val op = tr["operator"]?.toString() ?: "Operator"
                    val obs = tr["observatii"]?.toString() ?: ""

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (tip == "intrare") "INTRARE" else "IEȘIRE",
                                        fontWeight = FontWeight.Bold,
                                        color = if (tip == "intrare") Color(0xFF1B5E20) else Color(0xFFC53030),
                                        fontSize = 14.sp
                                    )
                                    Text("Culoare: $culoare", fontWeight = FontWeight.Bold, color = Color(0xFF212529), fontSize = 16.sp)
                                    Text("• $cant unități", fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32), fontSize = 16.sp)
                                }
                                if (obs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Obs: $obs", fontSize = 13.sp, color = Color(0xFF5C636A))
                                }
                            }
                            Text("Op: $op", fontSize = 13.sp, color = Color(0xFF5C636A))
                        }
                    }
                }
            }
        }
    }
}
