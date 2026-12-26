package com.example.sistem_gestiune_fabrica.screens

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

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

private fun culoareColoana(coloana: String): Int = when (coloana) {
    "Atelier0" -> Color.rgb(100, 116, 139)
    "Atelier1" -> Color.rgb(121, 85, 72)
    "Atelier2" -> Color.rgb(217, 119, 6)
    "Atelier3" -> Color.rgb(37, 99, 235)
    "Atelier4" -> Color.rgb(13, 148, 136)
    else -> Color.rgb(22, 130, 70)
}

private fun titluColoana(coloana: String): Pair<String, String> = when (coloana) {
    "Atelier0" -> "ATELIER 0" to "Prelucrare"
    "Atelier1" -> "ATELIER 1" to "Digital print & debitare"
    "Atelier2" -> "ATELIER 2" to "Montaj agregate"
    "Atelier3" -> "ATELIER 3" to "Finisaj & vopsitorie"
    "Atelier4" -> "ATELIER 4" to "Componente ambalare"
    else -> "ATELIER 4" to "Ambalare & produs finit"
}

private fun deschisa(culoare: Int, cat: Float = 0.9f): Int {
    fun c(v: Int) = (v + (255 - v) * cat).toInt()
    return Color.rgb(c(Color.red(culoare)), c(Color.green(culoare)), c(Color.blue(culoare)))
}

internal fun vopsea(marime: Float, culoare: Int = Color.rgb(33, 37, 41), bold: Boolean = false, aliniere: Paint.Align = Paint.Align.LEFT) = Paint().apply {
    color = culoare
    textSize = marime
    typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    textAlign = aliniere
    isAntiAlias = true
}

internal fun umplere(culoare: Int) = Paint().apply { color = culoare; style = Paint.Style.FILL; isAntiAlias = true }
private fun contur(culoare: Int, grosime: Float) = Paint().apply { color = culoare; style = Paint.Style.STROKE; strokeWidth = grosime; isAntiAlias = true }

/** Împarte textul pe rânduri; codurile lungi se rup după "_" sau "-", iar în ultimă instanță pe litere. */
internal fun peRanduri(text: String, paint: Paint, latime: Float, maxRanduri: Int = Int.MAX_VALUE): List<String> {
    val randuri = mutableListOf<String>()
    var curent = ""
    fun adauga(bucata: String) {
        if (paint.measureText((curent + bucata).trimEnd()) <= latime) { curent += bucata; return }
        if (curent.isNotBlank()) { randuri.add(curent.trim()); curent = "" }
        var rest = bucata
        while (paint.measureText(rest.trimEnd()) > latime && rest.length > 1) {
            val incape = paint.breakText(rest, true, latime, null).coerceAtLeast(1)
            randuri.add(rest.take(incape)); rest = rest.drop(incape)
        }
        curent = rest
    }
    Regex("[^ _-]*[ _-]?").findAll(text).map { it.value }.filter { it.isNotEmpty() }.forEach { adauga(it) }
    if (curent.isNotBlank()) randuri.add(curent.trim())
    if (randuri.size <= maxRanduri) return randuri
    var ultim = randuri[maxRanduri - 1]
    while (ultim.isNotEmpty() && paint.measureText("$ultim…") > latime) ultim = ultim.dropLast(1)
    return randuri.take(maxRanduri - 1) + "$ultim…"
}

/** Element dintr-o coloană: o casetă sau (nod = null) culoarul liber prin care trece o legătură peste coloană. */
private class Element(val nod: NodFlux?, val coloana: Int, val inaltime: Float) {
    var y = 0f
    val centru get() = y + inaltime / 2f
    val inainte = mutableListOf<Element>()
    val dupa = mutableListOf<Element>()
}

fun scrieHartaFluxPdf(model: Map<String, Any>, iesire: OutputStream) {
    // Prima trecere numără paginile, pentru "Pagina x din y"
    val numar = PdfDocument().let { ciorna -> HartaFluxPdf(model, ciorna, 0).deseneaza().also { ciorna.close() } }
    val document = PdfDocument()
    try {
        HartaFluxPdf(model, document, numar).deseneaza()
        document.writeTo(iesire)
    } finally {
        document.close()
    }
}

private class HartaFluxPdf(model: Map<String, Any>, private val document: PdfDocument, private val totalPagini: Int) {
    private val numeModel = model["modelNume"]?.toString() ?: "Produs"
    private val idModel = model["modelId"]?.toString() ?: ""
    private val stocSeparat = model["stocSeparatPerProdus"] as? Boolean ?: false
    private val lot = (model["cantitateScaune"] as? Number)?.toInt() ?: 0
    private val reteta = (model["retetaBOM"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
    private val flux = construiesteFlux(numeModel, reteta)
    private val data = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        .apply { timeZone = TimeZone.getTimeZone("Europe/Bucharest") }.format(Date())

    private var nrPagina = 0
    private var latimePagina = 0
    private var inaltimePagina = 0
    private lateinit var pagina: PdfDocument.Page
    private lateinit var canvas: Canvas

    fun deseneaza(): Int {
        deseneazaDiagrama()
        deseneazaTabel()
        return nrPagina
    }

    private fun paginaNoua(latime: Int, inaltime: Int) {
        nrPagina++
        latimePagina = latime
        inaltimePagina = inaltime
        pagina = document.startPage(PdfDocument.PageInfo.Builder(latime, inaltime, nrPagina).create())
        canvas = pagina.canvas
    }

    private fun inchidePagina() {
        val y = inaltimePagina - 14f
        canvas.drawText("Sistem Gestiune Fabrică  •  $numeModel  •  $data", 24f, y, vopsea(7.5f, Color.GRAY))
        canvas.drawText("Pagina $nrPagina din $totalPagini", latimePagina - 24f, y, vopsea(7.5f, Color.GRAY, aliniere = Paint.Align.RIGHT))
        document.finishPage(pagina)
    }

    // ---------------- PAGINA 1: DIAGRAMA ----------------
    private fun deseneazaDiagrama() {
        paginaNoua(842, 595)
        canvas.drawText("HARTĂ TEHNOLOGICĂ FLUX", 24f, 30f, vopsea(9f, Color.GRAY, bold = true))
        canvas.drawText(numeModel.uppercase(), 24f, 50f, vopsea(18f, Color.rgb(13, 71, 161), bold = true))
        val sumar = listOfNotNull(
            "${reteta.size} repere în rețetă",
            if (lot > 0) "Lot: $lot buc" else null,
            if (stocSeparat) "Stoc separat pe produs" else "Stoc comun între produse"
        ).joinToString("   •   ")
        canvas.drawText(sumar, 818f, 50f, vopsea(9f, Color.DKGRAY, aliniere = Paint.Align.RIGHT))

        val sus = 66f
        val jos = 545f
        val inaltimeAntet = 30f
        val n = flux.coloane.size

        // Dacă rețeta e lungă, desenul se micșorează uniform ca să încapă pe o pagină
        var scala = 1f
        var asezare = aseaza(n, 794f)
        repeat(6) {
            val necesar = asezare.inaltime + inaltimeAntet + 16f
            if (necesar * scala <= jos - sus) return@repeat
            scala = min(scala * 0.97f, (jos - sus) / necesar)
            asezare = aseaza(n, 794f / scala)
        }

        canvas.save()
        canvas.translate(24f, sus)
        canvas.scale(scala, scala)
        val totalY = (jos - sus) / scala
        flux.coloane.forEachIndexed { c, coloana ->
            val culoare = culoareColoana(coloana)
            val x = asezare.x(c)
            canvas.drawRoundRect(x - 6f, 0f, x + asezare.latime + 6f, totalY, 8f, 8f, umplere(deschisa(culoare, 0.94f)))
            canvas.drawRoundRect(x - 6f, 0f, x + asezare.latime + 6f, inaltimeAntet, 8f, 8f, umplere(culoare))
            val (titlu, subtitlu) = titluColoana(coloana)
            canvas.drawText(titlu, x + asezare.latime / 2f, 13f, vopsea(9.5f, Color.WHITE, true, Paint.Align.CENTER))
            canvas.drawText(subtitlu, x + asezare.latime / 2f, 24f, vopsea(7.5f, Color.WHITE, aliniere = Paint.Align.CENTER))
        }
        canvas.translate(0f, inaltimeAntet + max(8f, (totalY - inaltimeAntet - asezare.inaltime) / 2f))
        deseneazaLegaturi(asezare)
        asezare.elemente.forEach { e -> e.nod?.let { deseneazaCaseta(it, asezare.x(e.coloana), e, asezare.latime) } }
        canvas.restore()

        canvas.drawText("Culoarea săgeții arată atelierul din care pleacă piesa.   ×2 = bucăți pe produs.   ⚙ = faze de lucru, în ordine.", 24f, 562f, vopsea(8f, Color.DKGRAY))
        if (flux.avertismente.isNotEmpty()) {
            canvas.drawText("! ${flux.avertismente.size} de verificat în Nomenclator (vezi ultima pagină)", 818f, 562f, vopsea(8f, Color.rgb(198, 40, 40), true, Paint.Align.RIGHT))
        }
        inchidePagina()
    }

    private class Asezare(val elemente: List<Element>, val latime: Float, val spatiu: Float, val inaltime: Float, val trasee: List<List<Element>>) {
        fun x(coloana: Int) = 6f + coloana * (latime + spatiu)
    }

    private val pTitluCaseta = vopsea(8.5f, bold = true)
    private val pFazeCaseta = vopsea(7f, Color.rgb(94, 53, 177))

    private fun textFaze(nod: NodFlux) = "⚙ " + nod.faze.joinToString(" → ")
    private fun latimeTitlu(nod: NodFlux, latime: Float) = latime - 14f - if (nod.bucati > 1) 18f else 0f

    private fun aseaza(n: Int, latimeTotala: Float): Asezare {
        val spatiu = if (n <= 3) 90f else 52f
        val latime = min(200f, (latimeTotala - 12f - (n - 1) * spatiu) / n)
        val spatiuReal = if (n > 1) (latimeTotala - 12f - n * latime) / (n - 1) else 0f

        val dupaNod = flux.noduri.associate { nod ->
            val randuri = peRanduri(nod.denumire, pTitluCaseta, latimeTitlu(nod, latime), 2).size
            val randuriFaze = if (nod.faze.isEmpty()) 0 else peRanduri(textFaze(nod), pFazeCaseta, latime - 14f, 2).size
            val intrari = flux.legaturi.count { it.la == nod.id }
            val inaltime = max(10f + randuri * 10.5f + randuriFaze * 9f, 6f + intrari * 8f)
            nod.id to Element(nod, flux.coloane.indexOf(nod.coloana), inaltime)
        }
        val elemente = dupaNod.values.toMutableList()
        val trasee = flux.legaturi.map { l ->
            val a = dupaNod.getValue(l.deLa)
            val b = dupaNod.getValue(l.la)
            val treceri = (a.coloana + 1 until b.coloana).map { Element(null, it, 5f) }
            elemente.addAll(treceri)
            (listOf(a) + treceri + b).also { t -> t.zipWithNext { x, y -> x.dupa.add(y); y.inainte.add(x) } }
        }

        // Ordonăm coloanele după vecini, ca liniile să se încrucișeze cât mai puțin
        val coloane = List(n) { c -> elemente.filter { it.coloana == c }.toMutableList() }
        fun stivuieste(col: List<Element>) { var y = 0f; col.forEach { it.y = y; y += it.inaltime + 6f } }
        coloane.forEach { stivuieste(it) }
        fun media(v: List<Element>, e: Element) = if (v.isEmpty()) e.centru.toDouble() else v.map { it.centru }.average()
        repeat(8) { pas ->
            val ordine = if (pas % 2 == 0) coloane else coloane.reversed()
            ordine.forEach { col -> col.sortBy { e -> media(if (pas % 2 == 0) e.inainte else e.dupa, e) }; stivuieste(col) }
        }
        val inaltime = coloane.maxOf { col -> col.sumOf { it.inaltime.toDouble() } + (col.size - 1).coerceAtLeast(0) * 6.0 }.toFloat()

        // Coloana cea mai plină rămâne fixă; celelalte se aliniază cu piesele de care sunt legate
        val plina = coloane.indices.maxByOrNull { c -> coloane[c].sumOf { it.inaltime.toDouble() } + coloane[c].size * 6.0 } ?: 0
        fun aliniaza(col: List<Element>, vecini: (Element) -> List<Element>) {
            var limita = 0f
            col.forEach { e -> e.y = max(limita, media(vecini(e), e).toFloat() - e.inaltime / 2f); limita = e.y + e.inaltime + 6f }
            var josMax = inaltime
            col.asReversed().forEach { e -> e.y = min(e.y, josMax - e.inaltime); josMax = e.y - 6f }
        }
        (plina + 1 until n).forEach { c -> aliniaza(coloane[c]) { it.inainte } }
        (plina - 1 downTo 0).forEach { c -> aliniaza(coloane[c]) { it.dupa } }
        return Asezare(elemente, latime, spatiuReal, inaltime, trasee)
    }

    /** Punctul în care o legătură atinge caseta: legăturile multiple se împart pe înălțimea ei. */
    private fun port(e: Element, vecin: Element, vecini: List<Element>): Float {
        if (e.nod == null || vecini.size < 2) return e.centru
        val loc = vecini.sortedBy { it.centru }.indexOf(vecin)
        return e.y + e.inaltime * (loc + 1f) / (vecini.size + 1f)
    }

    private fun deseneazaLegaturi(a: Asezare) {
        a.trasee.forEach { traseu ->
            val culoare = culoareColoana(traseu.first().nod!!.coloana)
            val linie = contur(culoare, 1.2f)
            traseu.zipWithNext { din, spre ->
                val x1 = a.x(din.coloana) + a.latime
                val x2 = a.x(spre.coloana)
                val y1 = port(din, spre, din.dupa)
                val y2 = port(spre, din, spre.inainte)
                val mijloc = (x1 + x2) / 2f
                val sfarsit = if (spre.nod != null) x2 - 4f else x2
                canvas.drawPath(Path().apply { moveTo(x1, y1); cubicTo(mijloc, y1, mijloc, y2, sfarsit, y2) }, linie)
                if (spre.nod == null) canvas.drawLine(x2, y2, x2 + a.latime, y2, linie)
                else canvas.drawPath(Path().apply { moveTo(x2, y2); lineTo(x2 - 6f, y2 - 3f); lineTo(x2 - 6f, y2 + 3f); close() }, umplere(culoare))
            }
        }
    }

    private fun deseneazaCaseta(nod: NodFlux, x: Float, e: Element, latime: Float) {
        val culoare = culoareColoana(nod.coloana)
        val final = nod.coloana == COLOANA_PRODUS_FINIT
        canvas.drawRoundRect(x, e.y, x + latime, e.y + e.inaltime, 4f, 4f, umplere(if (final) deschisa(culoare, 0.75f) else Color.WHITE))
        canvas.drawRoundRect(x, e.y, x + latime, e.y + e.inaltime, 4f, 4f, contur(culoare, if (final) 1.8f else 0.9f))
        val randuri = peRanduri(nod.denumire, pTitluCaseta, latimeTitlu(nod, latime), 2)
        val faze = if (nod.faze.isEmpty()) emptyList() else peRanduri(textFaze(nod), pFazeCaseta, latime - 14f, 2)
        var y = e.y + (e.inaltime - randuri.size * 10.5f - faze.size * 9f) / 2f
        randuri.forEach { canvas.drawText(it, x + 7f, y + 8.5f, pTitluCaseta); y += 10.5f }
        faze.forEach { canvas.drawText(it, x + 7f, y + 7f, pFazeCaseta); y += 9f }
        if (nod.bucati > 1) canvas.drawText("×${nod.bucati}", x + latime - 6f, e.centru + 3f, vopsea(9f, culoare, true, Paint.Align.RIGHT))
    }

    // ---------------- PAGINILE URMĂTOARE: REȚETA ----------------
    private class Coloana(val titlu: String, val latime: Float)

    private fun deseneazaTabel() {
        val margine = 24f
        val coloane = listOfNotNull(
            Coloana("Nr.", 22f),
            Coloana("Piesă / cod", if (lot > 0) 122f else 150f),
            Coloana("Buc/prod.", 41f),
            if (lot > 0) Coloana("Total lot", 40f) else null,
            Coloana("Faze de lucru", 72f),
            Coloana("Merge la", 104f)
        ).let { c -> c + Coloana("Consumabile / normă", 547f - c.sumOf { it.latime.toDouble() }.toFloat()) }
        val dreapta = margine + 547f
        val pCelula = vopsea(8f)
        val pBold = vopsea(8.5f, bold = true)
        val pCod = vopsea(6.5f, Color.GRAY)
        val pLinie = contur(Color.rgb(222, 226, 230), 0.6f)
        var y = 0f

        fun incepe() {
            paginaNoua(595, 842)
            canvas.drawText("REȚETĂ BOM  •  ${numeModel.uppercase()}", margine, 34f, vopsea(13f, Color.rgb(13, 71, 161), true))
            canvas.drawText("Cod: $idModel", dreapta, 34f, vopsea(8f, Color.GRAY, aliniere = Paint.Align.RIGHT))
            y = 48f
        }
        fun capTabel(coloana: String, continuare: Boolean) {
            val culoare = culoareColoana(coloana)
            val (titlu, subtitlu) = titluColoana(coloana)
            canvas.drawRect(margine, y, dreapta, y + 17f, umplere(culoare))
            canvas.drawText("$titlu — $subtitlu" + if (continuare) " (continuare)" else "", margine + 6f, y + 12f, vopsea(9.5f, Color.WHITE, true))
            y += 17f
            canvas.drawRect(margine, y, dreapta, y + 13f, umplere(deschisa(culoare, 0.85f)))
            var x = margine
            coloane.forEach { canvas.drawText(it.titlu, x + 4f, y + 9.5f, vopsea(7.5f, Color.DKGRAY, true)); x += it.latime }
            y += 13f
        }

        incepe()
        flux.coloane.filter { it != COLOANA_PRODUS_FINIT }.forEach { atelier ->
            if (y + 75f > 805f) { inchidePagina(); incepe() }
            capTabel(atelier, false)
            flux.noduri.filter { it.coloana == atelier }.forEachIndexed { i, nod ->
                val comp = reteta[nod.id]
                val tinte = flux.legaturi.filter { it.deLa == nod.id }.map { l ->
                    flux.noduri[l.la].let { t -> if (t.coloana == COLOANA_PRODUS_FINIT) "Ambalare / produs finit" else "${t.denumire} (AT${t.coloana.takeLast(1)})" }
                }
                val consumabile = (comp["consumabileList"] as? List<*>)?.mapNotNull { it as? Map<*, *> }?.map {
                    "${it["numeConsumabil"]}: ${formateazaNumarFaraNotatieStiintifica(it["normaPerBuc"])} ${it["unitate"] ?: ""}/buc"
                } ?: emptyList()
                val norma = (comp["normaConsum"] as? Number)?.toDouble() ?: 0.0
                val texte = listOfNotNull(
                    listOf("${i + 1}"),
                    listOf(nod.denumire),
                    listOf("${nod.bucati}"),
                    if (lot > 0) listOf("${nod.bucati.toLong() * lot}") else null,
                    nod.faze.mapIndexed { k, f -> if (nod.faze.size > 1) "${k + 1}. $f" else f }.ifEmpty { listOf("–") },
                    tinte.ifEmpty { listOf("! Fără legătură") },
                    (consumabile + if (norma > 0.0) listOf("Normă: ${formateazaNumarFaraNotatieStiintifica(norma)} mp") else emptyList()).ifEmpty { listOf("–") }
                )
                val celule = texte.mapIndexed { k, linii -> linii.flatMap { peRanduri(it, if (k == 1) pBold else pCelula, coloane[k].latime - 8f) } }
                val randuriCod = peRanduri(nod.cod, pCod, coloane[1].latime - 8f)
                val inaltime = max(celule.maxOf { it.size } * 10f, celule[1].size * 10f + randuriCod.size * 8f) + 7f

                if (y + inaltime > 805f) { inchidePagina(); incepe(); capTabel(atelier, true) }
                if (i % 2 == 1) canvas.drawRect(margine, y, dreapta, y + inaltime, umplere(Color.rgb(248, 249, 250)))
                var x = margine
                celule.forEachIndexed { k, linii ->
                    linii.forEachIndexed { r, linie ->
                        val vopsire = when {
                            k == 1 -> pBold
                            linie.startsWith("! ") -> vopsea(8f, Color.rgb(198, 40, 40), true)
                            else -> pCelula
                        }
                        canvas.drawText(linie, x + 4f, y + 11f + r * 10f, vopsire)
                    }
                    if (k == 1) randuriCod.forEachIndexed { r, linie -> canvas.drawText(linie, x + 4f, y + 10f + linii.size * 10f + r * 8f, pCod) }
                    x += coloane[k].latime
                }
                y += inaltime
                canvas.drawLine(margine, y, dreapta, y, pLinie)
            }
            y += 14f
        }

        if (flux.avertismente.isNotEmpty()) {
            val rosu = Color.rgb(198, 40, 40)
            if (y + 45f > 805f) { inchidePagina(); incepe() }
            canvas.drawText("DE VERIFICAT ÎN NOMENCLATOR", margine, y + 12f, vopsea(10f, rosu, true))
            y += 20f
            flux.avertismente.forEach { text ->
                val linii = peRanduri("•  $text", pCelula, 540f)
                if (y + linii.size * 11f > 805f) { inchidePagina(); incepe() }
                linii.forEach { canvas.drawText(it, margine, y + 9f, pCelula); y += 11f }
            }
        }
        inchidePagina()
    }
}
