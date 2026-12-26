package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val FARA_SECTOR = "Niciun sector"

/** "Atelier0" -> "Atelier 0 – Prelucrare"; un nume necunoscut rămâne cum este salvat. */
fun numeSector(atelier: String): String {
    val cod = atelier.trim()
    if (cod.isEmpty()) return FARA_SECTOR
    val (codSector, nume) = SECTOARE_FABRICA.find { it.first.equals(cod, ignoreCase = true) } ?: return cod
    return "${codSector.replace("Atelier", "Atelier ")} – $nume"
}

/** Alegerea sectorului unui utilaj: cele cinci ateliere ale fabricii sau niciunul (""). */
@Composable
fun SelectorSector(atelier: String, onAlege: (String) -> Unit) {
    var deschis by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { deschis = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Sector: ${numeSector(atelier)} ▼", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(expanded = deschis, onDismissRequest = { deschis = false }) {
            (SECTOARE_FABRICA.map { it.first } + "").forEach { cod ->
                DropdownMenuItem(text = { Text(numeSector(cod)) }, onClick = { onAlege(cod); deschis = false })
            }
        }
    }
}
