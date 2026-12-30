package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Calendar
import java.util.TimeZone
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text

import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import android.content.Intent
import android.app.DatePickerDialog
import android.graphics.Color as AndroidColor
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventariereScreen(
    firestore: FirebaseFirestore,
    userData: Map<String, Any>,
    onBackClick: () -> Unit
) {
    val usernameCurent = userData["username"]?.toString() ?: "unknown"
    val drepturiFerestre = (userData["drepturiFerestre"] as? Map<*, *>) ?: emptyMap<Any, Any>()
    val drepturiAteliere = (userData["drepturiAteliere"] as? Map<*, *>) ?: emptyMap<Any, Any>()
    val esteDoarCitire = drepturiFerestre["doar_citire"] == true || drepturiFerestre["doar_citire"]?.toString() == "true"
    val functieUserText = userData["functie"]?.toString() ?: "Operator"
    val esteSefSauAdmin = functieUserText.uppercase().contains("ADMIN") || functieUserText.uppercase().contains("MAISTRU")
    val esteAdministrator = esteSefSauAdmin ||
            drepturiFerestre["administrare_drepturi"] == true ||
            drepturiFerestre["administrare_drepturi"]?.toString() == "true"

    val ateliereDisponibile = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")
    val atelierePermise = remember(drepturiAteliere, esteSefSauAdmin) {
        ateliereDisponibile.filter {
            esteSefSauAdmin || drepturiAteliere[it] == true || drepturiAteliere[it]?.toString() == "true"
        }
    }

    var listaComenziActive by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var listaStocuriFaze by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var istoricRaportariPersonale by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var propuneriInventariere by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    var atelierSelectat by remember {
        mutableStateOf<String?>(if (esteSefSauAdmin) null else atelierePermise.firstOrNull())
    }
    var atelierFormular by remember { mutableStateOf<String?>(null) } // null = toate atelierele, fiecare pe foaia lui
    var modelSelectat by remember { mutableStateOf<String?>(null) }
    var utilizatorFiltruSelectat by remember { mutableStateOf<String?>(null) } // Filtru utilizator pentru Admin
    var filtruTimpFisa by remember { mutableStateOf("TOATE") } // "AZI", "SAPTAMANA", "LUNA", "DATA_EXACTA", "TOATE"
    var dataExactaSelectata by remember { mutableStateOf("") } // Format "dd.MM.yyyy"
    var tabSelectat by remember { mutableStateOf("STOCURI") } // "STOCURI", "FISA_INVENTAR"
    var seIncarca by remember { mutableStateOf(true) }
    var mesajStatus by remember { mutableStateOf("") }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        firestore.collection("comenzi_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                listaComenziActive = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
            }
        }
        firestore.collection("stocuri_faze").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                listaStocuriFaze = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
            }
        }
        firestore.collection("istoric_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                istoricRaportariPersonale = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
                    .sortedByDescending { (it["timestamp"] as? Long) ?: 0L }
            }
        }
        firestore.collection("propuneri_inventariere").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                propuneriInventariere = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
                    .sortedByDescending { (it["timestamp"] as? Long) ?: 0L }
            }
            seIncarca = false
        }
    }

    // Toate stocurile din atelierele permise; filtrele de pe ecran se aplică mai jos
    val stocuriPermise = remember(listaComenziActive, listaStocuriFaze, istoricRaportariPersonale, atelierePermise, esteSefSauAdmin) {
        val lista = mutableListOf<StocInventariere>()

        listaComenziActive.forEach { comanda ->
            val starePlan = comanda["stare"]?.toString() ?: "In Lucru"
            if (starePlan == "In Lucru") {
                val modelNume = comanda["modelNume"]?.toString() ?: "Scaun"
                val modelId = comanda["modelId"]?.toString() ?: ""

                val retetaBOM = comanda["retetaBOM"] as? List<Any> ?: emptyList()

                extindeRetetaCuFaze(retetaBOM).forEach { comp ->
                    val reperId = comp["reperId"]?.toString() ?: ""
                    val denumirePiesa = comp["denumirePiesa"]?.toString() ?: reperId.uppercase()
                    val atelierPiesa = comp["atelierAsociat"]?.toString() ?: "Atelier1"
                    val cantitateNecesaraPerScaun = (comp["cantitateNecesara"] as? Long)?.toInt() ?: 1

                    if (!esteSefSauAdmin && !atelierePermise.contains(atelierPiesa)) return@forEach

                    val idDocStoc = "${reperId}_$atelierPiesa"
                    val stocCurent = ((listaStocuriFaze.find { it["idDoc"] == idDocStoc }?.get("stocDisponibil") as? Long)?.toInt()
                        ?: (listaStocuriFaze.find { it["idDoc"] == reperId }?.get("stocDisponibil") as? Long)?.toInt()) ?: 0
                    
                    // Calculăm stocul teoretic: realizat - consumat
                    val raportariPiesa = istoricRaportariPersonale
                        .filter { it["articolId"]?.toString() == reperId && it["atelier"]?.toString() == atelierPiesa }
                    val realizat = raportariPiesa.sumOf { (it["cantitateOk"] as? Long)?.toInt() ?: 0 }
                    
                    // Calculăm consumul pe baza raportărilor din Atelier4 (ambalare)
                    val raportariAtelier4 = istoricRaportariPersonale
                        .filter { it["atelier"]?.toString() == "Atelier4" && it["esteFazaIntermediara"] != true && (it["articolId"]?.toString() == modelId || it["modelId"]?.toString() == modelId) }
                        .sumOf { cantitateCuConsum(it) }
                    
                    // O fază intermediară este consumată de faza următoare, nu de ambalare
                    val consumat = if (comp["esteFazaIntermediara"] == true) {
                        istoricRaportariPersonale
                            .filter { it["consumaFazaId"]?.toString() == reperId && it["atelier"]?.toString() == atelierPiesa }
                            .sumOf { cantitateCuConsum(it) }
                    } else {
                        raportariAtelier4 * cantitateNecesaraPerScaun
                    }
                    val stocTeoretic = realizat - consumat

                    lista.add(
                        StocInventariere(
                            reperId = reperId,
                            denumirePiesa = denumirePiesa,
                            atelier = atelierPiesa,
                            modelNume = modelNume,
                            stocTeoretic = stocTeoretic,
                            stocCurent = stocCurent,
                            diferenta = stocCurent - stocTeoretic,
                            realizat = realizat,
                            neconforme = raportariPiesa.sumOf { cantitateNeconforma(it) }
                        )
                    )
                }
            }
        }
        lista
    }
    val stocuriFiltrate = remember(stocuriPermise, atelierSelectat, modelSelectat) {
        stocuriPermise.filter {
            (atelierSelectat == null || it.atelier == atelierSelectat) && (modelSelectat == null || it.modelNume == modelSelectat)
        }
    }

    fun pdfFormular(doarVizualizare: Boolean) {
        val formulare = formulareInventariere(stocuriPermise.filter { atelierFormular == null || it.atelier == atelierFormular })
        if (formulare.isEmpty()) {
            mesajStatus = "Nu există repere în lucru pentru atelierul ales."
            return
        }
        mesajStatus = try {
            exportaFormularInventariere(context, formulare, doarVizualizare)
            "Formularul de inventariere a fost generat!"
        } catch (e: Exception) {
            "Eroare la generare PDF: ${e.message}"
        }
    }

    // Funcție de generare și trimitere / vizualizare PDF Fișă de Inventariere
    fun genereazaFisaInventarierePdf(
        utilizatorNume: String,
        sectorNume: String,
        perioadaFiltruNume: String,
        elementeInventar: List<Map<String, Any>>,
        doarVizualizare: Boolean = false
    ) {
        try {
            val pdfDocument = PdfDocument()
            var nrPagina = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create() // A4 (595 x 842 pt)
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas

            fun creion(culoare: Int, marime: Float, bold: Boolean = false, laDreapta: Boolean = false) = Paint().apply {
                color = culoare
                textSize = marime
                typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
                textAlign = if (laDreapta) Paint.Align.RIGHT else Paint.Align.LEFT
                isAntiAlias = true
            }
            val negru = AndroidColor.BLACK
            val turcoaz = AndroidColor.rgb(0, 131, 143)
            val portocaliu = AndroidColor.rgb(230, 81, 0)
            val verde = AndroidColor.rgb(46, 125, 50)
            val rosu = AndroidColor.rgb(211, 47, 47)

            val paintHeader = creion(turcoaz, 17f, bold = true)
            val paintSub = creion(AndroidColor.DKGRAY, 10f)
            val paintCap = creion(negru, 9.5f, bold = true)
            val paintCapDreapta = creion(negru, 9.5f, bold = true, laDreapta = true)
            val paintText = creion(negru, 9.5f)
            val paintModelHeader = creion(portocaliu, 11f, bold = true)
            val paintModelHeaderBg = Paint().apply { color = AndroidColor.rgb(255, 243, 224) }
            val paintTotalBg = Paint().apply { color = AndroidColor.rgb(224, 242, 241) }
            val paintLinie = Paint().apply {
                color = AndroidColor.LTGRAY
                strokeWidth = 1f
            }

            // Marginea din dreapta a coloanelor numerice; operatorul începe la xOperator
            val xInitial = 290f
            val xZone = 350f
            val xFinal = 405f
            val xDiferenta = 460f
            val xOperator = 470f

            fun incape(text: String, latime: Float, p: Paint): String {
                if (p.measureText(text) <= latime) return text
                return text.take(p.breakText(text, true, latime - p.measureText(".."), null)) + ".."
            }

            val dataGenerare = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply {
                timeZone = java.util.TimeZone.getTimeZone("Europe/Bucharest")
            }.format(Date())

            var y = 45f

            fun deseneazaCapTabel(c: Canvas, startY: Float): Float {
                c.drawText("Nr.", 35f, startY, paintCap)
                c.drawText("Denumire piesă", 58f, startY, paintCap)
                c.drawText("Cant. inițială", xInitial, startY, paintCapDreapta)
                c.drawText("Total zone", xZone, startY, paintCapDreapta)
                c.drawText("Stoc final", xFinal, startY, paintCapDreapta)
                c.drawText("Diferență", xDiferenta, startY, paintCapDreapta)
                c.drawText("Operator", xOperator, startY, paintCap)
                c.drawLine(35f, startY + 8f, 560f, startY + 8f, paintLinie)
                return startY + 24f
            }

            fun deseneazaCifre(piese: List<PiesaInventariata>, bold: Boolean) {
                val diferenta = piese.sumOf { it.diferenta }
                val paintCifra = creion(negru, 9.5f, bold, laDreapta = true)
                val culoareDiferenta = if (diferenta < 0) rosu else if (diferenta > 0) verde else negru
                canvas.drawText("${piese.sumOf { it.cantitateInitiala }}", xInitial, y, paintCifra)
                canvas.drawText("${piese.sumOf { it.totalZone }}", xZone, y, paintCifra)
                canvas.drawText("${piese.sumOf { it.stocFinal }}", xFinal, y, paintCifra)
                canvas.drawText(if (diferenta > 0) "+$diferenta" else "$diferenta", xDiferenta, y, creion(culoareDiferenta, 9.5f, bold = true, laDreapta = true))
            }

            fun deseneazaSubsol(c: Canvas, paginaCurenta: Int) {
                c.drawLine(35f, 805f, 560f, 805f, paintLinie)
                c.drawText("Fișă oficială de inventariere • Generat din Sistem Gestiune Fabrică", 35f, 820f, paintSub)
                c.drawText("Pagina $paginaCurenta", 510f, 820f, paintSub)
            }

            fun verificaSiSchimbaPagina(spatiuNecesar: Float) {
                if (y + spatiuNecesar > 790f) {
                    deseneazaSubsol(canvas, nrPagina)
                    pdfDocument.finishPage(page)
                    nrPagina++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas

                    var headerY = 40f
                    canvas.drawText("FIȘĂ DE INVENTARIERE STOCURI (Continuare)", 35f, headerY, paintHeader)
                    headerY += 16f
                    canvas.drawText("Operator: $utilizatorNume  •  Sector/Atelier: $sectorNume  •  Perioadă: $perioadaFiltruNume", 35f, headerY, paintSub)
                    headerY += 14f
                    canvas.drawLine(35f, headerY, 560f, headerY, paintLinie)
                    headerY += 20f

                    y = deseneazaCapTabel(canvas, headerY)
                }
            }

            // --- HEADER PAGINA 1 ---
            canvas.drawText("FIȘĂ DE INVENTARIERE STOCURI PLIMOB 2", 35f, y, paintHeader)
            y += 18f
            canvas.drawText("Operator: $utilizatorNume  •  Sector/Atelier: $sectorNume  •  Perioadă: $perioadaFiltruNume", 35f, y, paintSub)
            y += 14f
            canvas.drawText("Generat la: $dataGenerare", 35f, y, paintSub)
            y += 14f
            canvas.drawLine(35f, y, 560f, y, paintLinie)
            y += 24f

            y = deseneazaCapTabel(canvas, y)

            val piese = totalizeazaPiese(elementeInventar)
            if (piese.isEmpty()) {
                canvas.drawText("Nu există înregistrări în fișa de inventariere selectată.", 35f, y, paintText)
                y += 20f
            } else {
                val grupatePeModel = piese.groupBy { it.model }.toSortedMap()
                var numarRand = 1

                grupatePeModel.forEach { (numeModel, pieseModel) ->
                    verificaSiSchimbaPagina(50f)
                    canvas.drawRect(35f, y - 11f, 560f, y + 5f, paintModelHeaderBg)
                    canvas.drawText(incape("MODEL: ${numeModel.uppercase()}", 515f, paintModelHeader), 40f, y, paintModelHeader)
                    y += 20f

                    // Un singur rând pentru fiecare piesă, cu toate zonele adunate
                    pieseModel.forEach { piesa ->
                        val inaltimeOperatori = (piesa.operatori.size - 1).coerceAtLeast(0) * 11f
                        verificaSiSchimbaPagina(20f + inaltimeOperatori)
                        canvas.drawText("$numarRand.", 35f, y, paintSub)
                        canvas.drawText(incape(piesa.denumire, 165f, paintText), 58f, y, paintText)
                        deseneazaCifre(listOf(piesa), bold = false)
                        piesa.operatori.forEachIndexed { i, nume ->
                            canvas.drawText(incape(nume, 90f, paintText), xOperator, y + i * 11f, paintText)
                        }
                        y += inaltimeOperatori + 5f
                        canvas.drawLine(35f, y, 560f, y, paintLinie)
                        y += 14f
                        numarRand++
                    }

                    if (grupatePeModel.size > 1) {
                        verificaSiSchimbaPagina(25f)
                        canvas.drawText("Total model", 58f, y, paintCap)
                        deseneazaCifre(pieseModel, bold = true)
                        y += 24f
                    }
                }

                verificaSiSchimbaPagina(30f)
                y += 6f
                canvas.drawRect(35f, y - 14f, 560f, y + 8f, paintTotalBg)
                canvas.drawText("TOTAL GENERAL (buc)", 40f, y, paintCap)
                deseneazaCifre(piese, bold = true)
                y += 26f
            }

            val neconfirmate = elementeInventar.count { it["status"]?.toString() != "confirmat" }
            if (neconfirmate > 0) {
                verificaSiSchimbaPagina(20f)
                canvas.drawText("Înregistrări neconfirmate sau respinse, neincluse în calcul: $neconfirmate", 35f, y, paintSub)
            }

            // Subsol ultima pagină
            deseneazaSubsol(canvas, nrPagina)

            pdfDocument.finishPage(page)

            val folderCache = File(context.cacheDir, "inventar").apply { if (!exists()) mkdirs() }
            val numeFisierCurat = "Fisa Inventar ${utilizatorNume.replace(" ", " ")} ${sectorNume}.pdf"
            val fisierDestinatie = File(folderCache, numeFisierCurat)
            val outputStream = FileOutputStream(fisierDestinatie)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()

            val uriSecurizat = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fisierDestinatie)

            if (doarVizualizare) {
                // Deschidere directă a fișierului PDF cu un vizualizator instalat (Google PDF, Drive, etc.)
                val intentieVizualizare = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uriSecurizat, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intentieVizualizare)
                    mesajStatus = "Fișa PDF a fost deschisă!"
                } catch (e: Exception) {
                    // Dacă nu există o aplicație implicită directă, afișăm chooser-ul de vizualizare
                    val intentChooser = Intent.createChooser(intentieVizualizare, "Deschide fișa PDF cu:")
                    intentChooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intentChooser)
                    mesajStatus = "Fișa PDF a fost deschisă!"
                }
            } else {
                // Distribuire / Partajare (WhatsApp, Mail, Print etc.)
                val intentiePartajare = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uriSecurizat)
                    putExtra(Intent.EXTRA_SUBJECT, "Fișă Inventar: $utilizatorNume - $sectorNume")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intentiePartajare, "Distribuie Fișa PDF"))
                mesajStatus = "Fișa PDF este gata pentru partajare!"
            }
        } catch (e: Exception) {
            mesajStatus = "Eroare la generare PDF: ${e.message}"
        }
    }

    Scaffold { innerPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Text(text = "Inventariere Ateliere 📦", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color(0xFF00838F))
                Text("Verificare, ajustare stocuri și fișe inventar pe utilizator", fontSize = 13.sp, color = Color.Gray)
                Divider(color = Color.LightGray.copy(alpha = 0.4f), modifier = Modifier.padding(top = 4.dp))
            }

            // Selector Tab-uri: "STOCURI & AJUSTARE" vs "FIȘĂ INVENTAR / PDF"
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { tabSelectat = "STOCURI" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tabSelectat == "STOCURI") Color(0xFF00838F) else Color(0xFFE0E0E0),
                            contentColor = if (tabSelectat == "STOCURI") Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text("📊 STOCURI ATELIERE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    Button(
                        onClick = { tabSelectat = "FISA_INVENTAR" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (tabSelectat == "FISA_INVENTAR") Color(0xFFE65100) else Color(0xFFE0E0E0),
                            contentColor = if (tabSelectat == "FISA_INVENTAR") Color.White else Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text("📄 FIȘĂ INVENTAR / PDF", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            if (mesajStatus.isNotEmpty()) {
                item { Text(text = mesajStatus, color = Color(0xFF198754), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            }

            if (seIncarca) {
                item { Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF00838F)) } }
            }

            // ==================== TAB 1: STOCURI ATELIERE ====================
            if (tabSelectat == "STOCURI") {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9))) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(text = "🔍 FILTRE", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(8.dp))

                            // Filtru atelier
                            val optiuniAteliereAfisate = if (esteSefSauAdmin) ateliereDisponibile else atelierePermise
                            Text(text = "Atelier:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            
                            val toateChipsAteliere = (if (esteSefSauAdmin || optiuniAteliereAfisate.size > 1) listOf(null) else emptyList()) + optiuniAteliereAfisate
                            toateChipsAteliere.chunked(3).forEach { grup ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    grup.forEach { codAt ->
                                        FilterChip(
                                            selected = atelierSelectat == codAt,
                                            onClick = { atelierSelectat = codAt },
                                            label = { Text(codAt ?: "TOATE", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Filtru model
                            val modeleDisponibile = listaComenziActive.mapNotNull { it["modelNume"]?.toString() }.distinct()
                            if (modeleDisponibile.isNotEmpty()) {
                                Text(text = "Model:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))

                                val toateOptiunile = listOf(null) + modeleDisponibile
                                val randuriDeDouaColoane = toateOptiunile.chunked(2)

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    randuriDeDouaColoane.forEach { elementePeRand ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            elementePeRand.forEach { model ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    FilterChip(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        selected = modelSelectat == model,
                                                        onClick = { modelSelectat = model },
                                                        label = {
                                                            Text(
                                                                text = model ?: "TOATE",
                                                                fontSize = 10.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    )
                                                }
                                            }

                                            if (elementePeRand.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Afișare propuneri în așteptare pentru administrator
                if (esteAdministrator) {
                    val propuneriInAsteptare = propuneriInventariere.filter { it["status"]?.toString() == "in_asteptare" }
                    if (propuneriInAsteptare.isNotEmpty()) {
                        item {
                            Text(text = "📋 Propuneri în așteptare (Confirmare Admin)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = Color(0xFFDC3545))
                        }
                        items(propuneriInAsteptare) { propunere ->
                            PropunereInventariereCard(propunere, firestore, onConfirm = {
                                mesajStatus = "Propunere confirmată! Stocurile au fost actualizate."
                            }, onReject = {
                                mesajStatus = "Propunere respinsă."
                            })
                        }
                    }
                }

                // Afișare stocuri teoretice vs reale
                item {
                    Text(text = "📊 Stocuri per Atelier și Produs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                }

                if (stocuriFiltrate.isEmpty()) {
                    item { Text(text = "Nu sunt date de afișat pentru filtrele selectate.", fontSize = 13.sp, color = Color.Gray) }
                }

                items(stocuriFiltrate) { stoc ->
                    StocInventariereCard(stoc, usernameCurent, esteAdministrator, esteDoarCitire, firestore) { mesajStatus = it }
                }
            }

            // ==================== TAB 2: FIȘĂ INVENTAR / PDF ====================
            if (tabSelectat == "FISA_INVENTAR") {
                // Extragem utilizatorii unici care au trimis propuneri de inventar
                val totiUtilizatoriiCuPropuneri = propuneriInventariere.mapNotNull { it["propusDe"]?.toString()?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

                item {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("📝 FORMULAR DE INVENTARIERE", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color(0xFF00695C))
                            Text("Foaie de completat la numărare: denumirea reperului, stocul actual, câte 10 căsuțe de paleți în Zona A și Zona B, totalul fiecărei zone și totalul general. Reperele sunt grupate pe scaune, iar fiecare atelier începe pe pagină nouă.", fontSize = 12.sp, lineHeight = 16.sp, color = Color.DarkGray)
                            val ateliereFormular = if (esteSefSauAdmin) ateliereDisponibile else atelierePermise
                            ((if (ateliereFormular.size > 1) listOf(null) else emptyList()) + ateliereFormular).chunked(3).forEach { grup ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    grup.forEach { cod ->
                                        FilterChip(
                                            selected = atelierFormular == cod || ateliereFormular.size == 1,
                                            onClick = { atelierFormular = cod },
                                            label = { Text(cod ?: "TOATE", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                            // Fără stocurile citite, formularul ar arăta 0 la toate reperele
                            val dateCitite = stocuriPermise.isNotEmpty() && listaStocuriFaze.isNotEmpty()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { pdfFormular(doarVizualizare = true) }, enabled = dateCitite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                    Text("👁️ VEZI PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }
                                Button(onClick = { pdfFormular(doarVizualizare = false) }, enabled = dateCitite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                                    Text("📤 TRIMITE PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                item {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(text = "📋 CONFIGURARE FIȘĂ DE INVENTARIERE", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Color(0xFFE65100))
                            Spacer(modifier = Modifier.height(8.dp))

                            // Dacă utilizatorul este Admin, poate alege fișa oricărui utilizator
                            if (esteAdministrator) {
                                Text(text = "Selectează Operatorul:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FilterChip(
                                        selected = utilizatorFiltruSelectat == null,
                                        onClick = { utilizatorFiltruSelectat = null },
                                        label = { Text("TOȚI OPERATORII", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    )
                                    FilterChip(
                                        selected = utilizatorFiltruSelectat == usernameCurent,
                                        onClick = { utilizatorFiltruSelectat = usernameCurent },
                                        label = { Text("DOAR EU ($usernameCurent)", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    )
                                }
                                if (totiUtilizatoriiCuPropuneri.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    @OptIn(ExperimentalLayoutApi::class)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        totiUtilizatoriiCuPropuneri.forEach { uNume ->
                                            FilterChip(
                                                selected = utilizatorFiltruSelectat == uNume,
                                                onClick = { utilizatorFiltruSelectat = uNume },
                                                label = { Text(uNume, fontSize = 10.sp) }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(text = "Operator curent: $usernameCurent", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Filtru sector / atelier pentru fișă
                            val optiuniAteliereFisa = if (esteSefSauAdmin) ateliereDisponibile else atelierePermise
                            Text(text = "Selectează Sector / Atelier:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            val toateChipsAteliereFisa = (if (esteSefSauAdmin || optiuniAteliereFisa.size > 1) listOf(null) else emptyList()) + optiuniAteliereFisa
                            toateChipsAteliereFisa.chunked(3).forEach { grup ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    grup.forEach { codAt ->
                                        FilterChip(
                                            selected = atelierSelectat == codAt,
                                            onClick = { atelierSelectat = codAt },
                                            label = { Text(codAt ?: "TOATE", fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Filtru Perioadă Timp: AZI, SĂPTĂMÂNĂ, LUNĂ, DATĂ EXACTĂ, TOATE
                            Text(text = "Filtru Perioadă Timp:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = filtruTimpFisa == "TOATE",
                                    onClick = { filtruTimpFisa = "TOATE" },

                                    // 🎛️ CORECTARE MODIFIER: Scoatem weight(1f) și setăm limite fixe compacte
                                    modifier = Modifier
                                        .heightIn(min = 24.dp, max = 26.dp) // Grosime subțire (verticală)
                                        .widthIn(min = 40.dp, max = 75.dp), // Lățime optimizată pentru cuvântul "TOATE"

                                    label = {
                                        Text(
                                            text = "TOATE",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            // ✂️ Elimină padding-ul ascuns din jurul textului
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(
                                                    includeFontPadding = false
                                                )
                                            )
                                        )
                                    }
                                )

                                FilterChip(
                                    selected = filtruTimpFisa == "SAPTAMANA",
                                    onClick = { filtruTimpFisa = "SAPTAMANA" },

                                    // 🎛️ CORECTARE MODIFIER: Înlocuim weight(1f) cu limite stricte pentru a-l îngusta
                                    modifier = Modifier
                                        .heightIn(min = 24.dp, max = 26.dp) // Păstrăm exact aceeași înălțime subțire ca la celelalte
                                        .widthIn(min = 75.dp, max = 95.dp), // Lățime adaptată special pentru lungimea cuvântului "SĂPTĂMÂNĂ"

                                    label = {
                                        Text(
                                            text = "SĂPTĂMÂNĂ",
                                            fontSize = 12.sp, // Fontul tău compact de 9.sp este perfect aici
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            // ✂️ Elimină padding-ul vertical invizibil al fontului nativ
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(
                                                    includeFontPadding = false
                                                )
                                            )
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = filtruTimpFisa == "LUNA",
                                    onClick = { filtruTimpFisa = "LUNA" },

                                    // 🎛️ CORECTARE MODIFIER: Scoatem weight(1f) pentru a elimina lăbărțarea
                                    modifier = Modifier
                                        .heightIn(min = 24.dp, max = 26.dp) // Aceeași înălțime subțire ca la celelalte
                                        .widthIn(min = 50.dp, max = 65.dp), // Lățime strânsă, perfectă pentru cuvântul "LUNĂ"

                                    label = {
                                        Text(
                                            text = "LUNĂ",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            // ✂️ Elimină padding-ul vertical nativ pentru un aspect compact
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(
                                                    includeFontPadding = false
                                                )
                                            )
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = filtruTimpFisa == "DATA_EXACTA",
                                    onClick = {
                                        val calSelector = Calendar.getInstance()
                                        if (dataExactaSelectata.isNotEmpty()) {
                                            try {
                                                val parti = dataExactaSelectata.split(".")
                                                if (parti.size == 3) {
                                                    calSelector.set(Calendar.DAY_OF_MONTH, parti[0].toInt())
                                                    calSelector.set(Calendar.MONTH, parti[1].toInt() - 1)
                                                    calSelector.set(Calendar.YEAR, parti[2].toInt())
                                                }
                                            } catch (_: Exception) {}
                                        }
                                        DatePickerDialog(
                                            context,
                                            { _, an, luna, zi ->
                                                dataExactaSelectata = String.format(Locale.getDefault(), "%02d.%02d.%04d", zi, luna + 1, an)
                                                filtruTimpFisa = "DATA_EXACTA"
                                            },
                                            calSelector.get(Calendar.YEAR),
                                            calSelector.get(Calendar.MONTH),
                                            calSelector.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    },

                                    // 🎛️ CORECTARE MODIFIER: Scoatem weight(1.3f) și aplicăm limite fixe compacte
                                    modifier = Modifier
                                        .heightIn(min = 24.dp, max = 26.dp) // Aceeași înălțime fină ca la restul butoanelor
                                        .widthIn(min = 90.dp, max = 115.dp), // Spațiu optimizat pentru formatul "📅 ZZ.LL.AAAA"

                                    label = {
                                        Text(
                                            text = if (filtruTimpFisa == "DATA_EXACTA" && dataExactaSelectata.isNotEmpty()) "📅 $dataExactaSelectata" else "📅 ALEGE DATA",
                                            fontSize = 12.sp, // Păstrăm fontul tău de 9.sp pentru a încapea perfect textul cu calendar
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            // ✂️ Elimină padding-ul invizibil pentru a centra textul perfect pe verticală
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(
                                                    includeFontPadding = false
                                                )
                                            )
                                        )
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Butoane PDF: Vizualizează vs Distribuie
                            val targetUtilizator = if (esteAdministrator) (utilizatorFiltruSelectat ?: "TOȚI OPERATORII") else usernameCurent
                            val targetSector = atelierSelectat ?: "TOATE SECTOARELE"

                            val fusOrarRoPdf = TimeZone.getTimeZone("Europe/Bucharest")
                            val calendarAcum = Calendar.getInstance(fusOrarRoPdf)
                            val anCurent = calendarAcum.get(Calendar.YEAR)
                            val ziAnCurent = calendarAcum.get(Calendar.DAY_OF_YEAR)
                            val saptamanaCurenta = calendarAcum.get(Calendar.WEEK_OF_YEAR)
                            val lunaCurenta = calendarAcum.get(Calendar.MONTH)

                            val calElement = Calendar.getInstance(fusOrarRoPdf)

                            val fisaFiltrata = propuneriInventariere.filter { prop ->
                                val u = prop["propusDe"]?.toString() ?: ""
                                val at = prop["atelier"]?.toString() ?: ""
                                val ts = (prop["timestamp"] as? Long) ?: 0L
                                calElement.timeInMillis = ts

                                val potrivesteUser = if (esteAdministrator) {
                                    utilizatorFiltruSelectat == null || u.equals(utilizatorFiltruSelectat, ignoreCase = true)
                                } else {
                                    u.equals(usernameCurent, ignoreCase = true)
                                }

                                val potrivesteAtelier = if (atelierSelectat != null) {
                                    at.equals(atelierSelectat, ignoreCase = true)
                                } else if (!esteSefSauAdmin) {
                                    atelierePermise.any { it.equals(at, ignoreCase = true) }
                                } else {
                                    true
                                }

                                val potrivesteTimp = when (filtruTimpFisa) {
                                    "AZI" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.DAY_OF_YEAR) == ziAnCurent
                                    "SAPTAMANA" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.WEEK_OF_YEAR) == saptamanaCurenta
                                    "LUNA" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.MONTH) == lunaCurenta
                                    "DATA_EXACTA" -> {
                                        val dataElementStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
                                            timeZone = fusOrarRoPdf
                                        }.format(Date(ts))
                                        dataExactaSelectata.isNotEmpty() && dataElementStr == dataExactaSelectata
                                    }
                                    else -> true
                                }

                                potrivesteUser && potrivesteAtelier && potrivesteTimp
                            }

                            val textPerioadaPdf = when (filtruTimpFisa) {
                                "AZI" -> "Azi"
                                "SAPTAMANA" -> "Săptămâna curentă"
                                "LUNA" -> "Luna curentă"
                                "DATA_EXACTA" -> dataExactaSelectata.ifEmpty { "Dată selectată" }
                                else -> "Toate înregistrările"
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Buton 1: Deschide / Vizualizează direct PDF-ul
                                Button(
                                    onClick = {
                                        genereazaFisaInventarierePdf(
                                            utilizatorNume = targetUtilizator,
                                            sectorNume = targetSector,
                                            perioadaFiltruNume = textPerioadaPdf,
                                            elementeInventar = fisaFiltrata,
                                            doarVizualizare = true
                                        )
                                    },
                                    modifier = Modifier.weight(1.1f).height(46.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00838F)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("👁️ VEZI PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                // Buton 2: Distribuie / Trimite PDF-ul
                                Button(
                                    onClick = {
                                        genereazaFisaInventarierePdf(
                                            utilizatorNume = targetUtilizator,
                                            sectorNume = targetSector,
                                            perioadaFiltruNume = textPerioadaPdf,
                                            elementeInventar = fisaFiltrata,
                                            doarVizualizare = false
                                        )
                                    },
                                    modifier = Modifier.weight(1.3f).height(46.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("📤 TRIMITE PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Lista de elemente inventariate din fișă
                val userTargetFisa = if (esteAdministrator) (utilizatorFiltruSelectat ?: "TOȚI") else usernameCurent
                val fusOrarRo = TimeZone.getTimeZone("Europe/Bucharest")
                val calendarAcum = Calendar.getInstance(fusOrarRo)
                val anCurent = calendarAcum.get(Calendar.YEAR)
                val ziAnCurent = calendarAcum.get(Calendar.DAY_OF_YEAR)
                val saptamanaCurenta = calendarAcum.get(Calendar.WEEK_OF_YEAR)
                val lunaCurenta = calendarAcum.get(Calendar.MONTH)
                val calElement = Calendar.getInstance(fusOrarRo)

                val fisaCurentaVizualizare = propuneriInventariere.filter { prop ->
                    val u = prop["propusDe"]?.toString() ?: ""
                    val at = prop["atelier"]?.toString() ?: ""
                    val ts = (prop["timestamp"] as? Long) ?: 0L
                    calElement.timeInMillis = ts

                    val potrivesteUser = if (esteAdministrator) {
                        utilizatorFiltruSelectat == null || u.equals(utilizatorFiltruSelectat, ignoreCase = true)
                    } else {
                        u.equals(usernameCurent, ignoreCase = true)
                    }
                    val potrivesteAtelier = if (atelierSelectat != null) {
                        at.equals(atelierSelectat, ignoreCase = true)
                    } else if (!esteSefSauAdmin) {
                        atelierePermise.any { it.equals(at, ignoreCase = true) }
                    } else {
                        true
                    }

                    val potrivesteTimp = when (filtruTimpFisa) {
                        "AZI" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.DAY_OF_YEAR) == ziAnCurent
                        "SAPTAMANA" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.WEEK_OF_YEAR) == saptamanaCurenta
                        "LUNA" -> calElement.get(Calendar.YEAR) == anCurent && calElement.get(Calendar.MONTH) == lunaCurenta
                        "DATA_EXACTA" -> {
                            val dataElementStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply {
                                timeZone = fusOrarRo
                            }.format(Date(ts))
                            dataExactaSelectata.isNotEmpty() && dataElementStr == dataExactaSelectata
                        }
                        else -> true
                    }

                    potrivesteUser && potrivesteAtelier && potrivesteTimp
                }

                item {
                    Text(
                        text = "Elemente înregistrate în fișă ($userTargetFisa - ${atelierSelectat ?: "Toate Sectoarele"}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                if (fisaCurentaVizualizare.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                            Text("Nu există piese inventariate pentru această selecție de operator și sector.", modifier = Modifier.padding(16.dp), color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                }

                items(fisaCurentaVizualizare) { prop ->
                    val reperId = prop["reperId"]?.toString() ?: ""
                    val denumire = prop["denumirePiesa"]?.toString() ?: reperId
                    val atelier = prop["atelier"]?.toString() ?: ""
                    val model = prop["modelNume"]?.toString() ?: ""
                    val zona = prop["zona"]?.toString() ?: "General"
                    val tip = prop["tipActiune"]?.toString() ?: "SETEAZA_TOTAL"
                    val cant = (prop["cantitateGasitaInZona"] as? Number)?.toInt()
                        ?: (prop["stocNou"] as? Number)?.toInt() ?: 0
                    val propusDe = prop["propusDe"]?.toString() ?: "Unknown"
                    val status = prop["status"]?.toString() ?: "in_asteptare"
                    val ts = (prop["timestamp"] as? Long) ?: 0L
                    val dataStr = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).apply {
                        timeZone = TimeZone.getTimeZone("Europe/Bucharest")
                    }.format(Date(ts))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = denumire, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(text = "$model | $atelier • Zonă: $zona", fontSize = 11.sp, color = Color.Gray)
                                Text(text = "Înregistrat de: $propusDe • $dataStr", fontSize = 10.sp, color = Color.DarkGray)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (tip == "ADAUGA") "+$cant buc" else "$cant buc",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = if (tip == "ADAUGA") Color(0xFFE65100) else Color(0xFF00838F)
                                )
                                Text(
                                    text = if (status == "confirmat") "✅ CONFIRMAT" else "⏳ ÎN AȘTEPTARE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (status == "confirmat") Color(0xFF198754) else Color(0xFFDC3545)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StocInventariereCard(
    stoc: StocInventariere,
    username: String,
    esteAdmin: Boolean,
    esteDoarCitire: Boolean,
    firestore: FirebaseFirestore,
    onMesajStatus: (String) -> Unit
) {
    var cantitatePropusa by remember { mutableStateOf("") }
    var zonaLocatieText by remember { mutableStateOf("") }
    var tipActiunePropusa by remember { mutableStateOf("ADAUGA") } // "ADAUGA" (adună la stoc) sau "SETEAZA_TOTAL" (stoc faptic total)
    var arataInput by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stoc.denumirePiesa, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF212529))
                    Text(text = "${stoc.modelNume} | ${stoc.atelier}", fontSize = 14.sp, color = Color.Gray)
                    TextNeconforme(stoc.neconforme, stoc.realizat)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // Am înlocuit Column cu Row pentru a le pune pe un singur rând
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically // Aliniază ambele texte perfect pe verticală
            ) {
                Text(
                    text = "Stoc fizic: ", // Am adăugat ":" și un spațiu pentru aspect
                    fontSize = 15.sp,
                    color = Color.Gray
                )

                val esteNegativ = stoc.stocCurent < 0

                Text(
                    text = if (esteNegativ) "🚨 ${stoc.stocCurent} buc (NEGATIV)" else "${stoc.stocCurent} buc",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (esteNegativ) Color(0xFFDC3545) else Color(0xFF00838F)
                )
            }


            }
            if (arataInput) {
                Spacer(modifier = Modifier.height(8.dp))

                // Selector: Adaugă cantitate din această zonă vs Setează stocul total
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = tipActiunePropusa == "ADAUGA",
                        onClick = { tipActiunePropusa = "ADAUGA" },
                        modifier = Modifier.weight(1f),
                        label = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("+ Adaugă zonă/palet", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    FilterChip(
                        selected = tipActiunePropusa == "SETEAZA_TOTAL",
                        onClick = { tipActiunePropusa = "SETEAZA_TOTAL" },
                        modifier = Modifier.weight(1f),
                        label = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("= Stoc total absolut", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = zonaLocatieText,
                    onValueChange = { zonaLocatieText = it },
                    label = { Text("Zonă / Palet / Observații (ex: Palet 2, Lângă mașină)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = cantitatePropusa,
                    onValueChange = { cantitatePropusa = it },
                    label = {
                        Text(if (tipActiunePropusa == "ADAUGA") "Cantitate găsită în această zonă" else "Cantitate totală inventariată")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            arataInput = false
                            cantitatePropusa = ""
                            zonaLocatieText = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Anulează", fontSize = 11.sp) }

                    Button(
                        onClick = {
                            val cantitate = cantitatePropusa.trim().toIntOrNull()
                            if (cantitate != null && cantitate >= 0) {
                                val zonaCurata = zonaLocatieText.trim().ifEmpty { "Zonă nespecificată" }
                                val stocCalculatNou = if (tipActiunePropusa == "ADAUGA") {
                                    stoc.stocCurent + cantitate
                                } else {
                                    cantitate
                                }

                                val propunere = mapOf(
                                    "reperId" to stoc.reperId,
                                    "denumirePiesa" to stoc.denumirePiesa,
                                    "atelier" to stoc.atelier,
                                    "modelNume" to stoc.modelNume,
                                    "zona" to zonaCurata,
                                    "tipActiune" to tipActiunePropusa, // "ADAUGA" sau "SETEAZA_TOTAL"
                                    "cantitateGasitaInZona" to cantitate,
                                    "stocVechi" to stoc.stocCurent,
                                    "stocNou" to stocCalculatNou,
                                    "stocTeoretic" to stoc.stocTeoretic,
                                    "diferenta" to (stocCalculatNou - stoc.stocCurent),
                                    "propusDe" to username,
                                    "timestamp" to System.currentTimeMillis(),
                                    "status" to "confirmat",
                                    "confirmatDe" to "$username (Direct)",
                                    "timestampConfirmare" to System.currentTimeMillis(),
                                    "stocFinalAplicat" to stocCalculatNou
                                )
                                firestore.collection("propuneri_inventariere").add(propunere)
                                    .addOnSuccessListener {
                                        // Actualizăm stocul direct pe loc fără a mai trece prin coada de așteptare Admin
                                        val idDocStocCuSufix = "${stoc.reperId}_${stoc.atelier}"

                                        firestore.collection("stocuri_faze").document(idDocStocCuSufix)
                                            .set(
                                                mapOf(
                                                    "reperId" to stoc.reperId,
                                                    "denumirePiesa" to stoc.denumirePiesa,
                                                    "atelier" to stoc.atelier,
                                                    "faza" to "Faza ${stoc.atelier.replace("Atelier", "")} - Monitorizare",
                                                    "stocDisponibil" to stocCalculatNou.toLong()
                                                ),
                                                SetOptions.merge()
                                            )
                                            .addOnSuccessListener {
                                                if (stoc.reperId.isNotEmpty() && stoc.reperId != idDocStocCuSufix) {
                                                    firestore.collection("stocuri_faze").document(stoc.reperId).set(mapOf("stocDisponibil" to stocCalculatNou.toLong()), SetOptions.merge())
                                                }
                                                arataInput = false
                                                cantitatePropusa = ""
                                                zonaLocatieText = ""
                                                onMesajStatus("Stoc actualizat direct: $zonaCurata (${cantitate} buc)!")
                                            }
                                    }
                            } else {
                                onMesajStatus("Introduceți o cantitate validă (0 sau mai mare)!")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Trimite Propunere", fontSize = 11.sp) }
                }
            } else if (!esteDoarCitire) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { arataInput = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6C757D))
                ) { Text("Propune Ajustare", fontSize = 11.sp) }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "👁️ Mod Doar Citire (Ajustările sunt blocate)",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }


@Composable
fun PropunereInventariereCard(
    propunere: Map<String, Any>,
    firestore: FirebaseFirestore,
    onConfirm: () -> Unit,
    onReject: () -> Unit
) {
    val reperId = propunere["reperId"]?.toString() ?: ""
    val denumire = propunere["denumirePiesa"]?.toString() ?: reperId
    val atelier = propunere["atelier"]?.toString() ?: ""
    val model = propunere["modelNume"]?.toString() ?: ""
    val zona = propunere["zona"]?.toString() ?: "Zonă nespecificată"
    val tipActiune = propunere["tipActiune"]?.toString() ?: "SETEAZA_TOTAL"
    val cantitateGasita = (propunere["cantitateGasitaInZona"] as? Number)?.toInt()
        ?: (propunere["stocNou"] as? Number)?.toInt() ?: 0
    val stocVechi = (propunere["stocVechi"] as? Long)?.toInt() ?: 0
    val stocNou = (propunere["stocNou"] as? Long)?.toInt() ?: 0
    val propusDe = propunere["propusDe"]?.toString() ?: "Unknown"
    val timestamp = (propunere["timestamp"] as? Long) ?: 0L
    val dataFormatata = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("Europe/Bucharest")
    }.format(Date(timestamp))
    val idDoc = propunere["idDoc"]?.toString() ?: ""

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD)),
        border = BorderStroke(1.dp, Color(0xFFFFC107))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = denumire, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(text = "$model | $atelier", fontSize = 11.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))

            // Badge zonă / palet raportat
            Surface(
                color = Color(0xFFFFE082),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (tipActiune == "ADAUGA") "📍 Zonă: $zona (+ $cantitateGasita buc)" else "📍 Zonă: $zona (Total: $cantitateGasita buc)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF5D4037),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Stoc Anterior", fontSize = 10.sp, color = Color.Gray)
                    Text(text = "$stocVechi buc", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = if (tipActiune == "ADAUGA") "Găsit în zonă" else "Propus Total", fontSize = 10.sp, color = Color.Gray)
                    Text(text = "$cantitateGasita buc", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Stoc Rezultat", fontSize = 10.sp, color = Color.Gray)
                    Text(text = "$stocNou buc", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00838F))
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Propus de: $propusDe | $dataFormatata", fontSize = 10.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val idDocStocCuSufix = "${reperId}_$atelier"
                        val docPropId = if (idDoc.isNotEmpty()) idDoc else reperId

                        // Găsim toate propunerile confirmate recent pentru aceeași piesă și atelier (ex: din ultimele 24h)
                        val limitaTimpSesiune = System.currentTimeMillis() - (24 * 60 * 60 * 1000L)

                        firestore.collection("propuneri_inventariere")
                            .whereEqualTo("reperId", reperId)
                            .whereEqualTo("atelier", atelier)
                            .whereEqualTo("status", "confirmat")
                            .get()
                            .addOnSuccessListener { querySnap ->
                                // Calculăm totalul deja confirmat în sesiunea de inventar curentă
                                val propuneriSesiune = querySnap.documents.filter { d ->
                                    val t = (d.get("timestampConfirmare") as? Number)?.toLong()
                                        ?: (d.get("timestamp") as? Number)?.toLong() ?: 0L
                                    t >= limitaTimpSesiune && d.id != docPropId
                                }

                                val totalConfirmateAnterior = propuneriSesiune.sumOf { d ->
                                    (d.get("cantitateGasitaInZona") as? Number)?.toInt() ?: 0
                                }

                                val stocDeSalvat = if (tipActiune == "ADAUGA") {
                                    // Dacă este prima zonă aprobată din sesiune, pornește de la cantitatea acesteia (nu adună stocul vechi anterior)
                                    // Dacă au fost deja aprobate alte zone (ex: Zona A = 10), se adună noua zonă (ex: Zona B = 2 -> Total = 12)
                                    totalConfirmateAnterior + cantitateGasita
                                } else {
                                    stocNou
                                }

                                firestore.collection("stocuri_faze").document(idDocStocCuSufix)
                                    .set(
                                        mapOf(
                                            "reperId" to reperId,
                                            "denumirePiesa" to denumire,
                                            "atelier" to atelier,
                                            "faza" to "Faza ${atelier.replace("Atelier", "")} - Monitorizare",
                                            "stocDisponibil" to stocDeSalvat.toLong()
                                        ),
                                        SetOptions.merge()
                                    )
                                    .addOnSuccessListener {
                                        if (reperId.isNotEmpty() && reperId != idDocStocCuSufix) {
                                            firestore.collection("stocuri_faze").document(reperId).get().addOnSuccessListener { d2 ->
                                                if (d2.exists()) {
                                                    firestore.collection("stocuri_faze").document(reperId)
                                                        .set(mapOf("stocDisponibil" to stocDeSalvat.toLong()), SetOptions.merge())
                                                }
                                            }
                                        }

                                        if (docPropId.isNotEmpty()) {
                                            firestore.collection("propuneri_inventariere").document(docPropId)
                                                .set(
                                                    mapOf(
                                                        "status" to "confirmat",
                                                        "confirmatDe" to "Admin",
                                                        "stocFinalAplicat" to stocDeSalvat,
                                                        "timestampConfirmare" to System.currentTimeMillis()
                                                    ),
                                                    SetOptions.merge()
                                                )
                                                .addOnSuccessListener { onConfirm() }
                                                .addOnFailureListener { onConfirm() }
                                        } else {
                                            onConfirm()
                                        }
                                    }
                                    .addOnFailureListener {
                                        if (docPropId.isNotEmpty()) {
                                            firestore.collection("propuneri_inventariere").document(docPropId)
                                                .set(
                                                    mapOf(
                                                        "status" to "confirmat",
                                                        "confirmatDe" to "Admin",
                                                        "timestampConfirmare" to System.currentTimeMillis()
                                                    ),
                                                    SetOptions.merge()
                                                )
                                                .addOnSuccessListener { onConfirm() }
                                        }
                                    }
                            }
                            .addOnFailureListener {
                                // Fallback direct dacă interogarea de sesiune dă eroare
                                val stocDeSalvat = if (tipActiune == "ADAUGA") cantitateGasita else stocNou
                                firestore.collection("stocuri_faze").document(idDocStocCuSufix)
                                    .set(
                                        mapOf(
                                            "reperId" to reperId,
                                            "denumirePiesa" to denumire,
                                            "atelier" to atelier,
                                            "stocDisponibil" to stocDeSalvat.toLong()
                                        ),
                                        SetOptions.merge()
                                    )
                                if (docPropId.isNotEmpty()) {
                                    firestore.collection("propuneri_inventariere").document(docPropId)
                                        .set(
                                            mapOf(
                                                "status" to "confirmat",
                                                "confirmatDe" to "Admin",
                                                "timestampConfirmare" to System.currentTimeMillis()
                                            ),
                                            SetOptions.merge()
                                        )
                                        .addOnSuccessListener { onConfirm() }
                                }
                            }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198754))
                ) { Text("Confirmă", fontSize = 11.sp) }
                Button(
                    onClick = {
                        firestore.collection("propuneri_inventariere").document(idDoc)
                            .set(mapOf("status" to "respins", "respinsDe" to "Admin", "timestampRespingere" to System.currentTimeMillis()), SetOptions.merge())
                            .addOnSuccessListener { onReject() }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC3545))
                ) { Text("Respinge", fontSize = 11.sp) }
            }
        }
    }
}

data class StocInventariere(
    val reperId: String,
    val denumirePiesa: String,
    val atelier: String,
    val modelNume: String,
    val stocTeoretic: Int,
    val stocCurent: Int,
    val diferenta: Int,
    val realizat: Int = 0,
    val neconforme: Int = 0
)

/** O piesă din fișa de inventariere, cu toate zonele numărate adunate. */
data class PiesaInventariata(
    val denumire: String,
    val model: String,
    val cantitateInitiala: Int,
    val totalZone: Int,
    val stocFinal: Int,
    val operatori: List<String>
) {
    val diferenta: Int get() = stocFinal - cantitateInitiala
}

/**
 * Adună înregistrările confirmate într-un singur rând pe piesă și atelier.
 * Cantitatea inițială este stocul dinaintea primei înregistrări, iar stocul final cel de după ultima.
 */
fun totalizeazaPiese(inregistrari: List<Map<String, Any>>): List<PiesaInventariata> {
    fun Map<String, Any>.numar(vararg chei: String) = chei.firstNotNullOfOrNull { (this[it] as? Number)?.toInt() } ?: 0
    fun Map<String, Any>.text(cheie: String) = this[cheie]?.toString()?.trim().orEmpty()

    return inregistrari
        .filter { it.text("status") == "confirmat" }
        .sortedBy { (it["timestamp"] as? Number)?.toLong() ?: 0L }
        .groupBy { it.text("reperId").ifEmpty { it.text("denumirePiesa") } to it.text("atelier") }
        .map { (cheie, lista) ->
            PiesaInventariata(
                denumire = lista.last().text("denumirePiesa").ifEmpty { cheie.first.ifEmpty { "-" } },
                model = lista.map { it.text("modelNume") }.filter { it.isNotEmpty() }.distinct().sorted()
                    .joinToString(", ").ifEmpty { "Model nespecificat" },
                cantitateInitiala = lista.first().numar("stocVechi", "stocTeoretic"),
                // „Stoc total absolut” înlocuiește zonele numărate înainte, „Adaugă zonă” se adună la ele
                totalZone = lista.fold(0) { total, i ->
                    val cantitate = i.numar("cantitateGasitaInZona", "stocNou")
                    if (i.text("tipActiune") == "ADAUGA") total + cantitate else cantitate
                },
                stocFinal = lista.last().numar("stocFinalAplicat", "stocNou", "cantitateGasitaInZona"),
                operatori = lista.map { it.text("propusDe").ifEmpty { "-" } }.distinct()
            )
        }
        .sortedBy { it.denumire.lowercase() }
}
