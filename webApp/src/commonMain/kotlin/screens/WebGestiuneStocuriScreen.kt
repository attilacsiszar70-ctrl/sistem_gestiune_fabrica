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
import firebase.EroareBaza
import firebase.FirestoreRestApi
import productie.stocuriCuDenumiri
import firebase.Scriere
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun WebGestiuneStocuriScreen(
    api: FirestoreRestApi,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var listaStocuri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }
    var eroare by remember { mutableStateOf("") }

    var idStocEditat by remember { mutableStateOf<String?>(null) }
    var valoareNoua by remember { mutableStateOf("") }
    var seSalveaza by remember { mutableStateOf(false) }

    fun incarcaDate() {
        seIncarca = true
        coroutineScope.launch {
            try {
                listaStocuri = stocuriCuDenumiri(api.citesteLista("stocuri_faze"), api.citesteLista("comenzi_productie"))
                eroare = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                eroare = "Stocurile nu au putut fi citite. " + ((e as? EroareBaza)?.message ?: "Verificați conexiunea la internet.")
            }
            seIncarca = false
        }
    }

    LaunchedEffect(Unit) {
        incarcaDate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
            .padding(24.dp)
    ) {
        if (eroare.isNotEmpty()) Text(eroare, color = Color(0xFFC53030), fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Gestiune Stocuri Piese & Subansamble",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Ajustare rapidă și monitorizare în timp real a stocurilor",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { incarcaDate() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF495057))
                ) {
                    Text("Reîmprospătează")
                }
                OutlinedButton(onClick = onBackClick) {
                    Text("Înapoi")
                }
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
                    val stocCurent = item["stocDisponibil"] ?: item["stoc"] ?: 0

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = denumire,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF212529)
                                )
                                if (detaliu.isNotEmpty()) {
                                    Text(
                                        text = detaliu,
                                        fontSize = 13.sp,
                                        color = Color(0xFF5C636A)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                if (idStocEditat == idDoc) {
                                    OutlinedTextField(
                                        value = valoareNoua,
                                        onValueChange = { valoareNoua = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Nou stoc") },
                                        singleLine = true,
                                        modifier = Modifier.width(130.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF212529),
                                            unfocusedTextColor = Color(0xFF212529)
                                        )
                                    )
                                    Button(
                                        onClick = {
                                            val nr = valoareNoua.toLongOrNull() ?: return@Button
                                            seSalveaza = true
                                            coroutineScope.launch {
                                                val campStoc = if (item.containsKey("stocDisponibil")) "stocDisponibil" else "stoc"
                                                api.scrieAtomic(listOf(Scriere("stocuri_faze", idDoc, mapOf(campStoc to nr))))
                                                idStocEditat = null
                                                seSalveaza = false
                                                incarcaDate()
                                            }
                                        },
                                        enabled = !seSalveaza
                                    ) {
                                        Text("Salvează")
                                    }
                                    OutlinedButton(
                                        onClick = { idStocEditat = null },
                                        enabled = !seSalveaza
                                    ) {
                                        Text("Anulează", color = Color(0xFF5C636A))
                                    }
                                } else {
                                    Text(
                                        text = "$stocCurent buc",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1B5E20)
                                    )
                                    Button(
                                        onClick = {
                                            idStocEditat = idDoc
                                            valoareNoua = stocCurent.toString()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF495057))
                                    ) {
                                        Text("Modifică")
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
