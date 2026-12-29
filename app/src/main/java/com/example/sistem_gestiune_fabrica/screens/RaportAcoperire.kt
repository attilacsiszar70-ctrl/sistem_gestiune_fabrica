package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** Orele disponibile și cele lucrate într-o parte a perioadei (o zi sau o săptămână). */
data class OreAcoperire(val disponibile: Float, val lucrate: Float) {
    /** null când utilajul nu avea ore disponibile, de exemplu în weekend. */
    val procent: Float? get() = if (disponibile > 0f) lucrate / disponibile * 100f else null
}

/** Acoperirea unui utilaj: totalul, împărțirea pe [intervaleAcoperire] și piesele raportate care nu au timp ciclu. */
class AcoperireUtilaj(val utilaj: UtilajModel, val total: OreAcoperire, val parti: List<OreAcoperire>, val faraTimp: List<String>)

/** Zilele săptămânii sau săptămânile lunii, tăiate la marginile lunii. */
fun intervaleAcoperire(perioada: PerioadaFisa, interval: LongRange): List<LongRange> =
    imparteInterval(interval, if (perioada == PerioadaFisa.LUNA) PerioadaFisa.SAPTAMANA else PerioadaFisa.ZI)

/** Zilele începute până [acum] în care se lucrează, după calendarul de activitate. */
fun zileLucratoare(interval: LongRange, acum: Long, calendar: Map<String, Int> = emptyMap()): Int =
    programZile(calendar, interval, acum).count { it != 0 }

/**
 * Secundele pe bucată ale unei raportări pe acest utilaj: după codul piesei sau, dacă piesa nu e în rețetă ori nu are timp,
 * după faza raportată (așa se numără semifabricatele comune). 0 = lucrată aici, dar fără timp ciclu; null = nu ține de utilaj.
 */
internal fun secundeRaportare(utilaj: UtilajModel, durate: Map<String, Double>, raport: Map<*, *>): Double? {
    val id = raport["articolId"]?.toString() ?: ""
    val inAtelier = utilaj.atelier.isEmpty() || id in utilaj.pieseAltAtelier || (raport["atelier"]?.toString() ?: "").equals(utilaj.atelier, ignoreCase = true)
    if (!inAtelier) return null
    val dupaCod = durate[id]
    if (dupaCod != null && dupaCod > 0.0) return dupaCod
    val faza = raport["numeFaza"]?.toString() ?: ""
    val faze = utilaj.fazeAsociate.filter { it.isNotBlank() && faza.contains(it, ignoreCase = true) }
    if (faze.isEmpty()) return dupaCod
    return faze.firstNotNullOfOrNull { fz -> utilaj.durateOperareSecunde[fz]?.takeIf { it > 0.0 } } ?: 0.0
}

/** Fiecare raportare se numără o singură dată, pentru toate produsele. */
fun calculeazaAcoperire(
    utilaje: List<UtilajModel>,
    repere: List<Map<*, *>>,
    raportari: List<Map<*, *>>,
    perioada: PerioadaFisa,
    interval: LongRange,
    acum: Long,
    calendar: CalendarLucru = CalendarLucru()
): List<AcoperireUtilaj> {
    fun moment(r: Map<*, *>) = (r["timestamp"] as? Number)?.toLong() ?: 0L
    val dinPerioada = raportari.filter { moment(it) in interval }
    val parti = intervaleAcoperire(perioada, interval).map { p -> p to dinPerioada.filter { moment(it) in p } }
    val programe = utilaje.map { it.atelier }.distinct().associateWith { a -> parti.map { (p, _) -> programZile(calendar.pentru(a), p, acum) } }
    return utilaje.map { salvat ->
        val utilaj = cuPieseDinAlteAteliere(salvat, repere)
        val durate = durateLucrari(utilaj, repere)
        fun bucati(r: Map<*, *>) = (r["cantitateOk"] as? Number)?.toLong() ?: 0L
        fun oreRaportate(r: List<Map<*, *>>) = (r.sumOf { bucati(it) * (secundeRaportare(utilaj, durate, it) ?: 0.0) } / 3600).toFloat()
        val ore = parti.mapIndexed { i, (_, r) -> OreAcoperire(oreDisponibile(utilaj, programe.getValue(utilaj.atelier)[i]), oreRaportate(r)) }
        val faraTimp = dinPerioada.filter { bucati(it) > 0 && secundeRaportare(utilaj, durate, it) == 0.0 }.map { r ->
            val id = r["articolId"]?.toString() ?: ""
            (repere.firstOrNull { it["reperId"]?.toString() == id }?.get("denumirePiesa") ?: r["denumirePiesa"])?.toString() ?: id
        }
        AcoperireUtilaj(
            utilaj,
            OreAcoperire(ore.map { it.disponibile }.sum(), ore.map { it.lucrate }.sum()),
            ore,
            faraTimp.distinct().sorted()
        )
    }.sortedWith(compareByDescending<AcoperireUtilaj> { it.total.procent ?: 0f }.thenBy { numeUtilajComplet(it.utilaj).lowercase() })
}

private fun textProcent(ore: OreAcoperire) = ore.procent?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "–"

/** Aceleași praguri ca pe cardul utilajului. */
private fun culoareAcoperire(ore: OreAcoperire): Int {
    val procent = ore.procent ?: 0f
    return when {
        procent > 100f -> ROSU_PDF
        procent >= 75f -> PORTOCALIU_PDF
        procent > 0f -> VERDE_PDF
        else -> android.graphics.Color.BLACK
    }
}

internal fun tabeleAcoperire(
    randuri: List<AcoperireUtilaj>,
    perioada: PerioadaFisa,
    interval: LongRange,
    acum: Long,
    calendar: CalendarLucru = CalendarLucru(),
    culoare: (OreAcoperire) -> Int = ::culoareAcoperire // înlocuită în teste, unde nu există culorile Android
): List<TabelPdf> {
    val negru = android.graphics.Color.BLACK
    val zile = zileLucratoare(interval, acum, calendar.fabrica)
    val gol = "Nu există utilaje pe hartă."
    fun celuleOre(o: OreAcoperire) = listOf(
        ore(o.disponibile) to negru,
        ore(o.lucrate) to negru,
        ore((o.disponibile - o.lucrate).coerceAtLeast(0f)) to negru,
        textProcent(o) to culoare(o)
    )
    val total = OreAcoperire(randuri.map { it.total.disponibile }.sum(), randuri.map { it.total.lucrate }.sum())
    val sumar = TabelPdf(
        "${textIntervalFisa(interval)}: $zile ZILE LUCRĂTOARE" + if (acum in interval) " PÂNĂ AZI" else "",
        listOf("Utilaj" to 135f, "Sector" to 92f, "Program" to 75f, "Disponibil" to 63f, "Acoperit" to 63f, "Neacoperit" to 63f, "Acoperire" to 56f),
        randuri.map { r ->
            listOf(
                numeUtilajComplet(r.utilaj) to negru,
                numeSector(r.utilaj.atelier) to negru,
                "${r.utilaj.numarSchimburi} sch. × ${formatSecunde(r.utilaj.orePerSchimb.toDouble())} h" to negru
            ) + celuleOre(r.total)
        } + if (randuri.isEmpty()) emptyList() else listOf(listOf("TOTAL" to negru, "" to negru, "" to negru) + celuleOre(total)),
        gol
    )

    val parti = intervaleAcoperire(perioada, interval)
    val latime = 420f / parti.size
    val zileScurt = listOf("Lu", "Ma", "Mi", "Jo", "Vi", "Sâ", "Du")
    val detalii = TabelPdf(
        if (perioada == PerioadaFisa.LUNA) "ORE ACOPERITE PE SĂPTĂMÂNI" else "ORE ACOPERITE PE ZILE",
        listOf("Utilaj" to 547f - latime * parti.size) + parti.map { p ->
            val nume = if (perioada == PerioadaFisa.LUNA) "${formatZi("dd", p.first)}–${formatZi("dd.MM", p.last)}"
            else "${zileScurt[ziDinSaptamana(p.first)]} ${formatZi("dd.MM", p.first)}"
            nume to latime
        },
        randuri.map { r ->
            listOf(numeUtilajComplet(r.utilaj) to negru) + r.parti.mapIndexed { i, o ->
                when {
                    parti[i].first > acum -> "–" to negru
                    o.procent == null -> (if (o.lucrate > 0f) ore(o.lucrate) else "–") to negru
                    else -> "${ore(o.lucrate)}\n${textProcent(o)}" to culoare(o)
                }
            }
        },
        gol
    )

    val tabele = mutableListOf(sumar, detalii)
    val faraTimp = randuri.filter { it.faraTimp.isNotEmpty() }
    if (faraTimp.isNotEmpty()) tabele += TabelPdf(
        "PIESE RAPORTATE FĂRĂ TIMP CICLU (orele lor nu sunt incluse)",
        listOf("Utilaj" to 167f, "Piese" to 380f),
        faraTimp.map { listOf(numeUtilajComplet(it.utilaj) to negru, it.faraTimp.joinToString(", ") to negru) },
        ""
    )
    val zileSetate = imparteInterval(interval, PerioadaFisa.ZI).flatMap { z ->
        (listOf(TOATA_FABRICA) + SECTOARE_FABRICA.map { it.first }).mapNotNull { s -> calendar.setate(s)[cheieZi(z.first)]?.let { Triple(z.first, s, it) } }
    }
    if (zileSetate.isNotEmpty()) tabele += TabelPdf(
        "ZILE SETATE ÎN CALENDARUL DE ACTIVITATE",
        listOf("Ziua" to 207f, "Sector" to 190f, "Program" to 150f),
        zileSetate.map { (zi, sector, schimburi) ->
            listOf(formatZi("EEEE, dd MMMM yyyy", zi).replaceFirstChar { it.uppercase() } to negru, numeSectorCalendar(sector) to negru, (if (schimburi == 0) "Nu se lucrează" else textProgram(schimburi)) to negru)
        },
        ""
    )
    return tabele
}

/** Alegerea săptămânii sau a lunii pentru raportul de acoperire. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogRaportAcoperire(utilaje: List<UtilajModel>, repere: List<Map<*, *>>, raportari: List<Map<*, *>>, calendar: CalendarLucru, perioadaInitiala: PerioadaFisa, onInchide: () -> Unit) {
    val context = LocalContext.current
    val acum = remember { System.currentTimeMillis() }
    var perioada by remember { mutableStateOf(perioadaInitiala) }
    var moment by remember { mutableStateOf(acum) }
    var mesaj by remember { mutableStateOf("") }
    val interval = remember(perioada, moment) { intervalFisa(perioada, moment) }
    val randuri = remember(utilaje, repere, raportari, perioada, interval, calendar) { calculeazaAcoperire(utilaje, repere, raportari, perioada, interval, acum, calendar) }
    val total = OreAcoperire(randuri.map { it.total.disponibile }.sum(), randuri.map { it.total.lucrate }.sum())

    fun pdf(doarVizualizare: Boolean) {
        mesaj = ""
        try {
            val luna = perioada == PerioadaFisa.LUNA
            exportaRaportPdf(
                context, "ACOPERIRE UTILAJE – " + if (luna) "LUNĂ" else "SĂPTĂMÂNĂ", "Raport acoperire utilaje, ${textIntervalFisa(interval)}",
                "Raport_Acoperire_" + (if (luna) "luna_" else "saptamana_") + formatZi("dd_MM_yyyy", interval.first),
                tabeleAcoperire(randuri, perioada, interval, acum, calendar), doarVizualizare
            )
        } catch (e: Exception) {
            mesaj = "Eroare la generarea PDF: ${e.message}"
        }
    }

    AlertDialog(
        onDismissRequest = onInchide,
        title = { Text("📊 Raport acoperire utilaje", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PerioadaFisa.SAPTAMANA, PerioadaFisa.LUNA).forEach { p ->
                        FilterChip(
                            selected = perioada == p,
                            onClick = { perioada = p; moment = acum },
                            label = { Text(p.eticheta, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { moment = interval.first - 1 }) { Text("◀", fontSize = 16.sp) }
                    Text(textIntervalFisa(interval), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    TextButton(onClick = { moment = interval.last + 1 }, enabled = interval.last < acum) { Text("▶", fontSize = 16.sp) }
                }
                Text("Zile lucrătoare: ${zileLucratoare(interval, acum, calendar.fabrica)}" + if (acum in interval) " (până azi)" else "", fontSize = 13.sp)
                Text("Disponibil: ${ore(total.disponibile)}  •  Acoperit: ${ore(total.lucrate)}", fontSize = 13.sp)
                Text("Acoperire: ${textProcent(total)}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (total.lucrate <= 0f) Text("Nicio oră acoperită în această perioadă. Cu ◀ treceți la perioada dinainte.", fontSize = 12.sp, color = Color(0xFFC62828))
                if (mesaj.isNotEmpty()) Text(mesaj, fontSize = 12.sp, color = Color(0xFFC62828))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pdf(true) }, modifier = Modifier.weight(1f)) {
                        Text("VEZI PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(onClick = { pdf(false) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)), modifier = Modifier.weight(1f)) {
                        Text("TRIMITE", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onInchide) { Text("Închide") } }
    )
}
