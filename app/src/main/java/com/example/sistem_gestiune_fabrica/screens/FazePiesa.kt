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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * O fază prin care trece piesa pe un anumit utilaj, cu timpul ei. Ține doar de utilaj: rețeta și raportarea
 * rămân pe piesă, iar o bucată raportată înseamnă că au fost lucrate toate fazele ei de pe utilaj.
 */
data class FazaPiesa(val nume: String, val secunde: Int)

/** Codul sub care o sculă reține o fază a piesei. */
fun idFazaPiesa(reperId: String, faza: String) = "$reperId||$faza"

fun citesteFazePiese(valoare: Any?): Map<String, List<FazaPiesa>> =
    (valoare as? Map<*, *>).orEmpty().mapNotNull { (reperId, lista) ->
        val faze = (lista as? List<*>).orEmpty().mapNotNull { f ->
            val m = f as? Map<*, *> ?: return@mapNotNull null
            val nume = m["nume"]?.toString()?.trim().orEmpty()
            if (nume.isEmpty()) null else FazaPiesa(nume, (m["secunde"] as? Number)?.toInt() ?: 0)
        }
        if (faze.isEmpty()) null else reperId.toString() to faze
    }.toMap()

/** Lista cu faza adăugată sau null dacă numele e gol ori există deja la piesă. */
fun adaugaFazaPiesa(faze: List<FazaPiesa>, nume: String, secunde: Int): List<FazaPiesa>? {
    val text = nume.trim()
    if (text.isEmpty() || secunde <= 0 || faze.any { it.nume.equals(text, ignoreCase = true) }) return null
    return faze + FazaPiesa(text, secunde)
}

/** Fazele unei piese atașate utilajului, sub rândul piesei. */
@Composable
fun SectiuneFazePiesa(faze: List<FazaPiesa>, secundePiesa: Int, fazeCunoscute: List<String>, onSchimba: (List<FazaPiesa>) -> Unit) {
    var adauga by remember { mutableStateOf(false) }
    var numeNou by remember { mutableStateOf("") }
    var secundeNoi by remember { mutableStateOf("") }
    var meniuDeschis by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        faze.forEachIndexed { i, faza ->
            key(faza.nume) {
                var secText by remember { mutableStateOf(faza.secunde.toString()) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("⚙️ ${i + 1}. ${faza.nume}", fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = secText,
                        onValueChange = { text ->
                            secText = text.filter { it.isDigit() }.take(5)
                            onSchimba(faze.map { if (it.nume == faza.nume) it.copy(secunde = secText.toIntOrNull() ?: 0) else it })
                        },
                        label = { Text("Sec", fontSize = 10.sp) },
                        isError = faza.secunde <= 0,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.width(82.dp)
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
                secundeNoi = if (faze.isEmpty() && secundePiesa > 0) secundePiesa.toString() else ""
            }) { Text("+ Adaugă fază", fontSize = 13.sp, color = Color(0xFF00695C), fontWeight = FontWeight.Bold) }
        } else {
            val listaNoua = adaugaFazaPiesa(faze, numeNou, secundeNoi.toIntOrNull() ?: 0)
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
                    onValueChange = { text -> secundeNoi = text.filter { it.isDigit() }.take(5) },
                    label = { Text("Sec", fontSize = 10.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(76.dp)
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
