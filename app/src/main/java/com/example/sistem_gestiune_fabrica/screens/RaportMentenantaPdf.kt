package com.example.sistem_gestiune_fabrica.screens

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** O mentenanță efectuată (resetarea contorului unui utilaj). */
data class EvenimentMentenanta(
    val utilajId: String,
    val utilajNume: String,
    val timestamp: Long,
    val oreLaResetare: Float,
    val efectuatDe: String, // gol = resetare făcută înainte să se salveze numele
    val functie: String = "",
    val resetAnterior: Long = 0L,
    val bifate: List<String> = emptyList(),
    val nebifate: List<String> = emptyList()
)

fun numeUtilajComplet(utilaj: UtilajModel): String = listOf(utilaj.cod, utilaj.nume).filter { it.isNotBlank() }.distinct().joinToString(" – ")

/**
 * Istoricul complet, cele mai noi primele. Resetările făcute înainte de existența istoricului
 * sunt recuperate din data păstrată pe utilaj, fără numele persoanei.
 */
fun istoricMentenantaComplet(
    utilaje: List<UtilajModel>,
    salvate: List<EvenimentMentenanta>,
    oreIntre: (UtilajModel, Long) -> Float
): List<EvenimentMentenanta> {
    val nesalvate = utilaje.flatMap { utilaj ->
        val aleUtilajului = salvate.filter { it.utilajId == utilaj.id }
        (aleUtilajului.map { it.resetAnterior } + utilaj.mentenantaResetTimestamp)
            .filter { ts -> ts > 0L && aleUtilajului.none { it.timestamp == ts } }
            .distinct()
            .map { ts -> EvenimentMentenanta(utilaj.id, numeUtilajComplet(utilaj), ts, oreIntre(utilaj, ts), "") }
    }
    return (salvate + nesalvate).sortedByDescending { it.timestamp }
}

internal fun ore(valoare: Float) = String.format(Locale.getDefault(), "%.1f h", valoare)

internal val formatData get() = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("Europe/Bucharest") }

private fun textChecklist(e: EvenimentMentenanta): String =
    (e.bifate.map { "✓ $it" } + e.nebifate.map { "✗ $it – nebifat" }).joinToString("\n").ifEmpty { "–" }

private fun persoana(e: EvenimentMentenanta) = persoana(e.efectuatDe, e.functie)

internal fun persoana(nume: String, functie: String) = when {
    nume.isBlank() -> "Nume neînregistrat"
    functie.isBlank() -> nume
    else -> "$nume ($functie)"
}

/** Un tabel din raport; fiecare celulă are textul și culoarea ei, iar lățimile adunate fac 547. */
internal class TabelPdf(
    val titlu: String,
    val coloane: List<Pair<String, Float>>,
    val randuri: List<List<Pair<String, Int>>>,
    val textGol: String
)

internal fun scrieRaportPdf(titlu: String, subsol: String, tabele: List<TabelPdf>, iesire: OutputStream) {
    // Prima trecere numără paginile, pentru "Pagina x din y"
    val ciorna = PdfDocument()
    val total = deseneaza(ciorna, titlu, subsol, tabele, 0)
    ciorna.close()
    val document = PdfDocument()
    try {
        deseneaza(document, titlu, subsol, tabele, total)
        document.writeTo(iesire)
    } finally {
        document.close()
    }
}

private fun deseneaza(document: PdfDocument, titluRaport: String, subsol: String, tabele: List<TabelPdf>, totalPagini: Int): Int {
    val stanga = 24f
    val dreapta = 571f
    val jos = 805f
    val albastru = Color.rgb(13, 71, 161)
    val generat = formatData.format(Date())
    var nrPagina = 0
    lateinit var pagina: PdfDocument.Page
    lateinit var canvas: Canvas
    var y = 0f

    fun inchide() {
        canvas.drawText("Sistem Gestiune Fabrică  •  $subsol  •  $generat", stanga, 828f, vopsea(7.5f, Color.GRAY))
        canvas.drawText("Pagina $nrPagina din $totalPagini", dreapta, 828f, vopsea(7.5f, Color.GRAY, aliniere = android.graphics.Paint.Align.RIGHT))
        document.finishPage(pagina)
    }
    fun incepe() {
        nrPagina++
        pagina = document.startPage(PdfDocument.PageInfo.Builder(595, 842, nrPagina).create())
        canvas = pagina.canvas
        canvas.drawText(titluRaport, stanga, 38f, vopsea(16f, albastru, true))
        canvas.drawText("Generat: $generat", dreapta, 38f, vopsea(8.5f, Color.GRAY, aliniere = android.graphics.Paint.Align.RIGHT))
        y = 58f
    }

    fun tabel(titlu: String, coloane: List<Pair<String, Float>>, randuri: List<List<Pair<String, Int>>>, textGol: String) {
        fun antet(continuare: Boolean) {
            canvas.drawRect(stanga, y, dreapta, y + 18f, umplere(Color.rgb(0, 105, 92)))
            canvas.drawText(titlu + if (continuare) " (continuare)" else "", stanga + 6f, y + 12.5f, vopsea(10f, Color.WHITE, true))
            y += 18f
            canvas.drawRect(stanga, y, dreapta, y + 15f, umplere(Color.rgb(224, 242, 241)))
            var x = stanga
            coloane.forEach { (nume, latime) -> canvas.drawText(nume, x + 5f, y + 10.5f, vopsea(8f, Color.DKGRAY, true)); x += latime }
            y += 15f
        }
        if (y + 60f > jos) { inchide(); incepe() }
        antet(false)
        if (randuri.isEmpty()) {
            canvas.drawText(textGol, stanga + 5f, y + 14f, vopsea(9f, Color.GRAY))
            y += 22f
        }
        randuri.forEachIndexed { i, rand ->
            val celule = rand.mapIndexed { k, (text, culoare) ->
                val vopsire = vopsea(9f, culoare, bold = k == 0 || culoare != Color.BLACK)
                text.split("\n").flatMap { peRanduri(it, vopsire, coloane[k].second - 10f) } to vopsire
            }
            val inaltime = celule.maxOf { it.first.size } * 11f + 8f
            if (y + inaltime > jos) { inchide(); incepe(); antet(true) }
            if (i % 2 == 1) canvas.drawRect(stanga, y, dreapta, y + inaltime, umplere(Color.rgb(248, 249, 250)))
            var x = stanga
            celule.forEachIndexed { k, (linii, vopsire) ->
                linii.forEachIndexed { r, linie -> canvas.drawText(linie, x + 5f, y + 12.5f + r * 11f, vopsire) }
                x += coloane[k].second
            }
            y += inaltime
            canvas.drawRect(stanga, y - 0.5f, dreapta, y, umplere(Color.rgb(222, 226, 230)))
        }
        y += 20f
    }

    incepe()
    tabele.forEach { tabel(it.titlu, it.coloane, it.randuri, it.textGol) }
    inchide()
    return nrPagina
}

internal val ROSU_PDF get() = Color.rgb(198, 40, 40)
internal val VERDE_PDF get() = Color.rgb(46, 125, 50)
internal val PORTOCALIU_PDF get() = Color.rgb(230, 81, 0)

internal fun descrierePdf(utilaj: UtilajModel) = utilaj.descriere.ifBlank { "–" } to Color.BLACK

internal fun tabeleMentenanta(utilaje: List<UtilajModel>, oreCurente: Map<String, Float>, istoric: List<EvenimentMentenanta>): List<TabelPdf> =
    listOf(
        TabelPdf(
            "SITUAȚIA ACTUALĂ",
            listOf("Utilaj" to 100f, "Descriere" to 137f, "Ore de la ultima" to 75f, "Interval" to 50f, "Stare" to 75f, "Ultima mentenanță" to 110f),
            utilaje.sortedBy { numeUtilajComplet(it).lowercase() }.map { utilaj ->
                val oreUtilaj = oreCurente[utilaj.id] ?: 0f
                val interval = utilaj.mentenantaIntervalOre
                val stare = when {
                    interval <= 0f -> "Fără interval" to Color.BLACK
                    oreUtilaj >= interval -> "SCADENTĂ" to ROSU_PDF
                    oreUtilaj >= interval * 0.8f -> "În curând" to PORTOCALIU_PDF
                    else -> "În termen" to VERDE_PDF
                }
                val ultima = istoric.firstOrNull { it.utilajId == utilaj.id }
                listOf(
                    numeUtilajComplet(utilaj) to Color.BLACK,
                    descrierePdf(utilaj),
                    ore(oreUtilaj) to Color.BLACK,
                    (if (interval > 0f) "${interval.toInt()} h" else "–") to Color.BLACK,
                    stare,
                    (ultima?.let { "${formatData.format(Date(it.timestamp))}, ${persoana(it)}" } ?: "Nicio mentenanță înregistrată") to Color.BLACK
                )
            },
            "Nu există utilaje pe hartă."
        ),
        TabelPdf(
            "ISTORIC MENTENANȚE (${istoric.size})",
            listOf("Data și ora" to 92f, "Utilaj" to 90f, "Ore lucrate" to 62f, "Efectuată de" to 113f, "Checklist" to 190f),
            istoric.map { e ->
                listOf(
                    formatData.format(Date(e.timestamp)) to Color.BLACK,
                    e.utilajNume to Color.BLACK,
                    ore(e.oreLaResetare) to Color.BLACK,
                    persoana(e) to Color.BLACK,
                    textChecklist(e) to Color.BLACK
                )
            },
            "Nicio mentenanță înregistrată."
        )
    )

fun exportaRaportMentenanta(context: Context, utilaje: List<UtilajModel>, oreCurente: Map<String, Float>, istoric: List<EvenimentMentenanta>, doarVizualizare: Boolean) =
    exportaRaportPdf(context, "RAPORT MENTENANȚĂ UTILAJE", "Raport mentenanță", "Raport_Mentenanta", tabeleMentenanta(utilaje, oreCurente, istoric), doarVizualizare)

internal fun exportaRaportPdf(context: Context, titlu: String, nume: String, numeFisier: String, tabele: List<TabelPdf>, doarVizualizare: Boolean) =
    exportaPdf(context, nume, numeFisier, doarVizualizare) { scrieRaportPdf(titlu, nume, tabele, it) }

/** Scrie PDF-ul și îl deschide direct sau arată lista de aplicații pentru trimitere. */
internal fun exportaPdf(context: Context, nume: String, numeFisier: String, doarVizualizare: Boolean, scrie: (OutputStream) -> Unit) {
    val dosar = File(context.cacheDir, "rapoarte_mentenanta").apply { mkdirs() }
    val fisier = File(dosar, "${numeFisier}_${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())}.pdf")
    FileOutputStream(fisier).use { scrie(it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fisier)
    if (doarVizualizare) {
        val vizualizare = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // Fără aplicație de PDF pe telefon se deschide mai jos lista de trimitere
        if (runCatching { context.startActivity(vizualizare) }.isSuccess) return
    }
    val trimite = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, nume)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(trimite, "Deschide / Exportă: $nume"))
}
