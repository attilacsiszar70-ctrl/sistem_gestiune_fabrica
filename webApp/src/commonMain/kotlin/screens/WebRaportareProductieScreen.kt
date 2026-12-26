package screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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
import kotlinx.coroutines.launch
import productie.*

private val Verde = Color(0xFF198754)
private val Rosu = Color(0xFFC53030)
private val Inchis = Color(0xFF212529)
private val Gri = Color(0xFF5C636A)

@Composable
fun WebRaportareProductieScreen(
    api: FirestoreRestApi,
    userData: Map<String, Any?>,
    atelierInitial: String,
    onBackClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    // Același cod de operator ca pe Android, ca raportările să apară în istoricul și fișa lui
    val operator = userData["username"]?.toString()?.trim().orEmpty()
    val ateliere = remember(userData) { ateliereCuDreptDeRaportare(userData) }

    var atelierCurent by remember { mutableStateOf(atelierInitial.takeIf { it in ateliere } ?: ateliere.firstOrNull() ?: "") }
    var cautare by remember { mutableStateOf("") }
    var comenzi by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var stocuri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var istoric by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }
    var seSalveaza by remember { mutableStateOf(false) }
    var mesaj by remember { mutableStateOf("") }
    var mesajEroare by remember { mutableStateOf(false) }

    // Formularul cardului deschis. ID-ul se alege la deschidere, ca o reîncercare să nu dubleze raportul.
    var cardDeschis by remember { mutableStateOf("") }
    var idRaport by remember { mutableStateOf("") }

    suspend fun incarca() {
        seIncarca = true
        comenzi = api.getCollection("comenzi_productie")
        stocuri = api.getCollection("stocuri_faze")
        istoric = api.getCollection("istoric_productie")
        seIncarca = false
    }

    LaunchedEffect(Unit) { incarca() }

    val piese = remember(comenzi, stocuri, istoric, ateliere) { pieseDeRaportat(comenzi, stocuri, istoric, ateliere) }
    val pieseAfisate = piese.filter {
        it.atelier == atelierCurent && (cautare.isBlank() ||
            it.denumire.contains(cautare.trim(), ignoreCase = true) || it.modelNume.contains(cautare.trim(), ignoreCase = true))
    }
    val acum = acumMs()
    val raportariAzi = istoric.filter {
        it["operator"]?.toString() == operator && it["atelier"]?.toString() == atelierCurent &&
            esteAziInRomania((it["timestamp"] as? Number)?.toLong() ?: 0L, acum)
    }.sortedByDescending { (it["timestamp"] as? Number)?.toLong() ?: 0L }

    fun salveaza(piesa: PiesaRaportare, conforme: Int, neconforme: Int, motiv: String) {
        seSalveaza = true
        mesaj = ""
        coroutineScope.launch {
            val moment = acumMs()
            val rezultat = salveazaRaport(api, piesa, conforme, neconforme, motiv, operator, idRaport, moment)
            mesajEroare = rezultat == RezultatScriere.EROARE
            if (mesajEroare) {
                mesaj = "Raportarea nu s-a confirmat. Verificați conexiunea și apăsați din nou „Confirmă”; nu se va dubla."
            } else {
                mesaj = "Raportare salvată: ${piesa.denumire}, $conforme conforme" + if (neconforme > 0) ", $neconforme neconforme" else ""
                cardDeschis = ""
                incarca()
            }
            seSalveaza = false
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        modifier = Modifier.fillMaxSize().background(Color(0xFFF8F9FA)).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Raportare Schimb Live", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Inchis)
                        Text("Cont activ: $operator", fontSize = 13.sp, color = Gri)
                    }
                    OutlinedButton(onClick = { coroutineScope.launch { incarca() } }, enabled = !seIncarca && !seSalveaza) {
                        Text("Actualizează")
                    }
                    OutlinedButton(onClick = onBackClick, enabled = !seSalveaza) { Text("Înapoi") }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ateliere.forEach { at ->
                        FilterChip(
                            selected = atelierCurent == at,
                            onClick = { atelierCurent = at; cardDeschis = "" },
                            enabled = !seSalveaza,
                            label = { Text(at.replace("Atelier", "Atelierul ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = cautare,
                    onValueChange = { cautare = it },
                    placeholder = { Text("Caută reperul (ex: traversa)") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (mesaj.isNotEmpty()) Text(mesaj, color = if (mesajEroare) Rosu else Verde, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                if (seIncarca) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                val textGol = when {
                    ateliere.isEmpty() -> "Nu aveți drept de raportare în niciun atelier."
                    seIncarca -> ""
                    comenzi.isEmpty() -> "Comenzile nu s-au putut încărca. Apăsați „Actualizează”."
                    pieseAfisate.isEmpty() -> "Niciun reper de raportat aici."
                    else -> ""
                }
                if (textGol.isNotEmpty()) Text(textGol, color = Gri, fontSize = 14.sp)
            }
        }

        items(pieseAfisate, key = { "${it.reperId}|${it.atelier}|${it.modelId}" }) { piesa ->
            val cheie = "${piesa.reperId}|${piesa.atelier}|${piesa.modelId}"
            CardPiesa(
                piesa = piesa,
                deschis = cardDeschis == cheie,
                seSalveaza = seSalveaza,
                poateSalva = operator.isNotEmpty() && !seIncarca,
                onDeschide = { cardDeschis = cheie; idRaport = "${operator}_${acumMs()}"; mesaj = "" },
                onInchide = { cardDeschis = "" },
                onConfirma = { ok, nok, motiv -> salveaza(piesa, ok, nok, motiv) }
            )
        }

        if (raportariAzi.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Raportările tale de azi:", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Inchis, modifier = Modifier.padding(top = 12.dp))
            }
            items(raportariAzi) { r ->
                val ora = dataOraRomania((r["timestamp"] as? Number)?.toLong() ?: 0L)
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F5)), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(r["modelNumeScaun"]?.toString().orEmpty().uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(r["denumirePiesa"]?.toString() ?: r["articolId"]?.toString() ?: "Reper", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Inchis)
                        Text("Cantitate: ${r["cantitateOk"] ?: 0} buc | Ora: ${doua(ora.ora)}:${doua(ora.minut)}", fontSize = 13.sp, color = Gri)
                        val nok = (r["cantitateRebut"] as? Number)?.toInt() ?: 0
                        if (nok > 0) Text("Neconforme: $nok buc", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Rosu)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardPiesa(
    piesa: PiesaRaportare,
    deschis: Boolean,
    seSalveaza: Boolean,
    poateSalva: Boolean,
    onDeschide: () -> Unit,
    onInchide: () -> Unit,
    onConfirma: (Int, Int, String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(piesa.modelNume.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(piesa.denumire, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Inchis)
                    Text("Pe Raft: ${piesa.stocPeRaft} buc", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (piesa.stocPeRaft < 0) Rosu else Color(0xFF0284C7))
                    TextNeconforme(piesa.neconforme, piesa.realizat)
                    if (piesa.faza.isNotBlank()) Text("Faza: ${piesa.faza}", fontSize = 12.sp, color = Gri)
                }
                Text("${piesa.procent}%", fontSize = 24.sp, fontWeight = FontWeight.Black, color = if (piesa.procent >= 100) Verde else MaterialTheme.colorScheme.tertiary)
            }
            LinearProgressIndicator(progress = { piesa.procent / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), trackColor = Color(0xFFE9ECEF))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Valoare("ȚINTĂ", "${piesa.tinta}", Inchis)
                    Valoare("REALIZAT", "${piesa.realizat}", Verde)
                    Valoare("RĂMAS", "${piesa.ramas}", Color(0xFFDC3545))
                }
                if (!deschis) {
                    Button(onClick = onDeschide, enabled = !seSalveaza && poateSalva, shape = RoundedCornerShape(8.dp)) {
                        Text("Raportează", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (deschis) {
                var okText by remember { mutableStateOf("") }
                var nokText by remember { mutableStateOf("") }
                var motiv by remember { mutableStateOf("") }
                val ok = okText.toIntOrNull() ?: 0
                val nok = nokText.toIntOrNull() ?: 0
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampCantitate("Conforme", okText, !seSalveaza, Modifier.weight(1f)) { okText = it }
                    CampCantitate("Neconforme", nokText, !seSalveaza, Modifier.weight(1f)) { nokText = it }
                }
                if (nok > 0) {
                    Text("Nu intră pe raft și nici la realizat, dar materialul lor se scade din stoc.", fontSize = 12.sp, color = Gri)
                    OutlinedTextField(
                        value = motiv,
                        onValueChange = { motiv = it.take(120) },
                        label = { Text("Motiv (opțional)") },
                        enabled = !seSalveaza,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onInchide, enabled = !seSalveaza, modifier = Modifier.weight(1f)) { Text("Anulează") }
                    Button(
                        onClick = { onConfirma(ok, nok, motiv) },
                        enabled = !seSalveaza && poateSalva && ok + nok > 0,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (seSalveaza) "Se salvează…" else "Confirmă") }
                }
            }
        }
    }
}

@Composable
private fun CampCantitate(eticheta: String, valoare: String, activ: Boolean, modifier: Modifier, onSchimba: (String) -> Unit) {
    OutlinedTextField(
        value = valoare,
        onValueChange = { text -> onSchimba(text.filter { it.isDigit() }.take(7)) },
        label = { Text(eticheta, maxLines = 1) },
        enabled = activ,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
private fun Valoare(eticheta: String, valoare: String, culoare: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(eticheta, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
        Text(valoare, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = culoare)
    }
}
