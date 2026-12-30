package com.example.sistem_gestiune_fabrica.screens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.util.Date

/** Un reper de numărat; [produse] sunt scaunele din care face parte. */
data class RandFormular(val denumire: String, val produse: String, val stoc: Int)

/** Reperele unui scaun sau, la sfârșit, cele folosite la mai multe scaune. */
data class GrupaFormular(val titlu: String, val comune: Boolean, val randuri: List<RandFormular>)

data class FormularAtelier(val atelier: String, val grupe: List<GrupaFormular>)

/**
 * Câte un formular pentru fiecare atelier, cu reperele grupate pe scaune. Un reper folosit la mai multe
 * scaune apare o singură dată, la reperele comune, ca să nu fie numărat de două ori.
 * Codul reperului se adaugă doar când două repere ar arăta la fel.
 */
fun formulareInventariere(stocuri: List<StocInventariere>): List<FormularAtelier> =
    stocuri.groupBy { it.atelier }.toSortedMap().map { (atelier, aleAtelierului) ->
        val repere = aleAtelierului.groupBy { it.reperId.ifEmpty { it.denumirePiesa } }.map { (id, lista) ->
            val produse = lista.map { numeProdusScurt(it.modelNume.trim()).uppercase() }.filter { it.isNotEmpty() }.distinct().sorted()
            val rand = RandFormular(
                denumire = lista.map { it.denumirePiesa.trim() }.firstOrNull { it.isNotEmpty() } ?: id,
                produse = produse.joinToString(", "),
                stoc = lista.first().stocCurent
            )
            Triple(id, produse, rand)
        }
        val aparitii = repere.groupingBy { (_, _, r) -> r.denumire.lowercase() to r.produse }.eachCount()
        val grupe = repere.groupBy({ (_, produse, _) -> if (produse.size > 1) null else produse.firstOrNull() ?: "FĂRĂ PRODUS" }) { (id, _, r) ->
            if (aparitii.getValue(r.denumire.lowercase() to r.produse) > 1) r.copy(denumire = "${r.denumire} ($id)") else r
        }.map { (scaun, randuri) ->
            GrupaFormular(scaun ?: "REPERE COMUNE (folosite la mai multe scaune)", scaun == null, randuri.sortedWith(compareBy({ it.denumire.lowercase() }, { it.produse })))
        }
        FormularAtelier(atelier, grupe.sortedWith(compareBy({ it.comune }, { it.titlu })))
    }

private const val STANGA = 24f
private const val DREAPTA = 818f
private const val JOS = 562f
private const val INCEPUT_TABEL = 94f
private const val INALTIME_ANTET = 24f

// A4 pe lat. Marginile coloanelor, în ordinea din COLOANE
private val MARGINI = listOf(STANGA, 48f, 212f, 266f, 446f, 506f, 686f, 746f, DREAPTA)
private val COLOANE = listOf("Nr.", "Denumirea comercială", "Stoc actual", "Zona A (paleți)", "Total A", "Zona B (paleți)", "Total B", "Total general")

// Fiecare zonă are 10 căsuțe, câte una pentru fiecare palet: 2 rânduri a câte 5
private val COLOANE_ZONE = listOf(3, 5)
private const val PALETI_PE_RAND = 5
private const val INALTIME_RAND = 44f
private const val INALTIME_TITLU = 18f

private sealed class ElementFormular(val inaltime: Float)
private class TitluGrupa(val text: String) : ElementFormular(INALTIME_TITLU)
private class RandDesenat(val numar: Int, val denumire: List<String>, val produse: List<String>, val stoc: Int) :
    ElementFormular(maxOf(INALTIME_RAND, denumire.size * 11f + produse.size * 9f + 7f))

private class PaginaFormular(val atelier: String, val continuare: Boolean, val elemente: List<ElementFormular>)

private fun imparteInPagini(formular: FormularAtelier): List<PaginaFormular> {
    val latime = MARGINI[2] - MARGINI[1] - 10f
    val pagini = mutableListOf(mutableListOf<ElementFormular>())
    var y = INCEPUT_TABEL + INALTIME_ANTET
    var numar = 0
    fun adauga(element: ElementFormular) { pagini.last().add(element); y += element.inaltime }

    formular.grupe.forEach { grupa ->
        grupa.randuri.forEachIndexed { i, r ->
            // Scaunele se scriu sub denumire doar la reperele comune; la celelalte sunt în titlul grupei
            val produse = if (grupa.comune) peRanduri(r.produse, vopsea(7.5f), latime, 3) else emptyList()
            val rand = RandDesenat(++numar, peRanduri(r.denumire, vopsea(9.5f, bold = true), latime), produse, r.stoc)
            // Titlul nu rămâne singur la sfârșitul paginii și se repetă pe pagina următoare
            val necesar = rand.inaltime + if (i == 0) INALTIME_TITLU else 0f
            val paginaNoua = y + necesar > JOS && pagini.last().isNotEmpty()
            if (paginaNoua) {
                pagini.add(mutableListOf())
                y = INCEPUT_TABEL + INALTIME_ANTET
            }
            if (i == 0) adauga(TitluGrupa(grupa.titlu)) else if (paginaNoua) adauga(TitluGrupa("${grupa.titlu} (continuare)"))
            adauga(rand)
        }
    }
    return pagini.mapIndexed { i, elemente -> PaginaFormular(formular.atelier, i > 0, elemente) }
}

/** Fiecare atelier începe pe pagină nouă, ca foile să poată fi împărțite separat. */
internal fun deseneazaFormulare(document: PdfDocument, formulare: List<FormularAtelier>) {
    val generat = formatData.format(Date())
    val pagini = formulare.flatMap { imparteInPagini(it) }
    pagini.forEachIndexed { i, p ->
        val pagina = document.startPage(PdfDocument.PageInfo.Builder(842, 595, i + 1).create())
        deseneazaPagina(pagina.canvas, p, generat, "Pagina ${i + 1} din ${pagini.size}")
        document.finishPage(pagina)
    }
}

private fun deseneazaPagina(canvas: Canvas, pagina: PaginaFormular, generat: String, textPagina: String) {
    val linie = umplere(Color.rgb(120, 130, 140))
    val liniePalet = umplere(Color.rgb(200, 206, 212))
    canvas.drawText("FORMULAR DE INVENTARIERE", STANGA, 38f, vopsea(16f, Color.rgb(0, 105, 92), true))
    canvas.drawText("Stoc la: $generat", DREAPTA, 38f, vopsea(8.5f, Color.DKGRAY, aliniere = Paint.Align.RIGHT))
    canvas.drawText(numeSector(pagina.atelier) + if (pagina.continuare) " (continuare)" else "", STANGA, 57f, vopsea(13f, Color.BLACK, true))

    fun deCompletat(text: String, x: Float, pana: Float) {
        val scris = vopsea(9f, Color.BLACK)
        canvas.drawText(text, x, 80f, scris)
        canvas.drawRect(x + scris.measureText(text) + 4f, 81f, pana, 81.6f, linie)
    }
    deCompletat("Inventariat de:", STANGA, 360f)
    deCompletat("Data:", 376f, 540f)
    deCompletat("Semnătura:", 556f, DREAPTA)

    canvas.drawRect(STANGA, INCEPUT_TABEL, DREAPTA, INCEPUT_TABEL + INALTIME_ANTET, umplere(Color.rgb(224, 242, 241)))
    canvas.drawRect(STANGA, INCEPUT_TABEL, DREAPTA, INCEPUT_TABEL + 0.7f, linie)
    COLOANE.forEachIndexed { k, nume ->
        val centrat = k >= 2
        val x = if (centrat) (MARGINI[k] + MARGINI[k + 1]) / 2f else MARGINI[k] + 5f
        canvas.drawText(nume, x, INCEPUT_TABEL + 15.5f, vopsea(9f, Color.BLACK, true, if (centrat) Paint.Align.CENTER else Paint.Align.LEFT))
    }

    // Liniile verticale se întrerup la titlurile grupelor
    fun verticale(deLa: Float, panaLa: Float) = MARGINI.forEach { x -> canvas.drawRect(x - 0.35f, deLa, x + 0.35f, panaLa, linie) }

    var y = INCEPUT_TABEL + INALTIME_ANTET
    canvas.drawRect(STANGA, y - 0.7f, DREAPTA, y, linie)
    verticale(INCEPUT_TABEL, y)
    pagina.elemente.forEach { r ->
        if (r is TitluGrupa) {
            canvas.drawRect(STANGA, y, DREAPTA, y + r.inaltime, umplere(Color.rgb(255, 243, 224)))
            val scris = vopsea(10f, Color.BLACK, true)
            canvas.drawText(peRanduri(r.text, scris, DREAPTA - STANGA - 12f, 1).firstOrNull().orEmpty(), STANGA + 5f, y + 12.5f, scris)
            y += r.inaltime
            canvas.drawRect(STANGA, y - 0.7f, DREAPTA, y, linie)
            listOf(STANGA, DREAPTA).forEach { x -> canvas.drawRect(x - 0.35f, y - r.inaltime, x + 0.35f, y, linie) }
            return@forEach
        }
        r as RandDesenat
        val mijloc = y + r.inaltime / 2f + 3.5f
        canvas.drawText("${r.numar}", MARGINI[0] + 5f, mijloc, vopsea(9f, Color.DKGRAY))
        var yText = y + (r.inaltime - r.denumire.size * 11f - r.produse.size * 9f) / 2f + 8.5f
        r.denumire.forEach { canvas.drawText(it, MARGINI[1] + 5f, yText, vopsea(9.5f, Color.BLACK, true)); yText += 11f }
        yText -= 1f
        r.produse.forEach { canvas.drawText(it, MARGINI[1] + 5f, yText, vopsea(7.5f, Color.DKGRAY)); yText += 9f }
        canvas.drawText("${r.stoc}", (MARGINI[2] + MARGINI[3]) / 2f, mijloc, vopsea(10.5f, if (r.stoc < 0) ROSU_PDF else Color.BLACK, true, Paint.Align.CENTER))
        COLOANE_ZONE.forEach { k ->
            val latimePalet = (MARGINI[k + 1] - MARGINI[k]) / PALETI_PE_RAND
            (1 until PALETI_PE_RAND).forEach { p ->
                val x = MARGINI[k] + p * latimePalet
                canvas.drawRect(x - 0.25f, y, x + 0.25f, y + r.inaltime, liniePalet)
            }
            canvas.drawRect(MARGINI[k], y + r.inaltime / 2f - 0.25f, MARGINI[k + 1], y + r.inaltime / 2f + 0.25f, liniePalet)
        }
        verticale(y, y + r.inaltime)
        y += r.inaltime
        canvas.drawRect(STANGA, y - 0.7f, DREAPTA, y, linie)
    }

    canvas.drawText("Sistem Gestiune Fabrică  •  Formular inventariere  •  Cantități în bucăți", STANGA, 580f, vopsea(7.5f, Color.GRAY))
    canvas.drawText(textPagina, DREAPTA, 580f, vopsea(7.5f, Color.GRAY, aliniere = Paint.Align.RIGHT))
}

internal fun exportaFormularInventariere(context: Context, formulare: List<FormularAtelier>, doarVizualizare: Boolean) {
    val unic = formulare.singleOrNull()?.atelier
    exportaPdf(
        context,
        "Formular inventariere – ${unic?.let { numeSector(it) } ?: "toate atelierele"}",
        "Formular_Inventariere_${unic ?: "Toate_Atelierele"}",
        doarVizualizare
    ) { iesire ->
        val document = PdfDocument()
        try {
            deseneazaFormulare(document, formulare)
            document.writeTo(iesire)
        } finally {
            document.close()
        }
    }
}
