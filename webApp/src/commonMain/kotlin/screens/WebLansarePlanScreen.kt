package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import firebase.FirestoreRestApi
import firebase.RezultatScriere
import firebase.Scriere
import kotlinx.coroutines.launch
import productie.acumMs

/** Lansează produse existente în Nomenclator, ca pe Android: rețeta rămâne neatinsă, iar un lot aflat în lucru se suplimentează. */
@Composable
fun WebLansarePlanScreen(api: FirestoreRestApi, onBackClick: () -> Unit) {
    val domeniu = rememberCoroutineScope()
    var modele by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }
    var seSalveaza by remember { mutableStateOf(false) }
    var deschis by remember { mutableStateOf("") }
    var cantitate by remember { mutableStateOf("") }
    var mesaj by remember { mutableStateOf("") }
    var esteEroare by remember { mutableStateOf(false) }

    suspend fun incarca() {
        seIncarca = true
        modele = api.getCollection("comenzi_productie").filter { it["idDoc"] != "semifabricate_comune" }
            .sortedWith(compareBy({ it["stare"] != "In Lucru" }, { it["modelNume"]?.toString()?.lowercase() }))
        seIncarca = false
    }
    LaunchedEffect(Unit) { incarca() }

    fun scrie(campuri: Map<String, Any?>, incrementuri: Map<String, Long>, id: String, succes: String) {
        seSalveaza = true
        domeniu.launch {
            esteEroare = api.scrieAtomic(listOf(Scriere("comenzi_productie", id, campuri, incrementuri))) != RezultatScriere.OK
            mesaj = if (esteEroare) "Nu s-a putut salva. Verificați drepturile și conexiunea." else succes
            if (!esteEroare) { deschis = ""; cantitate = "" }
            incarca()
            seSalveaza = false
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { AntetEcran("Lansare planuri", "Alegeți un produs din Nomenclator și introduceți cantitatea", onBackClick) }
        item {
            if (mesaj.isNotEmpty()) Text(mesaj, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (esteEroare) Color(0xFFC53030) else Color(0xFF198754))
            if (seIncarca) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        items(modele, key = { it["idDoc"].toString() }) { model ->
            val id = model["idDoc"].toString()
            val nume = model["modelNume"]?.toString() ?: id
            val inLucru = model["stare"]?.toString() == "In Lucru"
            val existent = (model["cantitateScaune"] as? Number)?.toLong() ?: 0L
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, if (inLucru) Color(0xFFA5D6A7) else ConturMeniu)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(nume.uppercase(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212529))
                            Text(if (inLucru) "În lucru: $existent buc" else "În așteptare", fontSize = 13.sp, color = if (inLucru) VerdeMeniu else Color(0xFF5C636A))
                        }
                        if (deschis != id) Button(onClick = { deschis = id; cantitate = ""; mesaj = "" }, enabled = !seSalveaza) { Text(if (inLucru) "Suplimentează" else "Lansează") }
                    }
                    if (deschis == id) {
                        val buc = cantitate.toLongOrNull() ?: 0L
                        OutlinedTextField(
                            value = cantitate,
                            onValueChange = { text -> cantitate = text.filter { it.isDigit() }.take(6) },
                            label = { Text(if (inLucru) "Cantitatea de adăugat" else "Cantitatea totală a lotului") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { deschis = "" }, enabled = !seSalveaza, modifier = Modifier.weight(1f)) { Text("Anulează") }
                            Button(
                                onClick = {
                                    val lansare = mapOf("stare" to "In Lucru", "timestampLansare" to acumMs())
                                    if (inLucru) scrie(lansare, mapOf("cantitateScaune" to buc), id, "$nume: lot suplimentat cu $buc buc.")
                                    else scrie(lansare + ("cantitateScaune" to buc), emptyMap(), id, "$nume: lot de $buc buc lansat.")
                                },
                                enabled = !seSalveaza && buc > 0,
                                modifier = Modifier.weight(1f)
                            ) { Text("Confirmă") }
                        }
                    }
                }
            }
        }
    }
}
