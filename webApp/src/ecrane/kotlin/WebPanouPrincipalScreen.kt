package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cont.Drepturi
import com.example.sistem_gestiune_fabrica.screens.CardMentenantaScadenta
import com.example.sistem_gestiune_fabrica.screens.CardSculeScadente
import com.example.sistem_gestiune_fabrica.screens.FereastraCalendarLucru
import com.example.sistem_gestiune_fabrica.screens.areAvertizariUtilaje
import com.example.sistem_gestiune_fabrica.screens.sculeScadente
import com.example.sistem_gestiune_fabrica.screens.UtilajModel
import com.example.sistem_gestiune_fabrica.screens.VERSIUNE_APLICATIE
import com.example.sistem_gestiune_fabrica.screens.citesteUtilaj
import com.example.sistem_gestiune_fabrica.screens.mentenanteScadente
import com.example.sistem_gestiune_fabrica.screens.vedeAvertizareaMentenanta
import com.google.firebase.firestore.FirebaseFirestore
import productie.ateliereCuDreptDeRaportare
import productie.StocNegativ
import productie.cerneluriSub20
import productie.progresAtelier
import productie.stocuriNegative

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebPanouPrincipalScreen(
    firestore: FirebaseFirestore,
    userData: Map<String, Any?>,
    onNavigheazaLa: (String) -> Unit,
    onRaportare: (atelier: String) -> Unit,
    onLogout: () -> Unit
) {
    val drepturi = remember(userData) { Drepturi(userData) }
    val ateliereRaportare = remember(userData) { ateliereCuDreptDeRaportare(userData) }
    var comenzi by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var istoric by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var modelAles by remember { mutableStateOf("") }

    var stocuri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var cerneluri by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var toateComenzile by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var utilaje by remember { mutableStateOf<List<UtilajModel>>(emptyList()) }
    var eroare by remember { mutableStateOf("") }
    var calendarDeschis by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        fun asculta(colectie: String, primeste: (List<Map<String, Any?>>) -> Unit) {
            firestore.collection(colectie).addSnapshotListener { date, e ->
                if (date != null) primeste(date.documents.map { it.data.orEmpty() + ("idDoc" to it.id) }) else eroare = e?.message.orEmpty()
            }
        }
        asculta("comenzi_productie") { toate -> toateComenzile = toate; comenzi = toate.filter { it["stare"]?.toString() == "In Lucru" } }
        asculta("istoric_productie") { istoric = it }
        asculta("stocuri_faze") { stocuri = it }
        if (areAvertizariUtilaje(userData)) asculta("harta_utilaje") { utilaje = it.map { u -> citesteUtilaj(u["idDoc"].toString(), u) } }
        if (drepturi.are("gestiune_cerneluri")) asculta("tranzactii_cerneluri") { cerneluri = it }
    }
    val negative = remember(stocuri, toateComenzile) { stocuriNegative(stocuri, toateComenzile, userData, drepturi.sefSauAdmin) }
    val mentenante = remember(utilaje, toateComenzile, istoric) { if (vedeAvertizareaMentenanta(userData)) mentenanteScadente(utilaje, toateComenzile, istoric) else emptyList() }
    val scule = remember(utilaje, toateComenzile, istoric) { sculeScadente(userData, utilaje, toateComenzile, istoric) }
    val cerneluriPutine = remember(cerneluri) { cerneluriSub20(cerneluri) }
    val comanda = comenzi.find { it["modelId"]?.toString() == modelAles } ?: comenzi.firstOrNull()

    Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 1100.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Monitorizare fabrică", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                    Text("${userData["nume"] ?: userData["username"] ?: "Utilizator"} (${userData["functie"] ?: "Operator"})", fontSize = 13.sp, color = Color(0xFF5C636A))
                }
                MeniuCont(onDeconectare = onLogout)
            }

            if (eroare.isNotEmpty()) Text("Datele nu se pot actualiza. Verificați conexiunea și reîncărcați pagina. ($eroare)", fontSize = 13.sp, color = Color(0xFFC53030))
            CardMentenantaScadenta(mentenante) { onNavigheazaLa("HartaUtilajeFlux") }
            CardSculeScadente(scule) { onNavigheazaLa("HartaUtilajeFlux") }
            if (negative.isNotEmpty()) CardStocuriNegative(negative, drepturi.sefSauAdmin) { onNavigheazaLa("Inventariere") }
            if (cerneluriPutine.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF9E6)), border = BorderStroke(1.dp, Color(0xFFFFE08A))) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Stocuri scăzute de cerneluri", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color(0xFF856404))
                        Text("Sub 20 de unități: ${cerneluriPutine.joinToString(", ")}", fontSize = 12.sp, color = Color(0xFF856404))
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                comenzi.forEach { lot ->
                    val id = lot["modelId"]?.toString() ?: ""
                    val ales = lot === comanda
                    FilterChip(
                        modifier = Modifier.height(32.dp),
                        selected = ales,
                        onClick = { modelAles = id },
                        label = { Text((lot["modelNume"]?.toString() ?: "Scaun").uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Black) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE8F5E9), selectedLabelColor = VerdeMeniu, labelColor = Color.Black),
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = ales, selectedBorderColor = VerdeMeniu, selectedBorderWidth = 1.dp, borderColor = Color.LightGray)
                    )
                }
            }

            val progresScaune = progresAtelier(comanda, istoric, "Atelier4")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                border = BorderStroke(1.dp, Color(0xFFA5D6A7))
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Produs afișat acum", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E7D32))
                        Text((comanda?.get("modelNume")?.toString() ?: "Fără plan activ").uppercase(), fontSize = 22.sp, fontWeight = FontWeight.Black, color = VerdeMeniu)
                        Text(if (comanda == null) "Niciun plan în execuție curent" else progresScaune.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF455A64))
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                        CircularProgressIndicator(progress = { progresScaune.procent }, modifier = Modifier.fillMaxSize(), strokeWidth = 7.dp, trackColor = Color.White.copy(alpha = 0.5f), color = Color(0xFF2E7D32))
                        Text("${(progresScaune.procent * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Black, color = VerdeMeniu)
                    }
                }
            }

            val ateliere = listOf(
                Triple("Atelier0", "Prelucrare", Icons.Filled.PrecisionManufacturing),
                Triple("Atelier1", "Digital print", Icons.Filled.Print),
                Triple("Atelier2", "Montaj", Icons.Filled.Handyman),
                Triple("Atelier3", "Finisaj și vopsitorie", PictogramaPistolVopsit),
                Triple("Atelier4", "Tapițerie și ambalaj", PictogramaCutieCarton)
            )
            PeColoane(ateliere) { (cod, descriere, pictograma) ->
                val progres = progresAtelier(comanda, istoric, cod)
                CardSectorProgres(cod.replace("Atelier", "Atelierul "), descriere, pictograma, progres.procent, progres.text, cod in ateliereRaportare && drepturi.poateScrie) { onRaportare(cod) }
            }

            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.4f))

            // Aceleași opțiuni și condiții ca în MainActivity.kt
            val sef = drepturi.sefSauAdmin || drepturi.admin
            val sectiuni = listOf(
                "Producție" to buildList {
                    if (sef || drepturi.are("sarcini_maistri")) add(OptiuneMeniu("SarciniMaistri", "Sarcini maiștri", "Organizarea și urmărirea sarcinilor", Icons.Filled.Checklist))
                    if (drepturi.are("lansare_planuri")) add(OptiuneMeniu("LansarePlan", "Lansare planuri", "Lansarea logistică a planurilor", Icons.Filled.RocketLaunch))
                    add(OptiuneMeniu("HartaUtilajeFlux", "Hartă utilaje", "Utilaje și flux tehnologic", Icons.Filled.Map))
                    add(OptiuneMeniu("CalendarLucru", "Calendar de activitate", "Zile libere și schimburi, pe fabrică și pe sectoare", Icons.Filled.CalendarMonth))
                    add(OptiuneMeniu("TrasabilitateArbore", "Trasabilitate", "Trasabilitate și arbore produs", Icons.Filled.AccountTree))
                },
                "Stocuri și materiale" to buildList {
                    add(OptiuneMeniu("Inventariere", "Inventariere stocuri", "Verificarea și ajustarea stocurilor", Icons.Filled.Inventory2))
                    if (sef || drepturi.are("gestiune_consumabile")) add(OptiuneMeniu("GestiuneConsumabile", "Consumabile și auxiliare", "Aracet, lac, feronerie", Icons.Filled.Science))
                    if (drepturi.are("gestiune_cerneluri")) add(OptiuneMeniu("GestiuneCerneluri", "Cerneluri imprimare", "Gestiunea stocului de cerneluri", Icons.Filled.Palette))
                    if (drepturi.admin) add(OptiuneMeniu("GestiuneStocuri", "Corectare stocuri", "Modificarea directă a stocurilor pe faze", Icons.Filled.EditNote))
                },
                "Rapoarte și analiză" to buildList {
                    if (sef) add(OptiuneMeniu("FisaZilnicaOperatori", "Fișă zilnică operatori", "Situația zilnică totalizată", Icons.Filled.Description))
                    else add(OptiuneMeniu("FisaZilnicaOperatori", "Fișa mea zilnică", "Activitatea ta raportată", Icons.Filled.Description))
                    if (drepturi.are("rapoarte_analiza")) add(OptiuneMeniu("RapoartareSaptamanaLuna", "Rapoarte producție", "Istoricul producției", Icons.Filled.BarChart))
                    if (sef || drepturi.admin || drepturi.are("rapoarte_analiza")) add(OptiuneMeniu("RaportNeconforme", "Piese neconforme", "Pe scaune, ateliere și repere", Icons.Filled.ReportProblem))
                    if (drepturi.are("dashboard") || drepturi.are("detector_gatuiri") || drepturi.admin) add(OptiuneMeniu("CapacitateProductie", "Analiză predictivă", "Capacitatea de producție pe secții", Icons.Filled.Insights))
                    if (drepturi.are("retete_nomenclator")) add(OptiuneMeniu("GraficNormeConsum", "Grafic norme consum", "Normele de consum pe produs", Icons.Filled.StackedLineChart))
                },
                "Administrare și ajutor" to buildList {
                    if (drepturi.are("retete_nomenclator")) add(OptiuneMeniu("NomenclatorBOM", "Nomenclator rețete", "Rețete și structuri de produs (BOM)", Icons.Filled.Category))
                    if (drepturi.admin) {
                        add(OptiuneMeniu("AdministrareDrepturi", "Drepturi operatori", "Conturi, PIN-uri și accesul utilizatorilor", Icons.Filled.ManageAccounts))
                        add(OptiuneMeniu("VersiuneAplicatie", "Versiune aplicație", "Anunțarea actualizării pe telefoane", Icons.Filled.SystemUpdate))
                        add(OptiuneMeniu("AUDIT_STOCURI", "Audit stocuri", "Verificarea stocurilor fragmentate", Icons.AutoMirrored.Filled.FactCheck))
                        add(OptiuneMeniu("AUDIT_NOMENCLATOR", "Audit nomenclator", "Verificarea nomenclatorului și BOM", Icons.AutoMirrored.Filled.Rule))
                    }
                    add(OptiuneMeniu("Tutorial", "Instrucțiuni utilizare", "Ghidul aplicației", Icons.AutoMirrored.Filled.MenuBook))
                }
            ).filter { it.second.isNotEmpty() }
            PeColoane(sectiuni) { (titlu, optiuni) -> SectiuneMeniu(titlu, optiuni) { if (it == "CalendarLucru") calendarDeschis = true else onNavigheazaLa(it) } }
            @Suppress("UNCHECKED_CAST")
            if (calendarDeschis) FereastraCalendarLucru(firestore, userData.filterValues { it != null } as Map<String, Any>) { calendarDeschis = false }
            Text("Versiune curentă sistem v$VERSIUNE_APLICATIE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun CardStocuriNegative(stocuri: List<StocNegativ>, toataFabrica: Boolean, onDeschide: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5F5)), border = BorderStroke(1.dp, Color(0xFFF1AEB5))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFC53030), modifier = Modifier.size(22.dp))
                Text(if (toataFabrica) "Stocuri negative în fabrică" else "Stoc negativ în sectorul tău", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color(0xFFC53030))
            }
            Text("Repere cu stoc sub zero: ${stocuri.size}", fontSize = 13.sp, color = Color(0xFF742A2A))
            stocuri.take(4).forEach {
                if (it.produs.isNotEmpty()) Text(it.produs.uppercase(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                Text("${it.piesa}: ${it.cantitate} buc", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC53030))
            }
            if (stocuri.size > 4) Text("și încă ${stocuri.size - 4} repere.", fontSize = 11.sp, color = Color.Gray)
            Button(onClick = onDeschide, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC53030)), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Deschide inventarierea", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
