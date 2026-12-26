package screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import firebase.FirestoreRestApi

@Composable
fun WebDebugScreen(api: FirestoreRestApi) {
    var rawDocs by remember { mutableStateOf<List<Map<String, Any?>>>(emptyList()) }
    var eroare by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Se încarcă...") }

    LaunchedEffect(Unit) {
        try {
            val docs = api.getCollection("istoric_productie")
            rawDocs = docs
            statusText = "S-au găsit ${docs.size} documente în 'istoric_productie'"
        } catch (e: Exception) {
            eroare = e.message ?: "Eroare necunoscută"
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF1E1E1E)).padding(16.dp)) {
        Text(statusText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        if (eroare.isNotEmpty()) Text("EROARE: $eroare", color = Color.Red)
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(rawDocs) { doc ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("ID: ${doc["idDoc"]}", color = Color.Yellow, fontSize = 12.sp)
                        Text("articolId: '${doc["articolId"]}'", color = Color.White, fontSize = 12.sp)
                        Text("cantitateOk: ${doc["cantitateOk"]}", color = Color(0xFF4CAF50), fontSize = 12.sp)
                        Text("atelier: '${doc["atelier"]}'", color = Color.LightGray, fontSize = 12.sp)
                        Text("denumirePiesa: '${doc["denumirePiesa"]}'", color = Color.LightGray, fontSize = 12.sp)
                        Text("modelId / model: '${doc["modelId"]}' / '${doc["modelNumeScaun"]}'", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
