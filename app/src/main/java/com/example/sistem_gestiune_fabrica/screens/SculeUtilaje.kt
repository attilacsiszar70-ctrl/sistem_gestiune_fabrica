package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** O sculă montată pe utilaj (ex: burghiu 8); aceeași sculă poate lucra la mai multe faze. */
data class SculaModel(
    val id: String = "",
    val nume: String = "",
    val lucrari: List<String> = emptyList(), // codurile pieselor / fazelor la care se folosește
    val tintaOre: Float = 0f,
    val resetTimestamp: Long = 0L // de când se numără orele: montarea sau ultima schimbare
)

/** O piesă sau o fază a ei, lucrată pe utilaj. */
data class LucrareUtilaj(val id: String, val denumire: String, val secunde: Double, val produse: List<String> = emptyList())

fun citesteScule(valoare: Any?): List<SculaModel> =
    (valoare as? Map<*, *>).orEmpty().mapNotNull { (id, date) ->
        val m = date as? Map<*, *> ?: return@mapNotNull null
        SculaModel(
            id = id.toString(),
            nume = m["nume"]?.toString() ?: "",
            lucrari = (m["lucrari"] as? List<*>)?.map { it.toString() } ?: emptyList(),
            tintaOre = (m["tintaOre"] as? Number)?.toFloat() ?: 0f,
            resetTimestamp = (m["resetTimestamp"] as? Number)?.toLong() ?: 0L
        )
    }.sortedBy { it.nume.lowercase() }

/** Produsul fiecărui reper se citește din "modelNume", ca piesele cu același nume să se poată deosebi. */
fun lucrariUtilaj(utilajHarta: UtilajModel, repere: List<Map<*, *>>): List<LucrareUtilaj> {
    val utilaj = cuPieseDinAlteAteliere(utilajHarta, repere)
    val denumiri = linkedMapOf<String, String>()
    val produse = mutableMapOf<String, MutableSet<String>>()
    repere.filter { reperApartineUtilajului(utilaj, it) }.forEach { comp ->
        val id = comp["reperId"]?.toString() ?: ""
        val denumire = comp["denumirePiesa"]?.toString() ?: id
        val faza = comp["fazaPrelucrare"]?.toString()?.trim() ?: ""
        comp["modelNume"]?.toString()?.takeIf { it.isNotBlank() }?.let { produse.getOrPut(id) { linkedSetOf() }.add(it) }
        if (id.isNotEmpty() && id !in denumiri) {
            denumiri[id] = if (faza.isEmpty() || denumire.contains(faza, ignoreCase = true)) denumire else "$denumire – $faza"
        }
    }
    // O piesă cu faze pe utilaj apare câte o dată pentru fiecare fază, cu timpul ei
    return durateLucrari(utilaj, repere).filterKeys { it.isNotEmpty() }
        .map { (id, secunde) -> LucrareUtilaj(id, denumiri[id] ?: id, secunde, produse[id].orEmpty().toList()) }
        .sortedWith(compareBy({ it.denumire.lowercase() }, { it.produse.joinToString() }))
        .flatMap { lucrare ->
            val faze = utilaj.fazePiese[lucrare.id].orEmpty()
            if (faze.isEmpty()) listOf(lucrare)
            else faze.map { lucrare.copy(id = idFazaPiesa(lucrare.id, it.nume), denumire = "${lucrare.denumire} – ${it.nume}", secunde = it.secunde) }
        }
}

/** Lucrările sculei; o piesă aleasă înainte să i se adauge faze înseamnă toate fazele ei. */
fun lucrariScula(utilaj: UtilajModel, scula: SculaModel): Set<String> =
    scula.lucrari.flatMap { id ->
        utilaj.fazePiese[id].orEmpty().map { idFazaPiesa(id, it.nume) }.ifEmpty { listOf(id) }
    }.toSet()

/** Orele lucrate de sculă de la ultima schimbare, adunate din toate fazele la care se folosește. */
fun oreScula(utilajHarta: UtilajModel, scula: SculaModel, repere: List<Map<*, *>>, raportari: List<Map<*, *>>): Float {
    val utilaj = cuPieseDinAlteAteliere(utilajHarta, repere)
    val lucrari = lucrariScula(utilaj, scula)
    val durate = durateLucrari(utilaj, repere).mapValues { (id, secunde) ->
        val faze = utilaj.fazePiese[id].orEmpty()
        when {
            faze.isNotEmpty() -> faze.filter { idFazaPiesa(id, it.nume) in lucrari }.sumOf { it.secunde }
            id in lucrari -> secunde
            else -> 0.0
        }
    }
    return oreLucrate(utilaj, durate, raportari, scula.resetTimestamp)
}

/** Sculele care și-au atins ținta de ore, cele mai uzate primele. */
fun sculeDeSchimbat(scule: List<SculaModel>, ore: Map<String, Float>): List<SculaModel> =
    scule.filter { mentenantaAtinsa(ore[it.id] ?: 0f, it.tintaOre) }
        .sortedByDescending { (ore[it.id] ?: 0f) / it.tintaOre }

/** Eticheta de pe card; apăsată, deschide sculele utilajului. */
@Composable
fun EtichetaScule(scule: List<SculaModel>, ore: Map<String, Float>, activ: Boolean, poateModifica: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (scule.isEmpty() && !(activ && poateModifica)) return
    val deSchimbat = sculeDeSchimbat(scule, ore)
    val culoare = when {
        scule.isEmpty() -> Color(0xFF607D8B)
        deSchimbat.isNotEmpty() -> culoareMentenanta(1f, 1f)
        else -> scule.maxOf { (ore[it.id] ?: 0f) / it.tintaOre.coerceAtLeast(0.01f) }.let { culoareMentenanta(it, 1f) }
    }
    Surface(
        color = culoare,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.then(if (activ) Modifier.clickable { onClick() } else Modifier)
    ) {
        Text(
            text = when {
                scule.isEmpty() -> "🛠️ + Scule"
                deSchimbat.isEmpty() -> "🛠️ Scule: ${scule.size}"
                deSchimbat.size == 1 -> "⚠️ ${deSchimbat[0].nume}"
                else -> "⚠️ ${deSchimbat.size} scule"
            },
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        )
    }
}

/** Avertizarea de deasupra hărții, câte un rând pentru fiecare utilaj cu scule de schimbat. */
@Composable
fun AvertizareScule(utilaje: List<UtilajModel>, oreScule: Map<String, Map<String, Float>>, onUtilaj: (String) -> Unit) {
    val deSchimbat = utilaje.mapNotNull { u ->
        sculeDeSchimbat(u.scule, oreScule[u.id].orEmpty()).takeIf { it.isNotEmpty() }?.let { u to it }
    }
    if (deSchimbat.isEmpty()) return
    Surface(
        color = Color(0xFFD32F2F),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text("⚠️ Scule de schimbat și dus la ascuțit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 110.dp).verticalScroll(rememberScrollState())) {
                deSchimbat.forEach { (utilaj, scule) ->
                    Text(
                        text = "${utilaj.nume.ifBlank { utilaj.cod }}: " + scule.joinToString(", ") {
                            "${it.nume} (${formatOre(oreScule[utilaj.id]?.get(it.id) ?: 0f)}h / ${formatOre(it.tintaOre)}h)"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().clickable { onUtilaj(utilaj.id) }.padding(vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DialogScule(
    utilaj: UtilajModel,
    lucrari: List<LucrareUtilaj>,
    ore: Map<String, Float>,
    poateModifica: Boolean,
    onDismiss: () -> Unit,
    onSalveaza: (SculaModel) -> Unit,
    onSchimbata: (SculaModel) -> Unit,
    onSterge: (SculaModel) -> Unit
) {
    val numeUtilaj = utilaj.nume.ifBlank { utilaj.cod }
    var inEditare by remember { mutableStateOf<SculaModel?>(null) }
    var deConfirmat by remember { mutableStateOf<Pair<SculaModel, Boolean>?>(null) } // true = ștergere

    deConfirmat?.let { (scula, stergere) ->
        AlertDialog(
            onDismissRequest = { deConfirmat = null },
            title = { Text(if (stergere) "Ștergeți scula?" else "Sculă schimbată?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (stergere) "${scula.nume} nu va mai fi urmărită pe utilajul $numeUtilaj."
                    else "Contorul pentru ${scula.nume} (${formatOre(ore[scula.id] ?: 0f)} ore) pornește din nou de la 0. Celelalte scule nu se schimbă."
                )
            },
            confirmButton = {
                Button(
                    onClick = { if (stergere) onSterge(scula) else onSchimbata(scula); deConfirmat = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) { Text(if (stergere) "Da, șterge" else "Da, a fost schimbată") }
            },
            dismissButton = { TextButton(onClick = { deConfirmat = null }) { Text("Anulează") } }
        )
        return
    }

    inEditare?.let { scula ->
        DialogEditareScula(scula.copy(lucrari = lucrariScula(utilaj, scula).toList()), lucrari, onRenunta = { inEditare = null }, onSalveaza = { onSalveaza(it); inEditare = null })
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🛠️ Scule $numeUtilaj", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!poateModifica) {
                    Text("🔒 Doar responsabilul de scule din sectorul utilajului poate schimba sau modifica sculele.", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                }
                if (utilaj.scule.isEmpty()) Text("Nicio sculă adăugată. Adaugă scula, fazele la care lucrează și după câte ore trebuie schimbată.", fontSize = 13.sp)
                utilaj.scule.forEach { scula ->
                    CardScula(
                        scula = scula,
                        ore = ore[scula.id] ?: 0f,
                        poateModifica = poateModifica,
                        lucrari = lucrariScula(utilaj, scula).let { alese -> lucrari.filter { it.id in alese } },
                        onSchimbata = { deConfirmat = scula to false },
                        onEdit = { inEditare = scula },
                        onSterge = { deConfirmat = scula to true }
                    )
                }
            }
        },
        confirmButton = { if (poateModifica) Button(onClick = { inEditare = SculaModel() }) { Text("Adaugă sculă") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Închide") } }
    )
}

@Composable
private fun CardScula(
    scula: SculaModel,
    ore: Float,
    poateModifica: Boolean,
    lucrari: List<LucrareUtilaj>,
    onSchimbata: () -> Unit,
    onEdit: () -> Unit,
    onSterge: () -> Unit
) {
    val culoare = culoareMentenanta(ore, scula.tintaOre)
    Surface(color = Color(0xFFF1F3F5), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(scula.nume, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (poateModifica) {
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Modifică ${scula.nume}", tint = Color.Gray, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onSterge, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Șterge ${scula.nume}", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                }
                }
            }
            Text("${formatOre(ore)}h din ${formatOre(scula.tintaOre)}h", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = culoare)
            LinearProgressIndicator(
                progress = { if (scula.tintaOre > 0f) (ore / scula.tintaOre).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = culoare,
                trackColor = Color(0xFFDDE2E5)
            )
            Text(
                "Folosită la: " + lucrari.map { it.denumire }.distinct().joinToString(", ").ifEmpty { "nicio fază de pe acest utilaj" },
                fontSize = 12.sp
            )
            val faraTimp = lucrari.filter { it.secunde <= 0.0 }
            if (faraTimp.isNotEmpty()) {
                Text("Fără timp ciclu, nu se numără: ${faraTimp.joinToString(", ") { it.denumire }}", fontSize = 12.sp, color = Color(0xFFC62828))
            }
            val data = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                .apply { timeZone = TimeZone.getTimeZone("Europe/Bucharest") }
                .format(Date(scula.resetTimestamp))
            Text("Se numără din: $data", fontSize = 12.sp, color = Color.Gray)
            if (poateModifica) Button(
                onClick = onSchimbata,
                colors = ButtonDefaults.buttonColors(containerColor = culoare),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Am schimbat scula") }
        }
    }
}

@Composable
private fun DialogEditareScula(scula: SculaModel, lucrari: List<LucrareUtilaj>, onRenunta: () -> Unit, onSalveaza: (SculaModel) -> Unit) {
    var nume by remember { mutableStateOf(scula.nume) }
    var tintaText by remember { mutableStateOf(if (scula.tintaOre > 0f) scula.tintaOre.toString().removeSuffix(".0") else "") }
    var alese by remember { mutableStateOf(scula.lucrari.toSet()) }
    val tinta = tintaText.replace(',', '.').toFloatOrNull() ?: 0f

    AlertDialog(
        onDismissRequest = onRenunta,
        title = { Text(if (scula.id.isEmpty()) "Sculă nouă" else "Modifică scula", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nume,
                    onValueChange = { nume = it.take(40) },
                    label = { Text("Nume sculă (ex: Burghiu 8)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tintaText,
                    onValueChange = { text -> tintaText = text.filter { it.isDigit() || it == '.' || it == ',' }.take(6) },
                    label = { Text("Se schimbă după (ore lucrate)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Folosită la fazele:", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    val toate = lucrari.isNotEmpty() && lucrari.all { it.id in alese }
                    if (lucrari.size > 1) {
                        TextButton(onClick = { alese = if (toate) emptySet() else alese + lucrari.map { it.id } }) {
                            Text(if (toate) "Niciuna" else "Toate", fontSize = 12.sp)
                        }
                    }
                }
                if (lucrari.isEmpty()) Text("Utilajul nu are piese sau faze atașate. Apasă pe cardul lui și atașează-le întâi.", fontSize = 13.sp, color = Color(0xFFC62828))
                lucrari.forEach { lucrare ->
                    val aleasa = lucrare.id in alese
                    val comuta = { alese = if (aleasa) alese - lucrare.id else alese + lucrare.id }
                    Row(modifier = Modifier.fillMaxWidth().clickable { comuta() }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = aleasa, onCheckedChange = { comuta() })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lucrare.denumire, fontSize = 14.sp)
                            Text(
                                lucrare.produse.joinToString(", ").ifEmpty { lucrare.id } + " • " +
                                    if (lucrare.secunde > 0.0) "${formatSecunde(lucrare.secunde)} sec/buc" else "fără timp ciclu, nu se poate număra",
                                fontSize = 11.sp,
                                color = if (lucrare.secunde > 0.0) Color.Gray else Color(0xFFC62828)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = nume.isNotBlank() && tinta > 0f && alese.isNotEmpty(),
                onClick = { onSalveaza(scula.copy(nume = nume.trim(), tintaOre = tinta, lucrari = alese.toList())) }
            ) { Text("Salvează") }
        },
        dismissButton = { TextButton(onClick = onRenunta) { Text("Anulează") } }
    )
}
