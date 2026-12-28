package screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cont.EroareAutentificare
import cont.autentifica
import firebase.FirestoreRestApi
import kotlinx.coroutines.launch

@Composable
fun WebLoginScreen(api: FirestoreRestApi, versiune: Int, onLoginSuccess: (userData: Map<String, Any?>) -> Unit) {
    val domeniu = rememberCoroutineScope()
    var utilizator by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var tineMinte by remember { mutableStateOf(false) }
    var eroare by remember { mutableStateOf("") }
    var seIncarca by remember { mutableStateOf(false) }

    fun conecteaza() {
        if (seIncarca) return
        if (utilizator.isBlank() || pin.isBlank()) {
            eroare = "Introduceți utilizatorul și codul PIN!"
            return
        }
        seIncarca = true
        eroare = ""
        domeniu.launch {
            try {
                onLoginSuccess(autentifica(api, utilizator, pin, tineMinte))
            } catch (e: EroareAutentificare) {
                eroare = e.message.orEmpty()
                pin = ""
            }
            seIncarca = false
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("SISTEM INTEGRAT FABRICĂ", fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
            Text("Versiune curentă sistem v$versiune", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = utilizator,
                onValueChange = { utilizator = it },
                label = { Text("Utilizator") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it },
                label = { Text("Cod PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { conecteaza() }),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = tineMinte, onCheckedChange = { tineMinte = it })
                Text("Ține-mă minte", fontSize = 14.sp)
            }
            if (eroare.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(eroare, color = Color(0xFFD32F2F), fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { conecteaza() }, enabled = !seIncarca, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                if (seIncarca) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                else Text("AUTENTIFICARE SYSTEM", fontWeight = FontWeight.Bold)
            }
        }
    }
}
