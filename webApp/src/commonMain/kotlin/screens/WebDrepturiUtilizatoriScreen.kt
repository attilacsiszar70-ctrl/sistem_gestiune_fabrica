package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import cont.creeazaUtilizator
import cont.schimbaPin
import cont.stergeUtilizator
import firebase.EroareBaza
import firebase.FirestoreRestApi
import firebase.RezultatScriere
import firebase.Scriere
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Aceleași drepturi ca în DrepturiUtilizatoriScreen.kt de pe Android
private val DREPTURI = listOf(
    "doar_citire" to "Mod doar citire (fără raportare sau modificare)",
    "administrare_drepturi" to "Reglare drepturi operatori",
    "lansare_planuri" to "Lansare planuri",
    "retete_nomenclator" to "Nomenclator rețete (BOM)",
    "rapoarte_analiza" to "Rapoarte producție",
    "dashboard" to "Analiză predictivă",
    "gestiune_cerneluri" to "Cerneluri imprimare",
    "gestiune_consumabile" to "Consumabile și auxiliare",
    "sarcini_maistri" to "Sarcini maiștri",
    "mentenanta_utilaje" to "Inginer mentenanță",
    "responsabil_scule" to "Responsabil scule (pe atelierele bifate)"
)
private val ATELIERE = (0..4).map { "Atelier$it" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebDrepturiUtilizatoriScreen(api: FirestoreRestApi, userData: Map<String, Any?>, onBackClick: () -> Unit) {
    val domeniu = rememberCoroutineScope()
    var utilizatori by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var seIncarca by remember { mutableStateOf(true) }
    var ocupat by remember { mutableStateOf(false) }
    var deschis by remember { mutableStateOf("") }
    var mesaj by remember { mutableStateOf("") }
    var esteEroare by remember { mutableStateOf(false) }
    var dialogNou by remember { mutableStateOf(false) }
    var dialogPin by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var dialogStergere by remember { mutableStateOf<Map<String, Any?>?>(null) }

    suspend fun incarca() {
        try {
            utilizatori = api.citesteLista("utilizatori_sistem").sortedBy { numeAfisat(it).lowercase() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            esteEroare = true
            mesaj = "Lista nu a putut fi citită. " + ((e as? EroareBaza)?.message ?: "Verificați conexiunea la internet.")
        }
        seIncarca = false
    }
    LaunchedEffect(Unit) { incarca() }

    /** [actiune] întoarce mesajul erorii sau null la succes. */
    fun executa(succes: String, dupaSucces: () -> Unit = {}, actiune: suspend () -> String?) {
        ocupat = true
        domeniu.launch {
            val eroare = actiune()
            esteEroare = eroare != null
            mesaj = eroare ?: succes
            if (eroare == null) dupaSucces()
            incarca()
            ocupat = false
        }
    }

    fun comuta(user: Map<String, Any?>, harta: String, cheie: String, valoare: Boolean) = executa("Drept salvat pentru ${numeAfisat(user)}.") {
        val noi = (user[harta] as? Map<*, *>).orEmpty().entries.associate { it.key.toString() to it.value } + (cheie to valoare)
        if (api.scrieAtomic(listOf(Scriere("utilizatori_sistem", user["idDoc"].toString(), mapOf(harta to noi)))) == RezultatScriere.OK) null
        else "Dreptul nu s-a putut salva."
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { AntetEcran("Reglare drepturi", "Conturile și PIN-urile sunt aceleași pe telefon și pe web", onBackClick) }
        item {
            Button(onClick = { mesaj = ""; dialogNou = true }, enabled = !ocupat) { Text("Adaugă operator nou") }
            if (mesaj.isNotEmpty() && !dialogNou && dialogPin == null) {
                Text(mesaj, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (esteEroare) Color(0xFFC53030) else Color(0xFF198754))
            }
            if (seIncarca || ocupat) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        items(utilizatori, key = { it["idDoc"].toString() }) { user ->
            val id = user["idDoc"].toString()
            val estePropriul = id == userData["idDoc"]?.toString()
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, ConturMeniu)
            ) {
                val comutaDeschis = { deschis = if (deschis == id) "" else id }
                Column {
                    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = comutaDeschis).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(numeAfisat(user), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                            Text("${user["username"] ?: id} • ${user["functie"] ?: "Funcție nespecificată"}", fontSize = 12.sp, color = Color(0xFF5C636A))
                        }
                        TextButton(onClick = comutaDeschis) { Text(if (deschis == id) "Închide" else "Drepturi") }
                    }
                    if (deschis == id) Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                        fun are(harta: String, cheie: String) = (user[harta] as? Map<*, *>)?.get(cheie)?.toString() == "true"
                        HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp), color = ConturMeniu)
                        PeColoane(DREPTURI) { (cheie, eticheta) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = are("drepturiFerestre", cheie), enabled = !ocupat, onCheckedChange = { comuta(user, "drepturiFerestre", cheie, it) })
                                Text(eticheta, fontSize = 13.sp)
                            }
                        }
                        Text("Raportare pe ateliere", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF495057), modifier = Modifier.padding(top = 8.dp))
                        FlowRow {
                            ATELIERE.forEach { at ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                                    Checkbox(checked = are("drepturiAteliere", at), enabled = !ocupat, onCheckedChange = { comuta(user, "drepturiAteliere", at, it) })
                                    Text(at.replace("Atelier", "Atelierul "), fontSize = 13.sp)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            OutlinedButton(onClick = { mesaj = ""; dialogPin = user }, enabled = !ocupat) { Text("Schimbă PIN-ul") }
                            if (!estePropriul) TextButton(onClick = { dialogStergere = user }, enabled = !ocupat) { Text("Șterge contul", color = Color(0xFFC53030)) }
                        }
                    }
                }
            }
        }
    }

    if (dialogNou) {
        var nume by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var functie by remember { mutableStateOf("Operator") }
        DialogFormular("Operator nou", mesaj, ocupat, listOf(nume, username, pin, functie).none { it.isBlank() }, { dialogNou = false }, {
            executa("Operatorul $nume a fost înregistrat.", { dialogNou = false }) {
                creeazaUtilizator(api, username, pin, mapOf(
                    "nume" to nume.trim(),
                    "functie" to functie.trim(),
                    "drepturiFerestre" to DREPTURI.associate { it.first to false },
                    "drepturiAteliere" to ATELIERE.associateWith { false }
                ))
            }
        }) {
            OutlinedTextField(nume, { nume = it }, label = { Text("Nume și prenume") }, singleLine = true)
            OutlinedTextField(username, { username = it }, label = { Text("Nume utilizator (fără spații)") }, singleLine = true)
            CampPin(pin) { pin = it }
            OutlinedTextField(functie, { functie = it }, label = { Text("Funcție / Departament") }, singleLine = true)
        }
    }

    dialogPin?.let { user ->
        var pin by remember { mutableStateOf("") }
        DialogFormular("PIN nou pentru ${numeAfisat(user)}", mesaj, ocupat, pin.length >= 4, { dialogPin = null }, {
            executa("PIN schimbat pentru ${numeAfisat(user)}.", { dialogPin = null }) { schimbaPin(api, user, pin) }
        }) {
            Text("PIN-ul vechi nu va mai funcționa, iar utilizatorul trebuie să se conecteze din nou.", fontSize = 13.sp)
            CampPin(pin) { pin = it }
        }
    }

    dialogStergere?.let { user ->
        DialogFormular("Ștergeți contul ${numeAfisat(user)}?", "", ocupat, true, { dialogStergere = null }, {
            dialogStergere = null
            executa("Contul a fost șters.") { if (stergeUtilizator(api, user)) null else "Contul nu s-a putut șterge." }
        }, confirma = "Șterge") {
            Text("Utilizatorul nu se va mai putea conecta pe telefon sau pe web. Raportările lui rămân în istoric.", fontSize = 13.sp)
        }
    }
}

private fun numeAfisat(user: Map<String, Any?>) = user["nume"]?.toString()?.ifBlank { null } ?: user["username"]?.toString() ?: user["idDoc"].toString()

@Composable
private fun CampPin(pin: String, onSchimba: (String) -> Unit) = OutlinedTextField(
    value = pin,
    onValueChange = { text -> onSchimba(text.filter { it.isDigit() }.take(8)) },
    label = { Text("Cod PIN (4-8 cifre)") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    singleLine = true
)

@Composable
private fun DialogFormular(
    titlu: String, mesaj: String, ocupat: Boolean, complet: Boolean,
    onInchide: () -> Unit, onConfirma: () -> Unit, confirma: String = "Salvează",
    continut: @Composable ColumnScope.() -> Unit
) = AlertDialog(
    onDismissRequest = { if (!ocupat) onInchide() },
    title = { Text(titlu, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            continut()
            if (mesaj.isNotEmpty()) Text(mesaj, color = Color(0xFFC53030), fontSize = 13.sp)
        }
    },
    confirmButton = { TextButton(onClick = onConfirma, enabled = !ocupat && complet) { Text(confirma) } },
    dismissButton = { TextButton(onClick = onInchide, enabled = !ocupat) { Text("Anulează") } }
)
