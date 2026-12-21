package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.content.Intent
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfDocument

private fun formateazaNumarFaraNotatieStiintifica(valoare: Any?): String {
    if (valoare == null) return ""
    return when (valoare) {
        is Number -> BigDecimal.valueOf(valoare.toDouble()).stripTrailingZeros().toPlainString()
        is String -> {
            val d = valoare.replace(",", ".").toDoubleOrNull()
            if (d != null) BigDecimal.valueOf(d).stripTrailingZeros().toPlainString() else valoare
        }
        else -> valoare.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NomenclatorBomScreen(
    firestore: FirebaseFirestore,
    onBackClick: () -> Unit
) {
    var listaModeleScaune by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var modelSelectatPtReteta by remember { mutableStateOf<Map<String, Any>?>(null) }

    var extindeProdusNou by remember { mutableStateOf(false) }
    var nouModelId by remember { mutableStateOf("") }
    var nouModelNume by remember { mutableStateOf("") }

    var extindeClonare by remember { mutableStateOf(false) }
    var clonatModelId by remember { mutableStateOf("") }
    var clonatModelNume by remember { mutableStateOf("") }

    var IDReperText by remember { mutableStateOf("") }
    var denumirePiesaText by remember { mutableStateOf("") }
    var cantitateNecesaraText by remember { mutableStateOf("") }
    var normaConsumText by remember { mutableStateOf("") }

    // Stări noi pentru gestionarea mai multor subansamble
    var subansambluDestinatieText by remember { mutableStateOf("") }
    var cantitateSubansambluText by remember { mutableStateOf("1") }
    var hartaSubansambleNomenclator by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    var fazaPrelucrareText by remember { mutableStateOf("") }
    var listaFazeNomenclator by remember { mutableStateOf<List<String>>(emptyList()) }

    // Stări pentru Consumabile & Auxiliare asociate
    var consumabilNumeText by remember { mutableStateOf("") }
    var consumabilNormaText by remember { mutableStateOf("") }
    var consumabilUnitateText by remember { mutableStateOf("kg") }
    var listaConsumabileNomenclator by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    val optiuniAteliere = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")
    var atelierSelectatAcum by remember { mutableStateOf("Atelier1") }

    var esteModEditarePiesa by remember { mutableStateOf(false) }
    var indexPiesaEditata by remember { mutableStateOf(-1) }

    var statusMesajText by remember { mutableStateOf("") }
    var seIncarca by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun genereazaSiExportaHartaFluxPdf(model: Map<String, Any>) {
        try {
            val numeModel = model["modelNume"]?.toString() ?: "Scaun"
            val idModel = model["modelId"]?.toString() ?: "model"
            val stocSeparat = model["stocSeparatPerProdus"] as? Boolean ?: false
            val reteta = (model["retetaBOM"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
            val totalRepere = reteta.size
            val totalPieseScaun = reteta.sumOf { (it["cantitateNecesara"] as? Long)?.toInt() ?: (it["cantitateNecesara"] as? Int) ?: 1 }

            val pdfDocument = PdfDocument()
            val paintHeader = Paint().apply {
                color = AndroidColor.rgb(13, 110, 253)
                textSize = 17f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintAtelierTitlu = Paint().apply {
                color = AndroidColor.rgb(33, 37, 41)
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintText = Paint().apply {
                color = AndroidColor.BLACK
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            val paintTextBold = Paint().apply {
                color = AndroidColor.BLACK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintSub = Paint().apply {
                color = AndroidColor.GRAY
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }
            val paintSubBold = Paint().apply {
                color = AndroidColor.DKGRAY
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintLinie = Paint().apply {
                color = AndroidColor.LTGRAY
                strokeWidth = 0.8f
            }

            var nrPagina = 1
            var pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create()
            var page = pdfDocument.startPage(pageInfo)
            var canvas = page.canvas
            var y = 45f

            fun deseneazaAntet(estePrimaPagina: Boolean) {
                canvas.drawText("FIȘĂ TEHNOLOGICĂ & CONFIGURAȚIE NOMENCLATOR BOM", 35f, y, paintHeader)
                y += 18f
                val dataAzi = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
                canvas.drawText("Produs: ${numeModel.uppercase()} (Cod ID: $idModel)  •  Data generării: $dataAzi", 35f, y, paintSub)
                y += 10f
                canvas.drawLine(35f, y, 560f, y, paintLinie)
                y += 15f

                if (estePrimaPagina) {
                    // Secțiune Configurație Nomenclator & Regim Stoc
                    val textRegimStoc = if (stocSeparat) {
                        "[ACTIVAT] Stoc Separat per Produs (Trasabilitate Strictă per Model)"
                    } else {
                        "[DEZACTIVAT] Stoc Comun / Standard (Piesele brute/crude se cumulează la comun)"
                    }
                    val culoareRegim = if (stocSeparat) AndroidColor.rgb(13, 110, 253) else AndroidColor.rgb(230, 81, 0)
                    val paintStocRegim = Paint().apply {
                        color = culoareRegim
                        textSize = 9.5f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        isAntiAlias = true
                    }

                    canvas.drawText("PARAMETRI CONFIGURARE NOMENCLATOR:", 35f, y, paintSubBold)
                    y += 13f
                    canvas.drawText("• Politică Stoc Magazie: ", 35f, y, paintTextBold)
                    canvas.drawText(textRegimStoc, 145f, y, paintStocRegim)
                    y += 13f
                    canvas.drawText("• Sumar Structură BOM: $totalRepere repere definite  |  Total piese/unitate: $totalPieseScaun buc", 35f, y, paintText)
                    y += 12f
                    canvas.drawLine(35f, y, 560f, y, paintLinie)
                    y += 18f
                }
            }

            deseneazaAntet(estePrimaPagina = true)

            val ordineAteliere = listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4")
            val pieseGrupate = ordineAteliere.associateWith { at ->
                reteta.filter { (it["atelierAsociat"]?.toString() ?: "Atelier1").equals(at, ignoreCase = true) }
            }

            val paintAtelierBanner = Paint().apply {
                color = AndroidColor.rgb(235, 240, 250)
                style = Paint.Style.FILL
            }
            val paintReperCardBg = Paint().apply {
                color = AndroidColor.rgb(250, 250, 250)
                style = Paint.Style.FILL
            }
            val paintBorder = Paint().apply {
                color = AndroidColor.rgb(210, 215, 225)
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
            }
            val paintBadgeComunBg = Paint().apply {
                color = AndroidColor.rgb(255, 243, 224)
                style = Paint.Style.FILL
            }
            val paintBadgeSeparatBg = Paint().apply {
                color = AndroidColor.rgb(227, 242, 253)
                style = Paint.Style.FILL
            }
            val paintBadgeComunText = Paint().apply {
                color = AndroidColor.rgb(230, 81, 0)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintBadgeSeparatText = Paint().apply {
                color = AndroidColor.rgb(13, 110, 253)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintReperTitlu = Paint().apply {
                color = AndroidColor.rgb(20, 20, 20)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintEticheta = Paint().apply {
                color = AndroidColor.rgb(90, 95, 105)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val paintValoare = Paint().apply {
                color = AndroidColor.rgb(35, 40, 45)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                isAntiAlias = true
            }

            // --- PAGINA 1: DIAGRAMA DE FLUX TEHNOLOGIC ÎN FORMAT LANDSCAPE (CONFORM FIȘEI DE FABRICAȚIE ȘI ASAMBLARE) ---
            // Folosim format A4 Landscape (842 x 595) pentru a reda perfect cele 4 ateliere paralele și traseele de legătură
            val landscapePageInfo = PdfDocument.PageInfo.Builder(842, 595, nrPagina).create()
            pdfDocument.finishPage(page) // închidem pagina portrait inițială dacă vrem landscape de la prima pagină
            page = pdfDocument.startPage(landscapePageInfo)
            canvas = page.canvas

            // Titlu mare centrat
            val paintTitluDiagrama = Paint().apply {
                color = AndroidColor.BLACK
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val paintSubtitluDiagrama = Paint().apply {
                color = AndroidColor.rgb(80, 85, 90)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }

            // Culori Ateliere conform diagramei:
            val paintCol0Bg = Paint().apply { color = AndroidColor.rgb(243, 246, 251); style = Paint.Style.FILL }
            val paintCol0Stroke = Paint().apply { color = AndroidColor.rgb(176, 192, 216); strokeWidth = 1.3f; style = Paint.Style.STROKE }

            val paintCol2Bg = Paint().apply { color = AndroidColor.rgb(255, 251, 240); style = Paint.Style.FILL }
            val paintCol2Stroke = Paint().apply { color = AndroidColor.rgb(245, 158, 11); strokeWidth = 1.6f; style = Paint.Style.STROKE }

            val paintCol3Bg = Paint().apply { color = AndroidColor.rgb(240, 246, 254); style = Paint.Style.FILL }
            val paintCol3Stroke = Paint().apply { color = AndroidColor.rgb(37, 99, 235); strokeWidth = 1.5f; style = Paint.Style.STROKE }

            val paintCol4Bg = Paint().apply { color = AndroidColor.rgb(240, 253, 244); style = Paint.Style.FILL }
            val paintCol4Stroke = Paint().apply { color = AndroidColor.rgb(16, 185, 129); strokeWidth = 1.5f; style = Paint.Style.STROKE }

            val paintHeaderCol = Paint().apply {
                color = AndroidColor.rgb(20, 25, 30)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }

            val paintItemBg = Paint().apply { color = AndroidColor.WHITE; style = Paint.Style.FILL }
            val paintItemStroke0 = Paint().apply { color = AndroidColor.rgb(176, 192, 216); strokeWidth = 1f; style = Paint.Style.STROKE }
            val paintItemStroke3 = Paint().apply { color = AndroidColor.rgb(147, 197, 253); strokeWidth = 1f; style = Paint.Style.STROKE }
            val paintItemStroke4 = Paint().apply { color = AndroidColor.rgb(110, 231, 183); strokeWidth = 1f; style = Paint.Style.STROKE }

            val paintSubansambluBg = Paint().apply { color = AndroidColor.rgb(254, 243, 199); style = Paint.Style.FILL }
            val paintSubansambluStroke = Paint().apply { color = AndroidColor.rgb(245, 158, 11); strokeWidth = 1.2f; style = Paint.Style.STROKE }

            val paintFinalProdBg = Paint().apply { color = AndroidColor.rgb(209, 250, 229); style = Paint.Style.FILL }
            val paintFinalProdStroke = Paint().apply { color = AndroidColor.rgb(16, 185, 129); strokeWidth = 1.4f; style = Paint.Style.STROKE }

            val paintItemText = Paint().apply {
                color = AndroidColor.rgb(30, 35, 45)
                textSize = 7.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            val paintItemSubText = Paint().apply {
                color = AndroidColor.rgb(100, 105, 115)
                textSize = 6.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }

            // Culori pentru firele de flux
            val paintLineGray = Paint().apply { color = AndroidColor.rgb(148, 163, 184); strokeWidth = 1f; style = Paint.Style.STROKE; isAntiAlias = true }
            val paintLineBlue = Paint().apply { color = AndroidColor.rgb(37, 99, 235); strokeWidth = 1.3f; style = Paint.Style.STROKE; isAntiAlias = true }
            val paintLineOrange = Paint().apply { color = AndroidColor.rgb(234, 88, 12); strokeWidth = 1.4f; style = Paint.Style.STROKE; isAntiAlias = true }
            val paintLineGreen = Paint().apply { color = AndroidColor.rgb(16, 185, 129); strokeWidth = 1.3f; style = Paint.Style.STROKE; isAntiAlias = true }

            val paintFillGray = Paint().apply { color = AndroidColor.rgb(148, 163, 184); style = Paint.Style.FILL; isAntiAlias = true }
            val paintFillBlue = Paint().apply { color = AndroidColor.rgb(37, 99, 235); style = Paint.Style.FILL; isAntiAlias = true }
            val paintFillOrange = Paint().apply { color = AndroidColor.rgb(234, 88, 12); style = Paint.Style.FILL; isAntiAlias = true }
            val paintFillGreen = Paint().apply { color = AndroidColor.rgb(16, 185, 129); style = Paint.Style.FILL; isAntiAlias = true }

            fun drawArrowHead(toX: Float, toY: Float, direction: String, fillPaint: Paint) {
                val path = Path()
                when (direction) {
                    "RIGHT" -> {
                        path.moveTo(toX, toY)
                        path.lineTo(toX - 5f, toY - 3f)
                        path.lineTo(toX - 5f, toY + 3f)
                    }
                    "LEFT" -> {
                        path.moveTo(toX, toY)
                        path.lineTo(toX + 5f, toY - 3f)
                        path.lineTo(toX + 5f, toY + 3f)
                    }
                    "DOWN" -> {
                        path.moveTo(toX, toY)
                        path.lineTo(toX - 3f, toY - 5f)
                        path.lineTo(toX + 3f, toY - 5f)
                    }
                    "UP" -> {
                        path.moveTo(toX, toY)
                        path.lineTo(toX - 3f, toY + 5f)
                        path.lineTo(toX + 3f, toY + 5f)
                    }
                }
                path.close()
                canvas.drawPath(path, fillPaint)
            }

            // Verificăm dacă produsul conține și piese în Atelier 1
            val areAtelier1 = reteta.any { (it["atelierAsociat"]?.toString() ?: "").equals("Atelier1", ignoreCase = true) }

            // Titlul Atelierului inițial: dacă are piese în At1, afișăm ATELIER 0 / 1 (sau le distingem)
            val titluCol0 = if (areAtelier1) "ATELIER 0 / 1 — Componente Inițiale" else "ATELIER 0 — Componente Inițiale"
            val textTraseuSubtitlu = if (areAtelier1) {
                "Traseul individual al pieselor între ateliere (Atelier 0/1 ➔ Atelier 2 ➔ Atelier 3 ➔ Atelier 4) • $numeModel"
            } else {
                "Traseul individual al pieselor între ateliere (Atelier 0 ➔ Atelier 2 ➔ Atelier 3 ➔ Atelier 4) • $numeModel"
            }

            canvas.drawText("FLUXUL TEHNOLOGIC DE FABRICAȚIE ȘI ASAMBLARE", 421f, 32f, paintTitluDiagrama)
            canvas.drawText(textTraseuSubtitlu, 421f, 47f, paintSubtitluDiagrama)

            // Coordonate coloane pe ecran Landscape (lățime totală 842px)
            val topColsY = 85f
            val bottomColsY = 505f
            val cardCornerRadius = 8f

            val col0Left = 20f
            val col0Width = 150f
            val col0Right = col0Left + col0Width

            val col2Left = 225f
            val col2Width = 170f
            val col2Right = col2Left + col2Width

            val col3Left = 430f
            val col3Width = 170f
            val col3Right = col3Left + col3Width

            val col4Left = 635f
            val col4Width = 185f
            val col4Right = col4Left + col4Width

            // 1. Desenăm containerele mari pentru fiecare atelier
            // ATELIER 0 / ATELIER 1
            canvas.drawRoundRect(col0Left, topColsY, col0Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol0Bg)
            canvas.drawRoundRect(col0Left, topColsY, col0Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol0Stroke)
            canvas.drawText(titluCol0, col0Left + col0Width / 2f, topColsY + 16f, paintHeaderCol)

            // ATELIER 2
            canvas.drawRoundRect(col2Left, topColsY, col2Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol2Bg)
            canvas.drawRoundRect(col2Left, topColsY, col2Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol2Stroke)
            canvas.drawText("ATELIER 2 — Subansambluri (Agregate)", col2Left + col2Width / 2f, topColsY + 16f, paintHeaderCol)

            // ATELIER 3
            canvas.drawRoundRect(col3Left, topColsY, col3Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol3Bg)
            canvas.drawRoundRect(col3Left, topColsY, col3Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol3Stroke)
            canvas.drawText("ATELIER 3 — Finisare / Vopsire", col3Left + col3Width / 2f, topColsY + 16f, paintHeaderCol)

            // ATELIER 4
            canvas.drawRoundRect(col4Left, topColsY, col4Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol4Bg)
            canvas.drawRoundRect(col4Left, topColsY, col4Right, bottomColsY, cardCornerRadius, cardCornerRadius, paintCol4Stroke)
            canvas.drawText("ATELIER 4 — Asamblare Finală", col4Left + col4Width / 2f, topColsY + 16f, paintHeaderCol)

            // 2. Extragem datele reale din rețeta BOM
            val listaPieseInitiale = reteta.ifEmpty {
                listOf(
                    mapOf("reperId" to "picior_fata", "denumirePiesa" to "Picior Față", "subansambluDestinatie" to "Subansamblu Față"),
                    mapOf("reperId" to "picior_spate", "denumirePiesa" to "Picior Spate", "subansambluDestinatie" to "Subansamblu Spate")
                )
            }

            // Identificare subansambluri unice din piesele produsului
            val subansambleGasite = listaPieseInitiale.mapNotNull { p ->
                val sList = (p["subansambleList"] as? List<*>)?.mapNotNull { it?.toString()?.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                if (sList.isNotEmpty()) {
                    sList.first()
                } else {
                    val sDest = p["subansambluDestinatie"]?.toString()?.trim() ?: ""
                    if (sDest.isNotEmpty() && !sDest.contains("ambalaj", ignoreCase = true) && !sDest.contains("direct", ignoreCase = true) && !sDest.contains("final", ignoreCase = true)) {
                        sDest
                    } else null
                }
            }.distinct()

            val subansambleFinale = if (subansambleGasite.isNotEmpty()) {
                subansambleGasite
            } else {
                listOf("Subansamblu Față", "Subansamblu Spate")
            }

            // Calcul poziționare elemente pe verticală în coloanele 0 și 3
            val maxPieseAfisate = listaPieseInitiale.size.coerceAtMost(12)
            val pieseDeAfisat = listaPieseInitiale.take(maxPieseAfisate)
            val spatiuUtilVertical = (bottomColsY - topColsY - 32f)
            val inaltimePiesa = (spatiuUtilVertical / maxPieseAfisate).coerceIn(18f, 30f)
            val pasPiesa = spatiuUtilVertical / maxPieseAfisate

            val pozitiiYCol0 = mutableListOf<Float>()
            val pozitiiYCol3 = mutableListOf<Float>()

            for (idx in pieseDeAfisat.indices) {
                val p = pieseDeAfisat[idx]
                val itemY = topColsY + 26f + (idx * pasPiesa)
                val itemCenterY = itemY + inaltimePiesa / 2f

                // Folosim denumirea comercială a piesei în loc de codul ID!
                val denumireComerciala = (p["denumirePiesa"]?.toString()?.trim()?.ifEmpty { null })
                    ?: (p["reperId"]?.toString() ?: "Piesă ${idx + 1}")
                val textAfisatPiesa = if (denumireComerciala.length > 22) denumireComerciala.take(20) + "…" else denumireComerciala

                // Col 0: Piese brute inițiale (Atelier 0 sau Atelier 1)
                val box0Left = col0Left + 8f
                val box0Right = col0Right - 8f
                canvas.drawRoundRect(box0Left, itemY, box0Right, itemY + inaltimePiesa, 4f, 4f, paintItemBg)
                canvas.drawRoundRect(box0Left, itemY, box0Right, itemY + inaltimePiesa, 4f, 4f, paintItemStroke0)
                canvas.drawText(textAfisatPiesa, (box0Left + box0Right) / 2f, itemCenterY + 2.5f, paintItemText)
                pozitiiYCol0.add(itemCenterY)

                // Col 3: Piese după Vopsire/Finisaj (Denumire comercială + Finisat / Vopsit)
                val box3Left = col3Left + 8f
                val box3Right = col3Right - 8f
                val denumireFinisata = if (denumireComerciala.length > 18) "${denumireComerciala.take(16)} (Fin)" else "$denumireComerciala (Fin)"
                canvas.drawRoundRect(box3Left, itemY, box3Right, itemY + inaltimePiesa, 4f, 4f, paintItemBg)
                canvas.drawRoundRect(box3Left, itemY, box3Right, itemY + inaltimePiesa, 4f, 4f, paintItemStroke3)
                canvas.drawText(denumireFinisata, (box3Left + box3Right) / 2f, itemCenterY + 2.5f, paintItemText)
                pozitiiYCol3.add(itemCenterY)
            }

            // Calcul și desenare casete subansambluri în Atelier 2
            val numSub = subansambleFinale.size.coerceIn(1, 3)
            val inaltimeSub = (bottomColsY - topColsY - 40f) / numSub
            val pozitiiCenterYSub = mutableListOf<Float>()

            for (i in 0 until numSub) {
                val subY = topColsY + 26f + (i * inaltimeSub) + 4f
                val subBottom = subY + inaltimeSub - 8f
                val subBoxLeft = col2Left + 10f
                val subBoxRight = col2Right - 10f
                val subCenterY = (subY + subBottom) / 2f
                pozitiiCenterYSub.add(subCenterY)

                canvas.drawRoundRect(subBoxLeft, subY, subBoxRight, subBottom, 6f, 6f, paintSubansambluBg)
                canvas.drawRoundRect(subBoxLeft, subY, subBoxRight, subBottom, 6f, 6f, paintSubansambluStroke)

                val numeSub = subansambleFinale[i]
                val numeSubAfisat = if (numeSub.length > 20) numeSub.take(18) + "…" else numeSub
                canvas.drawText(numeSubAfisat, (subBoxLeft + subBoxRight) / 2f, subCenterY - 3f, paintItemText)
                canvas.drawText("(Subansamblu Agregat)", (subBoxLeft + subBoxRight) / 2f, subCenterY + 8f, paintItemSubText)
            }

            // Desenare elemente finale în Atelier 4:
            val itemFinalH = 22f
            var currYAt4 = topColsY + 26f
            val pozitiiYAt4Intrari = mutableListOf<Float>()

            for (i in 0 until numSub) {
                val boxLeft = col4Left + 8f
                val boxRight = col4Right - 8f
                canvas.drawRoundRect(boxLeft, currYAt4, boxRight, currYAt4 + itemFinalH, 4f, 4f, paintItemBg)
                canvas.drawRoundRect(boxLeft, currYAt4, boxRight, currYAt4 + itemFinalH, 4f, 4f, paintItemStroke4)
                val numeSubAfisat = if (subansambleFinale[i].length > 20) subansambleFinale[i].take(18) + "…" else subansambleFinale[i]
                canvas.drawText(numeSubAfisat, (boxLeft + boxRight) / 2f, currYAt4 + itemFinalH / 2f + 2.5f, paintItemText)
                pozitiiYAt4Intrari.add(currYAt4 + itemFinalH / 2f)
                currYAt4 += itemFinalH + 6f
            }

            // Piese directe în Atelier 4
            val pieseDirecteInAmbalaj = pieseDeAfisat.filter { p ->
                val s = p["subansambluDestinatie"]?.toString() ?: ""
                s.contains("direct", ignoreCase = true) || s.contains("final", ignoreCase = true) || s.contains("ambalaj", ignoreCase = true)
            }.ifEmpty { pieseDeAfisat.takeLast(2) }

            val pozitiiPieseDirecteYCol3 = mutableListOf<Float>()
            val pozitiiPieseDirecteYCol4 = mutableListOf<Float>()

            for (pDirect in pieseDirecteInAmbalaj.take(2)) {
                val boxLeft = col4Left + 8f
                val boxRight = col4Right - 8f
                val denDirecta = (pDirect["denumirePiesa"]?.toString()?.trim()?.ifEmpty { null })
                    ?: (pDirect["reperId"]?.toString() ?: "Piesă")
                val textDirectFin = if (denDirecta.length > 18) "${denDirecta.take(16)} (Fin)" else "$denDirecta (Fin)"

                canvas.drawRoundRect(boxLeft, currYAt4, boxRight, currYAt4 + itemFinalH, 4f, 4f, paintItemBg)
                canvas.drawRoundRect(boxLeft, currYAt4, boxRight, currYAt4 + itemFinalH, 4f, 4f, paintItemStroke4)
                canvas.drawText(textDirectFin, (boxLeft + boxRight) / 2f, currYAt4 + itemFinalH / 2f + 2.5f, paintItemText)

                pozitiiPieseDirecteYCol4.add(currYAt4 + itemFinalH / 2f)
                val indexInPiese = pieseDeAfisat.indexOf(pDirect)
                if (indexInPiese >= 0 && indexInPiese < pozitiiYCol3.size) {
                    pozitiiPieseDirecteYCol3.add(pozitiiYCol3[indexInPiese])
                } else {
                    pozitiiPieseDirecteYCol3.add(pozitiiYCol3.lastOrNull() ?: (currYAt4 + itemFinalH / 2f))
                }
                currYAt4 += itemFinalH + 6f
            }

            // PRODUS FINAL CARD (Jos în Atelier 4)
            val cardFinalTop = currYAt4 + 10f
            val cardFinalBottom = bottomColsY - 14f
            if (cardFinalBottom > cardFinalTop + 24f) {
                val boxLeft = col4Left + 8f
                val boxRight = col4Right - 8f
                canvas.drawRoundRect(boxLeft, cardFinalTop, boxRight, cardFinalBottom, 6f, 6f, paintFinalProdBg)
                canvas.drawRoundRect(boxLeft, cardFinalTop, boxRight, cardFinalBottom, 6f, 6f, paintFinalProdStroke)

                val centerCardY = (cardFinalTop + cardFinalBottom) / 2f
                val textNumeProdus = if (numeModel.length > 22) numeModel.take(20) + "…" else numeModel
                canvas.drawText("PRODUS FINAL: $textNumeProdus", (boxLeft + boxRight) / 2f, centerCardY - 3f, paintItemText)
                canvas.drawText("Gata Asamblat & Ambalat", (boxLeft + boxRight) / 2f, centerCardY + 8f, paintItemSubText)
            }

            // 3. RUTAREA TRASEELOR / SĂGEȚILOR (Exact ca în imagine):

            // A) Trasee Gri: Din Atelier 0/1 ocolind Atelier 2 pe deasupra și intrând în Atelier 3 (Finisare)
            val topRoutingStartY = 54f
            val pasRoutingGri = 2.5f

            for (idx in pieseDeAfisat.indices) {
                val startX = col0Right - 8f
                val startY = pozitiiYCol0[idx]
                val endX = col3Left + 8f
                val endY = pozitiiYCol3[idx]

                val routeY = topRoutingStartY + (idx * pasRoutingGri)
                val busX = col0Right + 6f + (idx * 2f)

                val path = Path().apply {
                    moveTo(startX, startY)
                    lineTo(busX, startY)
                    lineTo(busX, routeY)
                    lineTo(endX - 8f, routeY)
                    lineTo(endX - 8f, endY)
                    lineTo(endX, endY)
                }
                canvas.drawPath(path, paintLineGray)
                drawArrowHead(endX, endY, "RIGHT", paintFillGray)
            }

            // B) Trasee Albastre: Din Atelier 3 înapoi spre stânga în Atelier 2 (în Agregate/Subansamble)
            for (idx in pieseDeAfisat.indices) {
                val p = pieseDeAfisat[idx]
                val subDest = p["subansambluDestinatie"]?.toString()?.trim() ?: ""
                val esteDirect = subDest.contains("direct", ignoreCase = true) || subDest.contains("final", ignoreCase = true) || subDest.contains("ambalaj", ignoreCase = true)

                if (!esteDirect && pozitiiCenterYSub.isNotEmpty()) {
                    val startX = col3Left + 8f
                    val startY = pozitiiYCol3[idx]

                    val targetSubIdx = if (subansambleFinale.size > 1 && (idx >= pieseDeAfisat.size / 2)) 1 else 0
                    val targetY = pozitiiCenterYSub[targetSubIdx]
                    val targetX = col2Right - 10f

                    val canalX = col2Right + 12f + ((idx % 3) * 6f)
                    val path = Path().apply {
                        moveTo(startX, startY)
                        lineTo(canalX, startY)
                        lineTo(canalX, targetY)
                        lineTo(targetX, targetY)
                    }
                    canvas.drawPath(path, paintLineBlue)
                    drawArrowHead(targetX, targetY, "LEFT", paintFillBlue)
                }
            }

            // C) Trasee Portocalii: Din Atelier 2 (Agregate) ocolind Atelier 3 pe dedesubt/exterior spre Atelier 4
            val bottomRoutingBaseY = bottomColsY + 8f
            for (i in 0 until numSub) {
                val startY = pozitiiCenterYSub[i]
                val targetX = col4Left + 8f
                val targetY = if (i < pozitiiYAt4Intrari.size) pozitiiYAt4Intrari[i] else (topColsY + 35f)

                val routeBottomY = bottomRoutingBaseY + (i * 7f)

                val path = Path().apply {
                    moveTo(col2Right - 10f, startY)
                    lineTo(col2Right - 4f, startY)
                    lineTo(col2Right - 4f, routeBottomY)
                    lineTo(col4Left - 8f, routeBottomY)
                    lineTo(col4Left - 8f, targetY)
                    lineTo(targetX, targetY)
                }
                canvas.drawPath(path, paintLineOrange)
                drawArrowHead(targetX, targetY, "RIGHT", paintFillOrange)
            }

            // D) Trasee Verzi: Din Atelier 3 direct în Atelier 4 (pentru piesele care nu intră în agregate)
            for (k in pozitiiPieseDirecteYCol3.indices) {
                if (k < pozitiiPieseDirecteYCol4.size) {
                    val startX = col3Right - 8f
                    val startY = pozitiiPieseDirecteYCol3[k]
                    val targetX = col4Left + 8f
                    val targetY = pozitiiPieseDirecteYCol4[k]

                    val path = Path().apply {
                        moveTo(startX, startY)
                        lineTo(col3Right + 12f, startY)
                        lineTo(col4Left - 8f, targetY)
                        lineTo(targetX, targetY)
                    }
                    canvas.drawPath(path, paintLineGreen)
                    drawArrowHead(targetX, targetY, "RIGHT", paintFillGreen)
                }
            }

            // 4. LEGENDĂ TRASEE (Caseta de jos conform diagramei)
            val legY = 535f
            val legBoxW = 760f
            val legBoxH = 44f
            val legLeft = 41f
            val legRight = legLeft + legBoxW

            val paintLegBg = Paint().apply { color = AndroidColor.WHITE; style = Paint.Style.FILL }
            val paintLegStroke = Paint().apply { color = AndroidColor.rgb(203, 213, 225); strokeWidth = 1f; style = Paint.Style.STROKE }
            val paintLegTitlu = Paint().apply { color = AndroidColor.BLACK; textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); isAntiAlias = true }
            val paintLegText = Paint().apply { color = AndroidColor.rgb(60, 65, 75); textSize = 7.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL); isAntiAlias = true }

            canvas.drawRoundRect(legLeft, legY, legRight, legY + legBoxH, 6f, 6f, paintLegBg)
            canvas.drawRoundRect(legLeft, legY, legRight, legY + legBoxH, 6f, 6f, paintLegStroke)

            canvas.drawText("LEGENDĂ TRASEE:", legLeft + 12f, legY + 14f, paintLegTitlu)

            // Rândul 1 de legendă
            val textOrigineLeg = if (areAtelier1) "Atelier 0/1" else "Atelier 0"
            canvas.drawLine(legLeft + 12f, legY + 26f, legLeft + 32f, legY + 26f, paintLineGray)
            drawArrowHead(legLeft + 32f, legY + 26f, "RIGHT", paintFillGray)
            canvas.drawText("$textOrigineLeg ➔ Atelier 3 (vopsire/finisaj) ocolind Atelier 2 pe deasupra", legLeft + 38f, legY + 28.5f, paintLegText)

            // Săgeată Portocalie
            canvas.drawLine(legLeft + 380f, legY + 26f, legLeft + 400f, legY + 26f, paintLineOrange)
            drawArrowHead(legLeft + 400f, legY + 26f, "RIGHT", paintFillOrange)
            canvas.drawText("Atelier 2 ➔ Atelier 4 (agregate finite, ocolind Atelier 3 pe exterior)", legLeft + 406f, legY + 28.5f, paintLegText)

            // Rândul 2 de legendă
            // Săgeată Albastră
            canvas.drawLine(legLeft + 12f, legY + 37f, legLeft + 32f, legY + 37f, paintLineBlue)
            drawArrowHead(legLeft + 32f, legY + 37f, "RIGHT", paintFillBlue)
            canvas.drawText("Atelier 3 ➔ înapoi în Atelier 2 (piese pentru asamblare agregate)", legLeft + 38f, legY + 39.5f, paintLegText)

            // Săgeată Verde
            canvas.drawLine(legLeft + 380f, legY + 37f, legLeft + 400f, legY + 37f, paintLineGreen)
            drawArrowHead(legLeft + 400f, legY + 37f, "RIGHT", paintFillGreen)
            canvas.drawText("Atelier 3 ➔ Atelier 4 (piese directe la asamblare finală)", legLeft + 406f, legY + 39.5f, paintLegText)

            // Încheiere pagina 1 (Landscape)
            pdfDocument.finishPage(page)

            // --- PAGINA 2: TABELUL DETALIAT DE NOMENCLATOR ȘI REȚETĂ BOM (FORMAT PORTRAIT) ---
            nrPagina++
            pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create()
            page = pdfDocument.startPage(pageInfo)
            canvas = page.canvas
            y = 45f

            deseneazaAntet(estePrimaPagina = false)
            val titluSectiunePaint = Paint().apply {
                color = AndroidColor.rgb(0, 51, 102)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("1.1.2. Specificația componentelor și a rețetei de consum (BOM)", 35f, y, titluSectiunePaint)
            y += 18f
            for (at in ordineAteliere) {
                val listaPieseAtelier = pieseGrupate[at] ?: emptyList()
                if (listaPieseAtelier.isEmpty()) continue

                if (y > 700f) {
                    pdfDocument.finishPage(page)
                    nrPagina++
                    pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = 45f
                    deseneazaAntet(estePrimaPagina = false)
                }

                val etichetaAtelier = when (at) {
                    "Atelier0" -> "ATELIER 0: DEBITARE & PRELUCRARE BRUTĂ (SEMIFABRICATE)"
                    "Atelier1" -> "ATELIER 1: PRELUCRARE MECANICĂ & COMPONENTE FINISATE"
                    "Atelier2" -> "ATELIER 2: ASAMBLARE SUBANSAMBLE & AGREGATE"
                    "Atelier3" -> "ATELIER 3: FINISAJ & VOPSITORIE"
                    "Atelier4" -> "ATELIER 4: AMBALARE FINALĂ & CONTROL CALITATE"
                    else -> at.uppercase()
                }

                // Banner Atelier
                canvas.drawRect(35f, y - 10f, 560f, y + 14f, paintAtelierBanner)
                canvas.drawRect(35f, y - 10f, 560f, y + 14f, paintBorder)
                canvas.drawText(etichetaAtelier, 42f, y + 6f, paintAtelierTitlu)
                y += 24f

                for ((idxPiesa, p) in listaPieseAtelier.withIndex()) {
                    val cod = p["reperId"]?.toString() ?: "-"
                    val denumire = p["denumirePiesa"]?.toString() ?: cod
                    val buc = (p["cantitateNecesara"] as? Long)?.toInt() ?: (p["cantitateNecesara"] as? Int) ?: 1
                    val fNorma = (p["normaConsum"] as? Number)?.toDouble() ?: 0.0

                    // Faze
                    val fazeList = (p["fazeList"] as? List<*>)?.mapNotNull { it?.toString()?.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                    val fazeStr = if (fazeList.isNotEmpty()) {
                        fazeList.mapIndexed { i, f -> "${i + 1}. $f" }.joinToString("  ➔  ")
                    } else {
                        val fz = p["fazaPrelucrare"]?.toString()?.trim() ?: ""
                        if (fz.isNotEmpty()) fz else "Nespecificat"
                    }

                    // Subansamble & cantități
                    val cantitatiSubMap = (p["cantitatiSubansamble"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                        val kStr = k?.toString()?.trim() ?: return@mapNotNull null
                        val vInt = (v as? Long)?.toInt() ?: (v as? Int) ?: 1
                        kStr to vInt
                    }?.toMap() ?: emptyMap()

                    val subansambleList = (p["subansambleList"] as? List<*>)?.mapNotNull { it?.toString()?.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
                    val subDestStr = if (cantitatiSubMap.isNotEmpty()) {
                        cantitatiSubMap.entries.joinToString(", ") { "${it.key} (${it.value} buc/sub)" }
                    } else if (subansambleList.isNotEmpty()) {
                        subansambleList.joinToString(", ")
                    } else {
                        val sDest = p["subansambluDestinatie"]?.toString()?.trim() ?: ""
                        if (sDest.isNotEmpty()) sDest else "Produs final / Direct în ambalaj"
                    }

                    // Consumabile & Auxiliare
                    val consumabile = (p["consumabileList"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

                    // Identificator Stoc live
                    val idDocStocCalculat = if (stocSeparat) "${cod}_${idModel}_$at" else "${cod}_$at"
                    val tipStocText = if (stocSeparat) "STOC DEDICAT MODEL (ID Doc: $idDocStocCalculat)" else "STOC COMUN MULTI-PRODUS (ID Doc: $idDocStocCalculat)"

                    var inaltimeCard = 64f
                    if (fNorma > 0.0) inaltimeCard += 11f
                    if (consumabile.isNotEmpty()) inaltimeCard += 13f

                    if (y + inaltimeCard > 790f) {
                        pdfDocument.finishPage(page)
                        nrPagina++
                        pageInfo = PdfDocument.PageInfo.Builder(595, 842, nrPagina).create()
                        page = pdfDocument.startPage(pageInfo)
                        canvas = page.canvas
                        y = 45f
                        deseneazaAntet(estePrimaPagina = false)
                        canvas.drawRect(35f, y - 10f, 560f, y + 14f, paintAtelierBanner)
                        canvas.drawRect(35f, y - 10f, 560f, y + 14f, paintBorder)
                        canvas.drawText("$etichetaAtelier (continuare)", 42f, y + 6f, paintAtelierTitlu)
                        y += 24f
                    }

                    val startYCard = y - 8f
                    val endYCard = startYCard + inaltimeCard

                    canvas.drawRoundRect(35f, startYCard, 560f, endYCard, 4f, 4f, paintReperCardBg)
                    canvas.drawRoundRect(35f, startYCard, 560f, endYCard, 4f, 4f, paintBorder)

                    val textTitluReper = "${idxPiesa + 1}. $denumire  [Cod: $cod]"
                    canvas.drawText(textTitluReper, 42f, y + 4f, paintReperTitlu)

                    val textNecesarUnitate = "Necesar: $buc buc / scaun"
                    canvas.drawText(textNecesarUnitate, 440f, y + 4f, paintTextBold)
                    y += 16f

                    canvas.drawText("Configurație Stoc:", 42f, y, paintEticheta)
                    if (stocSeparat) {
                        canvas.drawRect(125f, y - 9f, 550f, y + 3f, paintBadgeSeparatBg)
                        canvas.drawText(tipStocText, 130f, y, paintBadgeSeparatText)
                    } else {
                        canvas.drawRect(125f, y - 9f, 550f, y + 3f, paintBadgeComunBg)
                        canvas.drawText(tipStocText, 130f, y, paintBadgeComunText)
                    }
                    y += 13f

                    canvas.drawText("Faze Tehnologice:", 42f, y, paintEticheta)
                    val fazeAfisat = if (fazeStr.length > 78) fazeStr.take(75) + "…" else fazeStr
                    canvas.drawText(fazeAfisat, 125f, y, paintValoare)
                    y += 13f

                    canvas.drawText("Destinație / Sub.:", 42f, y, paintEticheta)
                    val subDestAfisat = if (subDestStr.length > 78) subDestStr.take(75) + "…" else subDestStr
                    canvas.drawText(subDestAfisat, 125f, y, paintValoare)
                    y += 13f

                    if (fNorma > 0.0) {
                        canvas.drawText("Normă Consum:", 42f, y, paintEticheta)
                        canvas.drawText("${formateazaNumarFaraNotatieStiintifica(fNorma)} mp / săptămână", 125f, y, paintValoare)
                        y += 11f
                    }

                    if (consumabile.isNotEmpty()) {
                        canvas.drawText("Auxiliare / BOM:", 42f, y, paintEticheta)
                        val auxText = consumabile.joinToString(", ") { c ->
                            "${c["numeConsumabil"]} (${formateazaNumarFaraNotatieStiintifica(c["normaPerBuc"])} ${c["unitate"]}/buc)"
                        }
                        val auxAfisat = if (auxText.length > 78) auxText.take(75) + "…" else auxText
                        canvas.drawText(auxAfisat, 125f, y, paintValoare)
                        y += 13f
                    }

                    y += 10f
                }
                y += 10f
            }

            // Footer pagina curenta
            canvas.drawText("Sistem Gestiune Fabrică • Hartă flux tehnologic generată automat", 35f, 815f, paintSub)
            canvas.drawText("Pagina $nrPagina", 520f, 815f, paintSub)
            pdfDocument.finishPage(page)

            val folderCache = File(context.cacheDir, "harti_flux").apply { if (!exists()) mkdirs() }
            val fisierDest = File(folderCache, "Harta_Flux_${idModel}.pdf")
            val outputStream = FileOutputStream(fisierDest)
            pdfDocument.writeTo(outputStream)
            outputStream.close()
            pdfDocument.close()

            val uriSecurizat = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fisierDest)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uriSecurizat)
                putExtra(Intent.EXTRA_SUBJECT, "Hartă Tehnologică Flux: $numeModel")
                putExtra(Intent.EXTRA_TEXT, "Atașat harta fluxului tehnologic pe ateliere și faze pentru $numeModel.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Deschide / Exportă Harta Flux PDF"))
            statusMesajText = "Harta tehnologică PDF a fost generată cu succes!"
        } catch (e: Exception) {
            statusMesajText = "Eroare la generarea PDF: ${e.message}"
        }
    }

    LaunchedEffect(Unit) {
        firestore.collection("comenzi_productie").document("semifabricate_comune").get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    val structuraComuneInit = mapOf(
                        "modelId" to "semifabricate_comune",
                        "modelNume" to "🪵 SEMIFABRICATE",
                        "cantitateScaune" to 0,
                        "stare" to "In Lucru",
                        "retetaBOM" to listOf<Any>()
                    )
                    firestore.collection("comenzi_productie").document("semifabricate_comune").set(structuraComuneInit, SetOptions.merge())
                }
            }

        firestore.collection("comenzi_productie").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val listaNoua = snapshot.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
                listaModeleScaune = listaNoua
                modelSelectatPtReteta?.let { curent ->
                    val idDocCurent = curent["idDoc"]?.toString()
                    val gasit = listaNoua.find { it["idDoc"]?.toString() == idDocCurent }
                    if (gasit != null) {
                        modelSelectatPtReteta = gasit
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- 1. BARĂ TITLU ȘI NAVIGARE ---
        item {
            Column {
                Text("Configurator Rețete", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Definire structură piese și ateliere", fontSize = 12.sp, color = Color.Gray)
            }
        }

        // --- 2. MODUL GENERARE MODEL NOU DE LA ZERO ---
        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, if (extindeProdusNou) Color(0xFF2E7D32) else Color(0xFFE5E5E5), RoundedCornerShape(12.dp)),
                colors = CardDefaults.cardColors(containerColor = if (extindeProdusNou) Color.White else Color(0xFFF8F9FA))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().clickable { extindeProdusNou = !extindeProdusNou; extindeClonare = false }) {
                        Text(text = "✨ GENEREAZĂ REȚETĂ PENTRU MODEL NOU (GOL)", fontWeight = FontWeight.Black, fontSize = 14.sp, color = if (extindeProdusNou) Color(0xFF2E7D32) else Color(0xFF495057))
                        Text(text = if (extindeProdusNou) "Ascunde ▲" else "Deschide Formular ▼", fontSize = 11.sp, color = Color.Gray)
                    }

                    AnimatedVisibility(visible = extindeProdusNou) {
                        Column(modifier = Modifier.padding(top = 16.dp)) {
                            OutlinedTextField(value = nouModelNume, onValueChange = { nouModelNume = it }, label = { Text("Denumire Model Scaun") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(value = nouModelId, onValueChange = { nouModelId = it }, label = { Text("ID Cod Model Unic (Ex: tonstad_oak_5)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    if (nouModelNume.trim().isEmpty() || nouModelId.trim().isEmpty()) { statusMesajText = "Completați ambele câmpuri!"; return@Button }
                                    seIncarca = true
                                    val structuraScaunNouMap = mapOf("modelId" to nouModelId.trim().lowercase(), "modelNume" to nouModelNume.trim(), "cantitateScaune" to 0, "stare" to "In Asteptare", "retetaBOM" to listOf<Any>(), "stocSeparatPerProdus" to false)
                                    firestore.collection("comenzi_productie").document(nouModelId.trim().lowercase()).set(structuraScaunNouMap, SetOptions.merge())
                                        .addOnSuccessListener { seIncarca = false; extindeProdusNou = false; nouModelNume = ""; nouModelId = ""; statusMesajText = "Modelul nou a fost adăugat!" }
                                        .addOnFailureListener { seIncarca = false; statusMesajText = "Eroare rețea: Nu s-a putut crea produsul." }
                                },
                                modifier = Modifier.fillMaxWidth().height(44.dp), enabled = !seIncarca, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                            ) { Text("CREEAZĂ PRODUS NOU ÎN CLOUD 💾", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // --- 3. SELECTARE ȘI MODUL INTEGRAT DE CLONARE PRODUS ---
        item {
            Text("2. Selectați Modelul Sursă pentru Rețetă:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxItemsInEachRow = 2 // 💡 FORȚEAZĂ AFIȘAREA PE FIX 2 COLOANE
                ) {
                    listaModeleScaune.distinctBy { it["modelId"]?.toString() }.forEach { model ->
                        val mNume = model["modelNume"]?.toString() ?: "Scaun"
                        val esteSelectat = modelSelectatPtReteta?.get("modelId")?.toString() == model["modelId"]?.toString()

                        // Adăugăm Modifier.weight(1f) pe fiecare cip pentru ca ambele coloane să fie egale ca lățime
                        Box(modifier = Modifier.weight(1f)) {
                            FilterChip(
                                selected = esteSelectat,
                                onClick = { modelSelectatPtReteta = model; IDReperText = ""; denumirePiesaText = ""; cantitateNecesaraText = ""; subansambluDestinatieText = ""; extindeClonare = false; esteModEditarePiesa = false; statusMesajText = "" },
                                label = {
                                    Text(
                                        mNume.uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth() // Centrează textul în interiorul butonului
                                    )
                                },
                                modifier = Modifier.fillMaxWidth() // Întinde butonul pe toată jumătatea de coloană
                            )
                        }
                    }

                    // Truc vizual: Dacă numărul total de produse este impar, adăugăm un spațiu gol
                    // pe cealaltă jumătate pentru ca ultimul buton să nu se lăbească pe tot ecranul
                    if (listaModeleScaune.distinctBy { it["modelId"]?.toString() }.size % 2 != 0) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                modelSelectatPtReteta?.let { modelActiv ->
                    val idDocModelDeSters = modelActiv["idDoc"]?.toString() ?: ""
                    val mNumeCurent = modelActiv["modelNume"]?.toString() ?: "Scaun"
                    val retetaBOMDeCopiat = modelActiv["retetaBOM"] as? List<*> ?: listOf<Any>()

                    Card(modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF0D6EFD).copy(alpha = 0.5f), RoundedCornerShape(12.dp)), colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F4F8))) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Column(modifier = Modifier.fillMaxWidth().clickable { extindeClonare = !extindeClonare; extindeProdusNou = false }) {
                                Text(text = "👯‍♂️ DUPLICĂ TOATĂ STRUCTURA CURENTĂ PENTRU ALT MODEL", fontWeight = FontWeight.Black, fontSize = 14.sp, color = Color(0xFF0D6EFD))
                                Text(text = if (extindeClonare) "Ascunde ▲" else "Deschide formularul de clonare ▼", fontSize = 11.sp, color = Color.Gray)
                            }
                            AnimatedVisibility(visible = extindeClonare) {
                                Column(modifier = Modifier.padding(top = 16.dp)) {
                                    OutlinedTextField(value = clonatModelNume, onValueChange = { clonatModelNume = it }, label = { Text("Nume model duplicat") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(value = clonatModelId, onValueChange = { clonatModelId = it }, label = { Text("Cod ID model duplicat") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = {
                                            if (clonatModelNume.trim().isEmpty() || clonatModelId.trim().isEmpty()) { statusMesajText = "Completați ambele câmpuri!"; return@Button }
                                            seIncarca = true
                                            val structuraClonataMap = mapOf("modelId" to clonatModelId.trim().lowercase(), "modelNume" to clonatModelNume.trim(), "cantitateScaune" to 100, "stare" to "In Lucru", "retetaBOM" to retetaBOMDeCopiat, "stocSeparatPerProdus" to false)
                                            firestore.collection("comenzi_productie").document(clonatModelId.trim().lowercase()).set(structuraClonataMap, SetOptions.merge())
                                                .addOnSuccessListener { seIncarca = false; extindeClonare = false; clonatModelNume = ""; clonatModelId = ""; statusMesajText = "Modelul a fost clonat live!" }
                                                .addOnFailureListener { seIncarca = false; statusMesajText = "Eroare rețea la clonare." }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(44.dp), enabled = !seIncarca, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D6EFD))
                                    ) { Text("REPLICĂ ACUM TOATE REPERELE IN CLOUD 🚀", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (idDocModelDeSters.isEmpty()) return@Button
                            seIncarca = true
                            firestore.collection("comenzi_productie").document(idDocModelDeSters).delete().addOnSuccessListener { seIncarca = false; modelSelectatPtReteta = null; statusMesajText = "Produsul '$mNumeCurent' a fost eliminat definitiv!" }
                                .addOnFailureListener { seIncarca = false; statusMesajText = "Eroare rețea la ștergere." }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC3545)), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().height(42.dp), enabled = !seIncarca
                    ) { Text("🗑️ ȘTERGE DEFINITIV PRODUSUL SELECTAT", fontSize = 12.sp, fontWeight = FontWeight.Black) }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { genereazaSiExportaHartaFluxPdf(modelActiv) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198754)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("📄 EXPORTĂ HARTĂ TEHNOLOGICĂ FLUX (PDF)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
// --- 4. FORMULAR COMPONENTE REPERE (MODIFICAT PENTRU SUBANSAMBLE MULTIPLE) ---
        item {
            modelSelectatPtReteta?.let { modelActiv ->
                Card(modifier = Modifier.fillMaxWidth().border(1.dp, if (esteModEditarePiesa) Color(0xFF0D6EFD) else Color(0xFFE5E5E5), RoundedCornerShape(12.dp)), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = if (esteModEditarePiesa) "✏️ EDITARE REPER ÎN REȚETĂ" else "🧱 ADĂUGARE REPER NOU ÎN REȚETĂ", fontWeight = FontWeight.Black, color = if (esteModEditarePiesa) Color(0xFF0D6EFD) else MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(value = IDReperText, onValueChange = { IDReperText = it }, label = { Text("ID Unic Reper") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(modifier = Modifier.height(6.dp))

                        // Bifa Stoc separat per produs (la nivel de model selectat)
                        val docIdModelActiv = modelActiv["idDoc"]?.toString() ?: ""
                        val esteStocSeparatActiv = (modelActiv["stocSeparatPerProdus"] as? Boolean) ?: false
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                val nouaValoare = !esteStocSeparatActiv
                                if (docIdModelActiv.isNotEmpty()) {
                                    val modelActualizat = modelActiv.toMutableMap()
                                    modelActualizat["stocSeparatPerProdus"] = nouaValoare
                                    modelSelectatPtReteta = modelActualizat
                                    firestore.collection("comenzi_productie")
                                        .document(docIdModelActiv)
                                        .update("stocSeparatPerProdus", nouaValoare)
                                }
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = esteStocSeparatActiv,
                                onCheckedChange = { nouaValoare ->
                                    if (docIdModelActiv.isNotEmpty()) {
                                        val modelActualizat = modelActiv.toMutableMap()
                                        modelActualizat["stocSeparatPerProdus"] = nouaValoare
                                        modelSelectatPtReteta = modelActualizat
                                        firestore.collection("comenzi_productie")
                                            .document(docIdModelActiv)
                                            .update("stocSeparatPerProdus", nouaValoare)
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Stoc separat per produs (trasabilitate strictă)",
                                fontSize = 12.sp,
                                color = if (esteStocSeparatActiv) Color(0xFF0D6EFD) else Color.DarkGray,
                                fontWeight = if (esteStocSeparatActiv) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(value = denumirePiesaText, onValueChange = { denumirePiesaText = it }, label = { Text("Denumire Piesă Comercială") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(value = cantitateNecesaraText, onValueChange = { cantitateNecesaraText = it }, label = { Text("Cantitate necesară per scaun") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(value = normaConsumText, onValueChange = { normaConsumText = it }, label = { Text("Normă consum (mp/săptămână)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Spacer(modifier = Modifier.height(10.dp))
// ZONĂ NOUĂ: Adăugare Subansamble Multiple cu Cantitate Specifică per Subansamblu
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = subansambluDestinatieText,
                                onValueChange = { subansambluDestinatieText = it },
                                label = { Text("Subansamblu Destinație (ex: agregat fata)") },
                                modifier = Modifier.weight(1.5f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = cantitateSubansambluText,
                                onValueChange = { cantitateSubansambluText = it },
                                label = { Text("Buc/Sub") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.8f),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val sb = subansambluDestinatieText.trim().lowercase()
                                    val qSub = cantitateSubansambluText.toIntOrNull() ?: 1
                                    if (sb.isNotEmpty()) {
                                        val nouaHarta = hartaSubansambleNomenclator.toMutableMap()
                                        nouaHarta[sb] = qSub
                                        hartaSubansambleNomenclator = nouaHarta
                                        subansambluDestinatieText = ""
                                        cantitateSubansambluText = "1"
                                        // Actualizăm automat cantitatea necesară per scaun ca sumă a subansamblelor dacă utilizatorul dorește
                                        val suma = nouaHarta.values.sum()
                                        if (suma > 0) {
                                            cantitateNecesaraText = suma.toString()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("+ ASOCIAZĂ", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (hartaSubansambleNomenclator.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Subansamble asociate & cantitate per subansamblu (apasă pentru ștergere):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                hartaSubansambleNomenclator.forEach { (subNume, subCant) ->
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            val nouaHarta = hartaSubansambleNomenclator.toMutableMap()
                                            nouaHarta.remove(subNume)
                                            hartaSubansambleNomenclator = nouaHarta
                                            val suma = nouaHarta.values.sum()
                                            if (suma > 0) cantitateNecesaraText = suma.toString()
                                        },
                                        label = { Text("🪵 $subNume ($subCant buc) ✕", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
// Zonă Adăugare Faze
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = fazaPrelucrareText,
                                onValueChange = { fazaPrelucrareText = it },
                                label = { Text("Adaugă Fază Prelucrare (ex: Frezare CNC)") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val fz = fazaPrelucrareText.trim()
                                    if (fz.isNotEmpty() && !listaFazeNomenclator.contains(fz)) {
                                        listaFazeNomenclator = listaFazeNomenclator + fz
                                        fazaPrelucrareText = ""
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Text("+ FAZĂ", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (listaFazeNomenclator.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Fazele adăugate pe acest reper (apasă pentru ștergere):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listaFazeNomenclator.forEachIndexed { fIdx, fItem ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { listaFazeNomenclator = listaFazeNomenclator.filterIndexed { index, _ -> index != fIdx } },
                                        label = { Text("⚙️ ${fIdx + 1}. $fItem ✕", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
// ZONĂ NOUĂ: Consumabile & Auxiliare asociate (Aracet, Lac, Feronerie, etc.)
                        Text("Consumabile & Materiale Auxiliare (Aracet, Lac, Feronerie):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00695C))
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = consumabilNumeText,
                                onValueChange = { consumabilNumeText = it },
                                label = { Text("Nume consumabil (ex: Aracet)") },
                                modifier = Modifier.weight(1.5f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = consumabilNormaText,
                                onValueChange = { consumabilNormaText = it },
                                label = { Text("Consum/buc") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.9f),
                                singleLine = true
                            )
                            // UM scurt
                            Box(modifier = Modifier.weight(0.7f)) {
                                OutlinedTextField(
                                    value = consumabilUnitateText,
                                    onValueChange = { consumabilUnitateText = it },
                                    label = { Text("UM") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                            Button(
                                onClick = {
                                    val cNume = consumabilNumeText.trim()
                                    val cNorma = consumabilNormaText.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    val cUM = consumabilUnitateText.trim().ifEmpty { "buc" }
                                    if (cNume.isNotEmpty() && cNorma > 0.0) {
                                        val nouaLista = listaConsumabileNomenclator.toMutableList()
                                        // Eliminăm dacă exista deja cu același nume
                                        nouaLista.removeAll { it["numeConsumabil"]?.toString()?.equals(cNume, ignoreCase = true) == true }
                                        nouaLista.add(
                                            mapOf(
                                                "numeConsumabil" to cNume,
                                                "normaPerBuc" to cNorma,
                                                "unitate" to cUM
                                            )
                                        )
                                        listaConsumabileNomenclator = nouaLista
                                        consumabilNumeText = ""
                                        consumabilNormaText = ""
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
                            ) {
                                Text("+ AUX", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (listaConsumabileNomenclator.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Consumabile asociate (apasă pentru ștergere):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00695C))
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                listaConsumabileNomenclator.forEachIndexed { cIdx, cItem ->
                                    val cNume = cItem["numeConsumabil"]?.toString() ?: ""
                                    val cNorma = formateazaNumarFaraNotatieStiintifica(cItem["normaPerBuc"])
                                    val cUM = cItem["unitate"]?.toString() ?: ""
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            listaConsumabileNomenclator = listaConsumabileNomenclator.filterIndexed { index, _ -> index != cIdx }
                                        },
                                        label = {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("🧪 $cNume", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text("$cNorma $cUM / buc  ✕", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFDC3545))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Atelier asociat (Atelier 0 este opțional pentru prelucrare):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            optiuniAteliere.forEach { at ->
                                val textEticheta = when (at) {
                                    "Atelier0" -> "Atelier 0 (Prelucrare)"
                                    "Atelier1" -> "Atelier 1 (Debitare)"
                                    "Atelier2" -> "Atelier 2 (Montaj)"
                                    "Atelier3" -> "Atelier 3 (Finisaj)"
                                    "Atelier4" -> "Atelier 4 (Ambalare)"
                                    else -> at
                                }
                                FilterChip(
                                    selected = atelierSelectatAcum == at,
                                    onClick = { atelierSelectatAcum = at },
                                    label = { Text(textEticheta, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                                    modifier = Modifier.width(115.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (esteModEditarePiesa) {
                                OutlinedButton(onClick = {
                                    esteModEditarePiesa = false; IDReperText = ""; denumirePiesaText = ""; cantitateNecesaraText = ""; normaConsumText = ""
                                    subansambluDestinatieText = ""; cantitateSubansambluText = "1"; hartaSubansambleNomenclator = emptyMap()
                                    fazaPrelucrareText = ""; listaFazeNomenclator = emptyList()
                                    consumabilNumeText = ""; consumabilNormaText = ""; listaConsumabileNomenclator = emptyList()
                                }, modifier = Modifier.weight(1f)) { Text("ANULEAZĂ") }
                            }
                            Button(
                                onClick = {
                                    val qtyS = cantitateNecesaraText.toIntOrNull() ?: 0
                                    if (IDReperText.trim().isEmpty() || denumirePiesaText.trim().isEmpty() || qtyS <= 0) { statusMesajText = "Completați corect!"; return@Button }
                                    val docId = modelActiv["idDoc"]?.toString() ?: ""
                                    if (docId.isEmpty()) { statusMesajText = "Eroare: ID Document inexistent!"; return@Button }
                                    seIncarca = true
// Sincronizare automată în caz că utilizatorul a uitat să apese butonul "+" la subansamble
                                    var hartaFinalaSubansamble = hartaSubansambleNomenclator.toMutableMap()
                                    val subansambluRamasInText = subansambluDestinatieText.trim().lowercase()
                                    if (subansambluRamasInText.isNotEmpty() && !hartaFinalaSubansamble.containsKey(subansambluRamasInText)) {
                                        val qRamas = cantitateSubansambluText.toIntOrNull() ?: 1
                                        hartaFinalaSubansamble[subansambluRamasInText] = qRamas
                                    }
                                    val subansambleFinaleList = hartaFinalaSubansamble.keys.toList()
                                    val stringSubansambleComplet = subansambleFinaleList.joinToString(", ")
// Sincronizare automată în caz că a uitat să apese "+" la faze
                                    var fazeListFinale = listaFazeNomenclator
                                    val fazaRamasaInText = fazaPrelucrareText.trim()
                                    if (fazaRamasaInText.isNotEmpty() && !fazeListFinale.contains(fazaRamasaInText)) {
                                        fazeListFinale = fazeListFinale + fazaRamasaInText
                                    }
                                    val stringFazeComplet = fazeListFinale.joinToString(", ")
                                    val retetaCurentaBOM = (modelActiv["retetaBOM"] as? List<*>) ?: listOf<Any>()
                                    val mutabilRetetaBOM = retetaCurentaBOM.map { it as? Map<String, Any> ?: emptyMap() }.toMutableList()
                                    val normaConsumVal = normaConsumText.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    val structuraPiesaMap = mapOf(
                                        "reperId" to IDReperText.trim(),
                                        "denumirePiesa" to denumirePiesaText.trim(),
                                        "cantitateNecesara" to qtyS,
                                        "normaConsum" to normaConsumVal,
                                        "atelierAsociat" to atelierSelectatAcum,
                                        "subansambluDestinatie" to stringSubansambleComplet,
                                        "subansambleList" to subansambleFinaleList,
                                        "cantitatiSubansamble" to hartaFinalaSubansamble,
                                        "fazaPrelucrare" to stringFazeComplet,
                                        "fazeList" to fazeListFinale,
                                        "consumabileList" to listaConsumabileNomenclator
                                    )
                                    if (esteModEditarePiesa && indexPiesaEditata >= 0) { mutabilRetetaBOM[indexPiesaEditata] = structuraPiesaMap } else { mutabilRetetaBOM.add(structuraPiesaMap) }
                                    firestore.collection("comenzi_productie").document(docId).set(mapOf("retetaBOM" to mutabilRetetaBOM), SetOptions.merge())
                                        .addOnSuccessListener {
                                            seIncarca = false; esteModEditarePiesa = false; IDReperText = ""; denumirePiesaText = ""; cantitateNecesaraText = ""; normaConsumText = ""
                                            subansambluDestinatieText = ""; cantitateSubansambluText = "1"; hartaSubansambleNomenclator = emptyMap()
                                            fazaPrelucrareText = ""; listaFazeNomenclator = emptyList()
                                            consumabilNumeText = ""; consumabilNormaText = ""; listaConsumabileNomenclator = emptyList()
                                            statusMesajText = "Rețetă salvată în Cloud!"
                                            val modelActualizat = modelActiv.toMutableMap()
                                            modelActualizat["retetaBOM"] = mutabilRetetaBOM
                                            modelSelectatPtReteta = modelActualizat
                                        }
                                        .addOnFailureListener { seIncarca = false; statusMesajText = "Eroare salvat în cloud." }
                                },
                                modifier = Modifier.weight(1.5f), enabled = !seIncarca, colors = ButtonDefaults.buttonColors(containerColor = if (esteModEditarePiesa) Color(0xFF0D6EFD) else MaterialTheme.colorScheme.primary)
                            ) { Text(if (esteModEditarePiesa) "MODIFICĂ REPER 📝" else "ADAUGĂ REPER IN RETETĂ 💾", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
// --- 5. CASERTA TEXT STATUS FIXATĂ ---
        item {
            if (statusMesajText.isNotEmpty()) {
                Text(
                    text = statusMesajText,
                    color = if (statusMesajText.contains("Eroare")) Color(0xFFDC3545) else Color(0xFF198754),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
// --- 6. LISTARE ELEMENTE REPERE CU BUTOANE ACTIVE ---
        // --- 6. LISTARE ELEMENTE REPERE CU BUTOANE ACTIVE ---
        val pieseAfisateLista = if (modelSelectatPtReteta != null) {
            (modelSelectatPtReteta?.get("retetaBOM") as? List<*>) ?: listOf<Any>() // <- Adăugat <Any>
        } else {
            listOf<Any>() // <- Adăugat <Any>
        }

        itemsIndexed(items = pieseAfisateLista) { idx, anyNode ->
            val piesa = anyNode as? Map<*, *> ?: mapOf<Any, Any>()
            val rId = piesa["reperId"]?.toString() ?: "unknown"
            val dNume = piesa["denumirePiesa"]?.toString() ?: rId
            val fAtelier = piesa["atelierAsociat"]?.toString() ?: "Atelier1"
            val fDestinatie = piesa["subansambluDestinatie"]?.toString() ?: ""
            val fFaza = piesa["fazaPrelucrare"]?.toString() ?: ""
            val cQty = (piesa["cantitateNecesara"] as? Long)?.toInt() ?: 1
            val fNormaConsum = (piesa["normaConsum"] as? Number)?.toDouble() ?: 0.0
            val fConsumabileAfisare = (piesa["consumabileList"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

            Card(modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFFE5E5E5), RoundedCornerShape(10.dp)), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        val stocSeparatModel = modelSelectatPtReteta?.get("stocSeparatPerProdus") as? Boolean ?: false
                        val modelIdSelectat = modelSelectatPtReteta?.get("modelId")?.toString() ?: ""
                        val idDocStocReper = if (stocSeparatModel && modelIdSelectat.isNotEmpty()) "${rId}_${modelIdSelectat}_$fAtelier" else "${rId}_$fAtelier"

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = dNume, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))

                            // Badge Tip Stoc
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (stocSeparatModel) Color(0xFFE3F2FD) else Color(0xFFFFF3E0),
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (stocSeparatModel) Color(0xFF90CAF9) else Color(0xFFFFCC80))
                            ) {
                                Text(
                                    text = if (stocSeparatModel) "🏷️ STOC SEPARAT" else "🪵 STOC COMUN",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (stocSeparatModel) Color(0xFF0D6EFD) else Color(0xFFE65100),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        val textSubInfo = if (fDestinatie.isNotEmpty()) " | Destinații: $fDestinatie" else ""
                        val textFazaInfo = if (fFaza.isNotEmpty()) " | Faze: $fFaza" else ""
                        val textNormaInfo = if (fNormaConsum > 0) " | Normă: ${formateazaNumarFaraNotatieStiintifica(fNormaConsum)} mp/săpt" else ""
                        Text(text = "Cod: $rId | Atelier: $fAtelier$textFazaInfo$textSubInfo$textNormaInfo | Necesar: $cQty buc", fontSize = 12.sp, color = Color.Gray)

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Depozit Doc ID: $idDocStocReper",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (stocSeparatModel) Color(0xFF0D6EFD) else Color(0xFFE65100)
                        )

                        if (fConsumabileAfisare.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val textAux = fConsumabileAfisare.joinToString(", ") { c ->
                                "${c["numeConsumabil"]} (${formateazaNumarFaraNotatieStiintifica(c["normaPerBuc"])} ${c["unitate"]}/buc)"
                            }
                            Text(text = "🧪 Auxiliare: $textAux", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF00695C))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
// BUTON EDITARE REPER
                        OutlinedButton(
                            onClick = {
                                esteModEditarePiesa = true; indexPiesaEditata = idx; IDReperText = rId; denumirePiesaText = dNume
                                cantitateNecesaraText = cQty.toString(); atelierSelectatAcum = fAtelier; statusMesajText = ""
                                val fNormaConsumStr = formateazaNumarFaraNotatieStiintifica(piesa["normaConsum"])
                                normaConsumText = fNormaConsumStr
// Preluare dinamică subansamble din cloud sau din string-ul vechi salvat anterior
                                val fCantitatiMap = (piesa["cantitatiSubansamble"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                                    val key = k?.toString()?.trim()?.lowercase() ?: return@mapNotNull null
                                    val cant = (v as? Long)?.toInt() ?: (v as? Int) ?: 1
                                    key to cant
                                }?.toMap() ?: emptyMap()

                                val fSubansambleList = (piesa["subansambleList"] as? List<*>)?.mapNotNull { it?.toString()?.trim()?.lowercase() } ?: emptyList()
                                val listaSubTmp = if (fSubansambleList.isNotEmpty()) fSubansambleList else if (fDestinatie.isNotEmpty()) fDestinatie.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() } else emptyList()

                                hartaSubansambleNomenclator = if (fCantitatiMap.isNotEmpty()) {
                                    fCantitatiMap
                                } else {
                                    // Dacă nu are cantități explicite salvate anterior, presupunem 1 buc per subansamblu sau împărțim
                                    listaSubTmp.associateWith { 1 }
                                }
                                subansambluDestinatieText = ""
                                cantitateSubansambluText = "1"
// Preluare dinamică faze din cloud sau text vechi
                                val fFazeList = (piesa["fazeList"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                listaFazeNomenclator = if (fFazeList.isNotEmpty()) fFazeList else if (fFaza.isNotEmpty()) fFaza.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() } else emptyList()
                                fazaPrelucrareText = ""

// Preluare dinamică consumabile asociate
                                val fConsumabileRaw = (piesa["consumabileList"] as? List<*>) ?: emptyList<Any>()
                                listaConsumabileNomenclator = fConsumabileRaw.mapNotNull { it as? Map<String, Any> }
                                consumabilNumeText = ""
                                consumabilNormaText = ""
                            },
                            shape = RoundedCornerShape(6.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("Editare ✏️", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D6EFD)) }
// BUTON ȘTERGERE REPER
                        Button(
                            onClick = {
                                seIncarca = true
                                val mutabilStergere = pieseAfisateLista.map { it as? Map<String, Any> ?: emptyMap() }.toMutableList()
                                mutabilStergere.removeAt(idx)
                                firestore.collection("comenzi_productie").document(modelSelectatPtReteta?.get("idDoc")?.toString() ?: "").set(mapOf("retetaBOM" to mutabilStergere), SetOptions.merge())
                                    .addOnSuccessListener {
                                        seIncarca = false; statusMesajText = "Reper eliminat din rețetă!"
                                        val modelActualizat = modelSelectatPtReteta?.toMutableMap()
                                        modelActualizat?.set("retetaBOM", mutabilStergere)
                                        modelSelectatPtReteta = modelActualizat
// Închide modul de editare dacă piesa curentă tocmai a fost ștearsă
                                        if (esteModEditarePiesa && indexPiesaEditata == idx) {
                                            esteModEditarePiesa = false
                                            IDReperText = ""; denumirePiesaText = ""; cantitateNecesaraText = ""
                                            subansambluDestinatieText = ""; cantitateSubansambluText = "1"; hartaSubansambleNomenclator = emptyMap()
                                            fazaPrelucrareText = ""; listaFazeNomenclator = emptyList()
                                            consumabilNumeText = ""; consumabilNormaText = ""; listaConsumabileNomenclator = emptyList()
                                        }
                                    }
                                    .addOnFailureListener { seIncarca = false; statusMesajText = "Eroare rețea la eliminare." }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC3545)), shape = RoundedCornerShape(6.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp), enabled = !seIncarca
                        ) { Text("Șterge 🗑️", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                    }
                }
            }
        }
    }
}