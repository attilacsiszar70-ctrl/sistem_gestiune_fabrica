package com.example.sistem_gestiune_fabrica.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Documentul din setari_sistem cu zilele setate; îl citesc toți, îl scrie doar administratorul. */
const val DOCUMENT_CALENDAR = "calendar_lucru"

/** Zi obișnuită: luni–vineri după schimburile fiecărui utilaj, sâmbăta și duminica liber. */
const val PROGRAM_NORMAL = -1

private val zonaRo get() = TimeZone.getTimeZone("Europe/Bucharest")

internal fun formatZi(model: String, moment: Long): String =
    SimpleDateFormat(model, Locale("ro", "RO")).apply { timeZone = zonaRo }.format(Date(moment))

fun cheieZi(moment: Long): String = formatZi("yyyy-MM-dd", moment)

/** 0 = luni ... 6 = duminică */
fun ziDinSaptamana(moment: Long): Int {
    val c = Calendar.getInstance(zonaRo)
    c.timeInMillis = moment
    return (c.get(Calendar.DAY_OF_WEEK) + 5) % 7
}

/** Împarte intervalul în zile, săptămâni sau luni calendaristice, tăiate la marginile lui. */
internal fun imparteInterval(interval: LongRange, dupa: PerioadaFisa): List<LongRange> {
    val parti = mutableListOf<LongRange>()
    var inceput = interval.first
    while (inceput <= interval.last) {
        val sfarsit = minOf(intervalFisa(dupa, inceput).last, interval.last)
        parti += inceput..sfarsit
        inceput = sfarsit + 1
    }
    return parti
}

/**
 * Zilele setate de administrator: "2026-12-25" -> 0 (nu se lucrează), 1, 2 sau 3 schimburi.
 * [fabrica] este pentru toate sectoarele, iar [sectoare] are excepțiile fiecărui sector (Atelier0 ... Atelier4).
 */
data class CalendarLucru(val fabrica: Map<String, Int> = emptyMap(), val sectoare: Map<String, Map<String, Int>> = emptyMap()) {
    /** Zilele unui sector: excepțiile lui au prioritate față de programul fabricii. */
    fun pentru(atelier: String): Map<String, Int> = fabrica + sectoare[codSector(atelier)].orEmpty()

    /** Zilele setate chiar pentru sector sau, la [TOATA_FABRICA], pentru toată fabrica. */
    fun setate(sector: String): Map<String, Int> = if (sector == TOATA_FABRICA) fabrica else sectoare[sector].orEmpty()

    /** Calendarul după [modificari] (sector -> zi -> program); [PROGRAM_NORMAL] scoate ziua. */
    fun cu(modificari: Map<String, Map<String, Int>>): CalendarLucru {
        fun zile(sector: String) = (setate(sector) + modificari[sector].orEmpty()).filterValues { it != PROGRAM_NORMAL }
        return CalendarLucru(zile(TOATA_FABRICA), (sectoare.keys + modificari.keys - TOATA_FABRICA).associateWith { zile(it) }.filterValues { it.isNotEmpty() })
    }
}

const val TOATA_FABRICA = ""

private fun codSector(atelier: String): String {
    val cod = atelier.trim()
    return if (cod.equals("AtelierO", ignoreCase = true)) "Atelier0"
    else SECTOARE_FABRICA.map { it.first }.find { it.equals(cod, ignoreCase = true) } ?: cod
}

internal fun numeSectorCalendar(sector: String) = if (sector == TOATA_FABRICA) "Toată fabrica" else numeSector(sector)

fun citesteCalendarLucru(date: Map<String, Any?>?) = CalendarLucru(
    citesteZile(date?.get("zile")),
    (date?.get("sectoare") as? Map<*, *>).orEmpty().map { (sector, zile) -> sector.toString() to citesteZile(zile) }.toMap().filterValues { it.isNotEmpty() }
)

/** Câmpurile de scris cu merge. Hărțile goale lipsesc, fiindcă ar șterge zilele deja salvate; [sterge] scoate o zi. */
fun campuriCalendar(modificari: Map<String, Map<String, Int>>, sterge: Any): Map<String, Any> {
    fun zile(m: Map<String, Int>) = m.mapValues { (_, v) -> if (v == PROGRAM_NORMAL) sterge else v }
    val pline = modificari.filterValues { it.isNotEmpty() }
    val sectoare = (pline - TOATA_FABRICA).mapValues { zile(it.value) }
    return buildMap {
        pline[TOATA_FABRICA]?.let { put("zile", zile(it)) }
        if (sectoare.isNotEmpty()) put("sectoare", sectoare)
    }
}

private fun citesteZile(valoare: Any?): Map<String, Int> =
    (valoare as? Map<*, *>).orEmpty().mapNotNull { (zi, v) ->
        (v as? Number)?.toInt()?.takeIf { it in 0..3 }?.let { zi.toString() to it }
    }.toMap()

/** Schimburile zilei: cele din calendar sau, dacă ziua nu e setată, [PROGRAM_NORMAL] de luni până vineri și 0 în weekend. */
fun programZi(calendar: Map<String, Int>, moment: Long): Int =
    calendar[cheieZi(moment)] ?: if (ziDinSaptamana(moment) < 5) PROGRAM_NORMAL else 0

/** Programul fiecărei zile din interval începute până [acum]. */
fun programZile(calendar: Map<String, Int>, interval: LongRange, acum: Long): List<Int> =
    imparteInterval(interval, PerioadaFisa.ZI).filter { it.first <= acum }.map { programZi(calendar, it.first) }

/** Orele disponibile ale utilajului; schimburile din calendar le înlocuiesc pe cele setate pe utilaj. */
fun oreDisponibile(utilaj: UtilajModel, program: List<Int>): Float =
    program.sumOf { if (it == PROGRAM_NORMAL) utilaj.numarSchimburi else it } * utilaj.orePerSchimb

internal fun textProgram(schimburi: Int): String = when (schimburi) {
    PROGRAM_NORMAL -> "Normal"
    0 -> "Liber"
    1 -> "1 schimb"
    else -> "$schimburi schimburi"
}

private fun culoareProgram(schimburi: Int): Color = when (schimburi) {
    0 -> Color(0xFFEF9A9A)
    1 -> Color(0xFF90CAF9)
    2 -> Color(0xFFA5D6A7)
    3 -> Color(0xFFFFCC80)
    else -> Color(0xFFF1F3F4)
}

/**
 * Calendarul lunii: se alege sectorul și programul, apoi se apasă zilele. [onSalveaza] primește doar zilele modificate
 * (sector -> zi -> program), cu [PROGRAM_NORMAL] pentru cele care revin la programul fabricii sau la cel obișnuit.
 */
@Composable
fun DialogCalendarLucru(calendar: CalendarLucru, poateModifica: Boolean, onSalveaza: (Map<String, Map<String, Int>>) -> Unit, onInchide: () -> Unit) {
    val acum = remember { System.currentTimeMillis() }
    var moment by remember { mutableStateOf(acum) }
    var ales by remember { mutableStateOf(0) }
    var modificari by remember { mutableStateOf<Map<String, Map<String, Int>>>(emptyMap()) }
    var sector by remember { mutableStateOf(TOATA_FABRICA) }
    var meniuSector by remember { mutableStateOf(false) }
    val luna = remember(moment) { intervalFisa(PerioadaFisa.LUNA, moment) }
    val zile = remember(luna) { imparteInterval(luna, PerioadaFisa.ZI).map { it.first } }
    val nou = calendar.cu(modificari)
    val actual = if (sector == TOATA_FABRICA) nou.fabrica else nou.pentru(sector)
    // La un sector: zilele setate doar pentru el; la fabrică: zilele în care vreun sector are alt program
    val cuSteluta = if (sector == TOATA_FABRICA) nou.sectoare.values.flatMap { it.keys }.toSet() else nou.setate(sector).keys
    fun eticheta(p: Int) = when {
        p == 0 -> "Nu se lucrează"
        p == PROGRAM_NORMAL && sector != TOATA_FABRICA -> "Ca fabrica"
        else -> textProgram(p)
    }

    fun pune(alese: List<Long>) {
        val salvate = calendar.setate(sector)
        val noi = modificari[sector].orEmpty() + alese.associate { cheieZi(it) to ales }
        // Rămân doar diferențele față de ce e salvat
        modificari = (modificari + (sector to noi.filter { (zi, v) -> (salvate[zi] ?: PROGRAM_NORMAL) != v })).filterValues { it.isNotEmpty() }
    }

    Dialog(onDismissRequest = { if (modificari.isEmpty()) onInchide() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(modifier = Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
            val casute = List<Long?>(ziDinSaptamana(luna.first)) { null } + zile
            val saptamani = casute.chunked(7)
            // Înălțimea zilelor se potrivește ecranului, ca toată luna să se vadă fără derulare
            val inaltimeZi = ((maxHeight - (if (poateModifica) 256.dp else 216.dp)) / saptamani.size).coerceIn(28.dp, 48.dp)
            val locPentruExplicatii = maxHeight > 640.dp
            Surface(color = Color.White, contentColor = Color(0xFF212529), shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("📅 Calendar", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Box {
                            OutlinedButton(onClick = { meniuSector = true }, shape = RoundedCornerShape(8.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Text("${numeSectorCalendar(sector)} ▼", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00695C), maxLines = 1)
                            }
                            DropdownMenu(expanded = meniuSector, onDismissRequest = { meniuSector = false }) {
                                (listOf(TOATA_FABRICA) + SECTOARE_FABRICA.map { it.first }).forEach { s ->
                                    DropdownMenuItem(text = { Text(numeSectorCalendar(s)) }, onClick = { sector = s; meniuSector = false })
                                }
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (poateModifica) {
                            if (locPentruExplicatii) Text("Alegeți programul, apoi apăsați zilele. Apăsați „Lu”, „Ma”... pentru toată coloana.", fontSize = 12.sp, lineHeight = 15.sp, color = Color(0xFF5C636A))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(0, 1, 2, 3, PROGRAM_NORMAL).forEach { p ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.weight(1f).height(36.dp)
                                            .background(culoareProgram(p), RoundedCornerShape(6.dp))
                                            .border(if (ales == p) 3.dp else 1.dp, if (ales == p) Color(0xFF00695C) else CONTUR_ZI, RoundedCornerShape(6.dp))
                                            .clickable { ales = p }
                                    ) {
                                        Text(eticheta(p), fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                                    }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            SageataLuna("◀", "Luna anterioară") { moment = luna.first - 1 }
                            Text(formatZi("MMMM yyyy", luna.first).uppercase(), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            SageataLuna("▶", "Luna următoare") { moment = luna.last + 1 }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            listOf("Lu", "Ma", "Mi", "Jo", "Vi", "Sâ", "Du").forEachIndexed { i, nume ->
                                Text(
                                    nume, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                        .then(if (poateModifica) Modifier.clickable { pune(zile.filter { ziDinSaptamana(it) == i }) } else Modifier)
                                        .padding(vertical = 5.dp)
                                )
                            }
                        }
                        saptamani.forEach { saptamana ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                (saptamana + List<Long?>(7 - saptamana.size) { null }).forEach { zi ->
                                    if (zi == null) Spacer(modifier = Modifier.weight(1f)) else {
                                        val program = programZi(actual, zi)
                                        val esteAzi = cheieZi(zi) == cheieZi(acum)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.weight(1f).height(inaltimeZi)
                                                .background(culoareProgram(program), RoundedCornerShape(6.dp))
                                                .border(if (esteAzi) 2.dp else 1.dp, if (esteAzi) Color(0xFF00695C) else CONTUR_ZI, RoundedCornerShape(6.dp))
                                                .then(if (poateModifica) Modifier.clickable { pune(listOf(zi)) } else Modifier)
                                        ) {
                                            Text(formatZi("d", zi), fontSize = 14.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold)
                                            val steluta = if (cheieZi(zi) in cuSteluta) "*" else ""
                                            val text = when (program) { PROGRAM_NORMAL -> ""; 0 -> "Liber"; else -> "$program sch" } + steluta
                                            if (text.isNotEmpty()) Text(text, fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        if (locPentruExplicatii) {
                            Text("Zilele fără text sunt normale: fiecare utilaj lucrează cu schimburile setate pe el.", fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFF5C636A))
                            if (cuSteluta.isNotEmpty()) Text(
                                if (sector == TOATA_FABRICA) "* În ziua aceea unele sectoare au programul lor." else "* Zi setată doar pentru acest sector; restul urmează programul fabricii.",
                                fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFF5C636A)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Zile lucrătoare: ${programZile(actual, luna, luna.last).count { it != 0 }}", fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = onInchide) { Text(if (modificari.isEmpty()) "Închide" else "Renunță", color = Color(0xFF00695C)) }
                        val nesalvate = modificari.values.sumOf { it.size }
                        if (poateModifica) Button(
                            onClick = { onSalveaza(modificari) },
                            enabled = nesalvate > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) { Text(if (nesalvate > 0) "Salvează ($nesalvate)" else "Salvează") }
                    }
                }
            }
        }
    }
}

private val CONTUR_ZI = Color(0xFFADB5BD)

@Composable
private fun SageataLuna(semn: String, descriere: String, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(64.dp).height(36.dp).clickable(onClickLabel = descriere, onClick = onClick)) {
        Text(semn, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00695C))
    }
}

/** Fereastra calendarului, cu citirea și salvarea lui; se deschide din panoul principal. */
@Composable
fun FereastraCalendarLucru(firestore: FirebaseFirestore, userData: Map<String, Any>, onInchide: () -> Unit) {
    val context = LocalContext.current
    var calendar by remember { mutableStateOf<CalendarLucru?>(null) }
    fun mesaj(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    DisposableEffect(Unit) {
        val ascultare = firestore.collection("setari_sistem").addSnapshotListener { snap, e ->
            if (snap != null) calendar = citesteCalendarLucru(snap.documents.find { it.id == DOCUMENT_CALENDAR }?.data)
            else if (calendar == null) {
                mesaj("Calendarul nu s-a putut citi: ${e?.message}")
                onInchide()
            }
        }
        onDispose { ascultare.remove() }
    }

    // Se deschide abia după citire, ca zilele deja setate să nu pară normale
    DialogCalendarLucru(
        calendar = calendar ?: return,
        poateModifica = poateModificaHarta(userData),
        onSalveaza = { modificari ->
            onInchide()
            // Cu merge se scriu doar zilele modificate, celelalte rămân neatinse
            firestore.collection("setari_sistem").document(DOCUMENT_CALENDAR)
                .set(campuriCalendar(modificari, sterge = FieldValue.delete()), SetOptions.merge())
                .addOnSuccessListener { mesaj("Calendarul de activitate a fost salvat!") }
                .addOnFailureListener { e -> mesaj("Eroare la salvarea calendarului: ${e.message}") }
        },
        onInchide = onInchide
    )
}
