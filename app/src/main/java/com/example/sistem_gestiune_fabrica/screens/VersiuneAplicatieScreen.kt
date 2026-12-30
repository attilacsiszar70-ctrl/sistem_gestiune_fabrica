package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/** Versiunea aplicației Android și a site-ului; se schimbă împreună cu versionCode din app/build.gradle.kts. */
const val VERSIUNE_APLICATIE = 11

private val VerdeVersiune = Color(0xFF1B5E20)

/** Mesajul de eroare pentru datele introduse sau null dacă pot fi salvate. */
fun verificaVersiunea(numar: String, link: String): String? = when {
    (numar.trim().toIntOrNull() ?: 0) < 1 -> "Introduceți un număr întreg, de exemplu 6."
    !link.trim().startsWith("https://") || link.trim().any { it.isWhitespace() } -> "Linkul trebuie să înceapă cu https:// și să nu conțină spații."
    else -> null
}

/** Versiunea anunțată telefoanelor (setari_sistem/versiune_app). Doar pentru administratori. */
@Composable
fun VersiuneAplicatieScreen(firestore: FirebaseFirestore, onBackClick: () -> Unit) {
    val document = remember { firestore.collection("setari_sistem").document("versiune_app") }
    var versiuneAnuntata by remember { mutableStateOf<String?>(null) }
    var numar by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var mesaj by remember { mutableStateOf("") }
    var esteEroare by remember { mutableStateOf(false) }
    var seSalveaza by remember { mutableStateOf(false) }
    var cereConfirmare by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        document.get()
            .addOnSuccessListener { doc ->
                versiuneAnuntata = doc.getString("numar_versiune") ?: "–"
                numar = doc.getString("numar_versiune").orEmpty()
                link = doc.getString("url_download").orEmpty()
            }
            .addOnFailureListener { esteEroare = true; mesaj = "Versiunea nu a putut fi citită: ${it.message}" }
    }

    fun salveaza() {
        seSalveaza = true
        mesaj = ""
        val numarNou = numar.trim().toInt().toString()
        // Telefoanele citesc numărul ca text
        document.set(mapOf("numar_versiune" to numarNou, "url_download" to link.trim()), SetOptions.merge())
            .addOnSuccessListener {
                seSalveaza = false
                versiuneAnuntata = numarNou
                esteEroare = false
                mesaj = "Salvat. Telefoanele cu o versiune mai mică decât $numarNou primesc anunțul de actualizare."
            }
            .addOnFailureListener { seSalveaza = false; esteEroare = true; mesaj = "Nu s-a salvat: ${it.message}" }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text("Versiune aplicație", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = VerdeVersiune)
            Text("Anunțarea actualizării pe telefoane", fontSize = 13.sp, color = Color(0xFF5C636A))
        }
        Text("Versiunea anunțată acum: ${versiuneAnuntata ?: "se încarcă…"}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = numar, onValueChange = { numar = it }, label = { Text("Număr versiune") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("Link descărcare APK") }, modifier = Modifier.fillMaxWidth())
        Text("Urcați întâi APK-ul nou la linkul de mai sus, apoi schimbați numărul. Altfel telefoanele descarcă din nou versiunea veche.", fontSize = 13.sp, color = Color(0xFF5C636A))
        if (mesaj.isNotEmpty()) Text(mesaj, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (esteEroare) Color(0xFFC53030) else VerdeVersiune)
        Button(
            onClick = {
                val eroare = verificaVersiunea(numar, link)
                esteEroare = eroare != null
                mesaj = eroare.orEmpty()
                cereConfirmare = eroare == null
            },
            enabled = versiuneAnuntata != null && !seSalveaza,
            colors = ButtonDefaults.buttonColors(containerColor = VerdeVersiune),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text(if (seSalveaza) "Se salvează…" else "Salvează", fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = onBackClick, modifier = Modifier.fillMaxWidth()) { Text("Înapoi", color = VerdeVersiune) }
    }

    if (cereConfirmare) {
        AlertDialog(
            onDismissRequest = { cereConfirmare = false },
            title = { Text("Anunțați versiunea ${numar.trim()}?") },
            text = { Text("Versiunea anunțată acum este ${versiuneAnuntata}. Confirmați că APK-ul cu versiunea ${numar.trim()} este deja urcat la link.") },
            confirmButton = { TextButton(onClick = { cereConfirmare = false; salveaza() }) { Text("Da, anunță", color = VerdeVersiune) } },
            dismissButton = { TextButton(onClick = { cereConfirmare = false }) { Text("Anulează", color = VerdeVersiune) } }
        )
    }
}
