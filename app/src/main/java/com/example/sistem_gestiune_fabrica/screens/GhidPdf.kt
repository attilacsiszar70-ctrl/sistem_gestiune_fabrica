package com.example.sistem_gestiune_fabrica.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.util.Date

fun exportaGhidPdf(context: Context, utilizator: String, sectiuni: List<SectiuneGhid>, doarVizualizare: Boolean) =
    exportaPdf(context, "Instrucțiuni utilizare", "Instructiuni_Utilizare", doarVizualizare) { scrieGhidPdf(utilizator, sectiuni, it) }

private fun scrieGhidPdf(utilizator: String, sectiuni: List<SectiuneGhid>, iesire: OutputStream) {
    // Prima trecere numără paginile, pentru "Pagina x din y"
    val ciorna = PdfDocument()
    val total = deseneazaGhid(ciorna, utilizator, sectiuni, 0)
    ciorna.close()
    val document = PdfDocument()
    try {
        deseneazaGhid(document, utilizator, sectiuni, total)
        document.writeTo(iesire)
    } finally {
        document.close()
    }
}

private fun deseneazaGhid(document: PdfDocument, utilizator: String, sectiuni: List<SectiuneGhid>, totalPagini: Int): Int {
    val stanga = 36f
    val dreapta = 559f
    val jos = 800f
    val generat = formatData.format(Date())
    val vopsireText = vopsea(10f)
    val vopsireExemplu = vopsea(9.5f, Color.rgb(69, 90, 100))
    var nrPagina = 0
    lateinit var pagina: PdfDocument.Page
    lateinit var canvas: Canvas
    var y = 0f

    fun inchide() {
        canvas.drawText("Sistem Gestiune Fabrică  •  Instrucțiuni utilizare  •  $generat", stanga, 826f, vopsea(7.5f, Color.GRAY))
        canvas.drawText("Pagina $nrPagina din $totalPagini", dreapta, 826f, vopsea(7.5f, Color.GRAY, aliniere = Paint.Align.RIGHT))
        document.finishPage(pagina)
    }
    fun incepe() {
        nrPagina++
        pagina = document.startPage(PdfDocument.PageInfo.Builder(595, 842, nrPagina).create())
        canvas = pagina.canvas
        y = 40f
        if (nrPagina == 1) {
            canvas.drawText("INSTRUCȚIUNI UTILIZARE", stanga, y + 6f, vopsea(18f, Color.rgb(13, 71, 161), true))
            canvas.drawText("Pentru: $utilizator", stanga, y + 24f, vopsea(10f, Color.DKGRAY))
            y += 44f
        }
    }
    fun asiguraLoc(inaltime: Float) { if (y + inaltime > jos) { inchide(); incepe() } }

    incepe()
    sectiuni.forEachIndexed { nr, sectiune ->
        val pasi = sectiune.pasi.map { peRanduri(it, vopsireText, dreapta - stanga - 24f) }
        val exemplu = peRanduri(sectiune.exemplu, vopsireExemplu, dreapta - stanga - 20f)
        val inaltimeExemplu = exemplu.size * 13f + 24f
        // Secțiunea rămâne întreagă pe pagină; una mai lungă decât pagina se rupe între pași
        asiguraLoc((26f + pasi.sumOf { it.size } * 13f + pasi.size * 3f + inaltimeExemplu).coerceAtMost(jos - 40f))

        canvas.drawRect(stanga, y, dreapta, y + 20f, umplere(Color.rgb(0, 105, 92)))
        canvas.drawText("${nr + 1}. ${sectiune.titlu}", stanga + 8f, y + 14f, vopsea(11f, Color.WHITE, true))
        y += 26f
        pasi.forEachIndexed { i, linii ->
            asiguraLoc(linii.size * 13f + 3f)
            canvas.drawText("${i + 1}.", stanga + 4f, y + 10f, vopsea(10f, Color.rgb(0, 105, 92), true))
            linii.forEach { linie -> canvas.drawText(linie, stanga + 22f, y + 10f, vopsireText); y += 13f }
            y += 3f
        }
        asiguraLoc(inaltimeExemplu)
        canvas.drawRect(stanga, y, dreapta, y + inaltimeExemplu, umplere(Color.rgb(232, 245, 233)))
        canvas.drawText("Exemplu", stanga + 10f, y + 13f, vopsea(9.5f, Color.rgb(46, 125, 50), true))
        exemplu.forEachIndexed { r, linie -> canvas.drawText(linie, stanga + 10f, y + 26f + r * 13f, vopsireExemplu) }
        y += inaltimeExemplu + 16f
    }
    inchide()
    return nrPagina
}
