package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lista de pornire pentru utilajele la care nu s-a definit încă una proprie. */
val CHECKLIST_EXEMPLU = listOf(
    "Verificat nivel ulei",
    "Verificat rulmenți",
    "Gresat / uns piese mobile",
    "Verificat curele și transmisie",
    "Curățat utilaj și filtre",
    "Verificat dispozitive de siguranță"
)

private const val MAX_VERIFICARI = 30

/** Lista salvată pe utilaj; dacă lipsește se folosește exemplul, iar o listă golită rămâne goală. */
fun citesteChecklist(valoare: Any?): List<String> =
    (valoare as? List<*>)?.map { it.toString().trim() }?.filter { it.isNotEmpty() }?.distinct() ?: CHECKLIST_EXEMPLU

/** Verificările bifate și nebifate, în ordinea din listă; bifele unor verificări șterse nu contează. */
fun imparteChecklist(checklist: List<String>, bifate: List<String>): Pair<List<String>, List<String>> = checklist.partition { it in bifate }

/** Lista cu [verificare] adăugată sau null dacă textul e gol, există deja ori lista e plină. */
fun adaugaVerificare(checklist: List<String>, verificare: String): List<String>? {
    val text = verificare.trim()
    if (text.isEmpty() || checklist.size >= MAX_VERIFICARI || checklist.any { it.equals(text, ignoreCase = true) }) return null
    return checklist + text
}

@Composable
fun SectiuneChecklist(
    utilaj: UtilajModel,
    onBifeaza: (String, Boolean) -> Unit,
    onSchimbaLista: (List<String>) -> Unit
) {
    var modificaLista by remember { mutableStateOf(false) }
    var verificareNoua by remember { mutableStateOf("") }
    val checklist = utilaj.checklistMentenanta
    val (bifate, _) = imparteChecklist(checklist, utilaj.checklistBifate)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Checklist: ${bifate.size} din ${checklist.size}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (bifate.size == checklist.size) Color(0xFF2E7D32) else Color(0xFF37474F),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { modificaLista = !modificaLista }) { Text(if (modificaLista) "Gata" else "Modifică lista", fontSize = 12.sp) }
        }
        if (checklist.isEmpty()) Text("Nicio verificare în listă.", fontSize = 13.sp, color = Color.Gray)
        checklist.forEach { verificare ->
            val bifat = verificare in bifate
            Row(
                modifier = Modifier.fillMaxWidth().then(if (modificaLista) Modifier else Modifier.clickable { onBifeaza(verificare, !bifat) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!modificaLista) Checkbox(checked = bifat, onCheckedChange = { onBifeaza(verificare, it) })
                Text(verificare, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (modificaLista) {
                    IconButton(onClick = { onSchimbaLista(checklist - verificare) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Șterge $verificare", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (modificaLista) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = verificareNoua,
                    onValueChange = { verificareNoua = it.take(80) },
                    label = { Text("Verificare nouă") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                val listaNoua = adaugaVerificare(checklist, verificareNoua)
                IconButton(
                    onClick = { listaNoua?.let { onSchimbaLista(it); verificareNoua = "" } },
                    enabled = listaNoua != null
                ) { Icon(Icons.Default.Add, contentDescription = "Adaugă verificarea") }
            }
        }
    }
}
