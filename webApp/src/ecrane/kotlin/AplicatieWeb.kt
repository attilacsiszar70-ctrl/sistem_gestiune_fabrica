import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import com.example.sistem_gestiune_fabrica.screens.*
import com.google.firebase.firestore.Conexiune
import com.google.firebase.firestore.FirebaseFirestore
import compat.BazaLive
import compat.ecranDeschis
import compat.fontDeRezerva
import compat.inchideEcranul
import compat.laInapoiInBrowser
import cont.deconecteaza
import cont.reiaSesiunea
import firebase.EroareBaza
import firebase.FirestoreRestApi
import kotlinx.coroutines.delay
import productie.zileDinData
import screens.VerdeMeniu
import screens.WebDrepturiUtilizatoriScreen
import screens.WebGestiuneStocuriScreen
import screens.WebLoginScreen
import screens.WebPanouPrincipalScreen

private val ECRANE_DE_PORNIRE = setOf("SeConecteaza", "Login", "PanouPrincipal")

/** Aplicația comună pentru browser și Windows: ecranele sunt chiar cele din aplicația Android. */
@Composable
fun AplicatieWeb(api: FirestoreRestApi) {
    var ecran by remember { mutableStateOf("SeConecteaza") }
    var user by remember { mutableStateOf<Map<String, Any?>>(emptyMap()) }
    var atelierRaportare by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val conexiune = remember { Conexiune(api, scope) }
    val inapoi = { inchideEcranul() }
    val fonturi = LocalFontFamilyResolver.current
    var legat by remember { mutableStateOf(true) }
    var motiv by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { BazaLive.laStare { legat = it } }
    LaunchedEffect(legat) {
        motiv = ""
        if (!legat) motiv = runCatching { api.citesteDocument("setari_sistem", "versiune_app") }.exceptionOrNull()
            ?.let { (it as? EroareBaza)?.message ?: "Verificați conexiunea la internet." }.orEmpty()
    }

    LaunchedEffect(Unit) {
        // Semnele speciale și emoji-urile din ecrane nu există în fontul browserului
        for (nume in listOf("simboluri", "emoji")) {
            fontDeRezerva(nume)?.let { runCatching { fonturi.preload(FontFamily(Font(nume, it))) } }
        }
    }
    // Butonul „înapoi” al browserului revine la panou, în loc să părăsească aplicația
    LaunchedEffect(Unit) { laInapoiInBrowser { if (ecran !in ECRANE_DE_PORNIRE) ecran = "PanouPrincipal" } }
    LaunchedEffect(ecran) { if (ecran !in ECRANE_DE_PORNIRE) ecranDeschis() }
    LaunchedEffect(Unit) {
        val reluat = reiaSesiunea(api)
        if (reluat != null) user = reluat
        ecran = if (reluat != null) "PanouPrincipal" else "Login"
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFF8F9FA)) {
            when (ecran) {
                "SeConecteaza" -> Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = VerdeMeniu) }
                "Login" -> WebLoginScreen(api, com.example.sistem_gestiune_fabrica.screens.VERSIUNE_APLICATIE) { user = it; ecran = "PanouPrincipal" }
                else -> key(ecran) {
                    val firestore = remember { FirebaseFirestore(conexiune) }
                    DisposableEffect(Unit) { onDispose { firestore.inchide() } }
                    // Pe ecrane late conținutul rămâne la o lățime citibilă; harta folosește tot ecranul
                    val latimeMaxima = when (ecran) {
                        "HartaUtilajeFlux" -> 1800.dp
                        "PanouPrincipal", "AdministrareDrepturi", "GestiuneStocuri" -> 1100.dp
                        else -> 900.dp
                    }
                    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!legat) Text(
                            "Baza de date nu răspunde, iar datele afișate pot fi vechi sau incomplete. Nu salvați nimic până nu dispare acest mesaj. $motiv",
                            color = Color(0xFF842029), fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFF8D7DA)).padding(12.dp)
                        )
                        Box(modifier = Modifier.weight(1f).widthIn(max = latimeMaxima).fillMaxWidth()) {
                            Ecran(ecran, api, firestore, user, atelierRaportare, inapoi,
                                deschide = { ecran = it },
                                raporteaza = { atelierRaportare = it; ecran = "RaportareProductie" },
                                iesi = { conexiune.inchide(); deconecteaza(api); user = emptyMap(); ecran = "Login" })
                        }
                        if (ecran != "PanouPrincipal") BaraInapoi(inapoi)
                    }
                }
            }
            FereastraCalendar()
            MesajScurt()
        }
    }
}

@Composable
private fun Ecran(
    ecran: String, api: FirestoreRestApi, firestore: FirebaseFirestore, user: Map<String, Any?>, atelier: String, inapoi: () -> Unit,
    deschide: (String) -> Unit, raporteaza: (String) -> Unit, iesi: () -> Unit
) {
    @Suppress("UNCHECKED_CAST")
    val userData = user.filterValues { it != null } as Map<String, Any>
    when (ecran) {
        "PanouPrincipal" -> WebPanouPrincipalScreen(firestore, user, deschide, raporteaza, iesi)
        "RaportareProductie" -> RaportareProductieScreen(firestore = firestore, userData = userData, atelierInitialCod = atelier, onBackClick = inapoi)
        "SarciniMaistri" -> SarciniMaistriScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "Inventariere" -> InventariereScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "CapacitateProductie" -> MonitorizareCapacitateScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "NomenclatorBOM" -> NomenclatorBomScreen(firestore = firestore, onBackClick = inapoi)
        "LansarePlan" -> LansarePlanScreen(firestore = firestore, onBackClick = inapoi)
        "RapoartareSaptamanaLuna" -> RaportIstoricScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "RaportNeconforme" -> RaportNeconformeScreen(firestore = firestore)
        "FisaZilnicaOperatori" -> FisaZilnicaOperatoriScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "TrasabilitateArbore" -> TrasabilitateArboreScreen(firestore = firestore, onBackClick = inapoi)
        "Tutorial" -> TutorialScreen(userData = userData, onBackClick = inapoi)
        "VersiuneAplicatie" -> VersiuneAplicatieScreen(firestore = firestore, onBackClick = inapoi)
        "AUDIT_STOCURI" -> AuditStocuriSaptamanalScreen(firestore = firestore, onBackClick = inapoi)
        "AUDIT_NOMENCLATOR" -> AuditNomenclatorScreen(firestore = firestore, onBackClick = inapoi)
        "GestiuneCerneluri" -> GestiuneCerneluriScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "GraficNormeConsum" -> GraficNormeConsumScreen(firestore = firestore, onBackClick = inapoi)
        "GestiuneConsumabile" -> GestiuneConsumabileScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "HartaUtilajeFlux" -> HartaUtilajeFluxScreen(firestore = firestore, userData = userData, onBackClick = inapoi)
        "AdministrareDrepturi" -> WebDrepturiUtilizatoriScreen(api, user, inapoi)
        "GestiuneStocuri" -> WebGestiuneStocuriScreen(api = api, onBackClick = inapoi)
    }
}

/** Pe telefon ecranele se închid cu gestul „înapoi”, care în browser nu există. */
@Composable
private fun BaraInapoi(onClick: () -> Unit) {
    HorizontalDivider(color = Color(0xFFDADCE0))
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.textButtonColors(contentColor = VerdeMeniu)) {
        Text("Înapoi la panou", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FereastraCalendar() {
    val cerere = DatePickerDialog.curent ?: return
    val inchide = { DatePickerDialog.curent = null }
    key(cerere) {
        val stare = rememberDatePickerState(initialSelectedDateMillis = zileDinData(cerere.an, cerere.luna + 1, cerere.zi) * MS_ZI)
        DatePickerDialog(
            onDismissRequest = inchide,
            confirmButton = {
                TextButton(onClick = {
                    inchide()
                    stare.selectedDateMillis?.let { val (an, luna, zi) = productie.dataDinZile(it.floorDiv(MS_ZI)); cerere.laAlegere(null, an, luna - 1, zi) }
                }) { Text("Alege") }
            },
            dismissButton = { TextButton(onClick = inchide) { Text("Anulează") } }
        ) { DatePicker(stare, title = null) }
    }
}

private const val MS_ZI = 86_400_000L

@Composable
private fun MesajScurt() {
    val mesaj = Toast.curent ?: return
    LaunchedEffect(mesaj) { delay(4000); Toast.curent = null }
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomCenter) { Snackbar { Text(mesaj.text) } }
}
