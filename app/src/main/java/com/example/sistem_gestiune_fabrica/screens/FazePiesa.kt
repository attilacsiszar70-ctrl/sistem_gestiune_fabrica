package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToLong

/**
 * O fază prin care trece piesa pe un anumit utilaj, cu timpul ei. Ține doar de utilaj: rețeta și raportarea
 * rămân pe piesă, iar o bucată raportată înseamnă că au fost lucrate toate fazele ei de pe utilaj.
 */
data class FazaPiesa(val nume: String, val secunde: Double)

/** Două zecimale ajung pentru timpul pe bucată; fără rotunjire, suma fazelor ar ieși 4.300000000000001. */
fun rotunjesteSecunde(secunde: Double): Double = (secunde * 100).roundToLong() / 100.0

/** Textul permis într-un câmp de secunde: cifre și o singură virgulă sau un singur punct, cu cel mult două zecimale. */
fun filtreazaSecunde(text: String): String {
    val permis = text.filter { it in '0'..'9' || it == '.' || it == ',' }
    val pozitie = permis.indexOfFirst { it == '.' || it == ',' }
    if (pozitie < 0) return permis.take(5)
    return permis.take(pozitie).take(5) + permis[pozitie] + permis.drop(pozitie + 1).filter { it in '0'..'9' }.take(2)
}

/** Secundele scrise cu virgulă sau cu punct; null dacă textul nu e un număr. */
fun citesteSecunde(text: String): Double? =
    text.trim().replace(',', '.').trimEnd('.').toDoubleOrNull()?.takeIf { it >= 0.0 }?.let { rotunjesteSecunde(it) }

/** Secundele fără zerouri inutile: 60, 3,2 sau 3,25. */
fun formatSecunde(secunde: Double): String =
    String.format(Locale.getDefault(), "%.2f", secunde).trimEnd('0').trimEnd('.', ',')

/** Câmpul cu timpul pe bucată al unei piese sau faze; [onSchimba] primește null cât timp câmpul e gol. */
@Composable
fun CampSecunde(secunde: Double, onSchimba: (Double?) -> Unit, isError: Boolean = false, textStyle: TextStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)) {
    var text by remember { mutableStateOf(formatSecunde(secunde)) }
    // Textul se reface doar când timpul s-a schimbat din altă parte, ca să se poată scrie „3,” sau „3,0”
    LaunchedEffect(secunde) { if ((citesteSecunde(text) ?: 0.0) != secunde) text = formatSecunde(secunde) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = filtreazaSecunde(it); onSchimba(citesteSecunde(text)) },
        label = { Text("Sec", fontSize = 10.sp) },
        isError = isError,
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.width(88.dp)
    )
}

/** Codul sub care o sculă reține o fază a piesei. */
fun idFazaPiesa(reperId: String, faza: String) = "$reperId||$faza"

fun citesteFazePiese(valoare: Any?): Map<String, List<FazaPiesa>> =
    (valoare as? Map<*, *>).orEmpty().mapNotNull { (reperId, lista) ->
        val faze = (lista as? List<*>).orEmpty().mapNotNull { f ->
            val m = f as? Map<*, *> ?: return@mapNotNull null
            val nume = m["nume"]?.toString()?.trim().orEmpty()
            if (nume.isEmpty()) null else FazaPiesa(nume, (m["secunde"] as? Number)?.toDouble()?.let { rotunjesteSecunde(it) } ?: 0.0)
        }
        if (faze.isEmpty()) null else reperId.toString() to faze
    }.toMap()

/** Lista cu faza adăugată sau null dacă numele e gol ori există deja la piesă. */
fun adaugaFazaPiesa(faze: List<FazaPiesa>, nume: String, secunde: Double): List<FazaPiesa>? {
    val text = nume.trim()
    if (text.isEmpty() || secunde <= 0.0 || faze.any { it.nume.equals(text, ignoreCase = true) }) return null
    return faze + FazaPiesa(text, secunde)
}

/** Fazele unei piese atașate utilajului, sub rândul piesei. */
@Composable
fun SectiuneFazePiesa(faze: List<FazaPiesa>, secundePiesa: Double, fazeCunoscute: List<String>, onSchimba: (List<FazaPiesa>) -> Unit) {
    var adauga by remember { mutableStateOf(false) }
    var numeNou by remember { mutableStateOf("") }
    var secundeNoi by remember { mutableStateOf("") }
    var meniuDeschis by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        faze.forEachIndexed { i, faza ->
            key(faza.nume) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("⚙️ ${i + 1}. ${faza.nume}", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    CampSecunde(
                        secunde = faza.secunde,
                        onSchimba = { sec -> onSchimba(faze.map { if (it.nume == faza.nume) it.copy(secunde = sec ?: 0.0) else it }) },
                        isError = faza.secunde <= 0.0
                    )
                    IconButton(onClick = { onSchimba(faze.filter { it.nume != faza.nume }) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Șterge faza ${faza.nume}", tint = Color.Red, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (!adauga) {
            TextButton(onClick = {
                adauga = true
                // Prima fază pornește de la timpul deja setat pe piesă
                secundeNoi = if (faze.isEmpty() && secundePiesa > 0.0) formatSecunde(secundePiesa) else ""
            }) { Text("+ Adaugă fază", fontSize = 13.sp, color = Color(0xFF00695C), fontWeight = FontWeight.Bold) }
        } else {
            val listaNoua = adaugaFazaPiesa(faze, numeNou, citesteSecunde(secundeNoi) ?: 0.0)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = numeNou,
                        onValueChange = { numeNou = it.take(40) },
                        label = { Text("Fază", fontSize = 11.sp) },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { meniuDeschis = true }) { Icon(Icons.Default.ArrowDropDown, contentDescription = "Alege faza din listă") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = meniuDeschis, onDismissRequest = { meniuDeschis = false }) {
                        fazeCunoscute.forEach { fz -> DropdownMenuItem(text = { Text(fz) }, onClick = { numeNou = fz; meniuDeschis = false }) }
                    }
                }
                OutlinedTextField(
                    value = secundeNoi,
                    onValueChange = { secundeNoi = filtreazaSecunde(it) },
                    label = { Text("Sec", fontSize = 10.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.width(88.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(
                    enabled = listaNoua != null,
                    onClick = { listaNoua?.let(onSchimba); numeNou = ""; secundeNoi = ""; adauga = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
                ) { Text("Adaugă faza") }
                TextButton(onClick = { numeNou = ""; adauga = false }) { Text("Renunță") }
            }
        }
    }
}
