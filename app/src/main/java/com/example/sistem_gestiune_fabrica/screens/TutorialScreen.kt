package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialScreen(
    userData: Map<String, Any>,
    onBackClick: () -> Unit
) {
    val numeUser = userData["nume"]?.toString() ?: "Utilizator"
    val functieUser = userData["functie"]?.toString() ?: "Operator"
    
    val context = LocalContext.current
    val sectiuni = remember(userData) { sectiuniGhid(userData) }
    var mesajEroare by remember { mutableStateOf("") }

    fun pdf(doarVizualizare: Boolean) {
        mesajEroare = ""
        try {
            exportaGhidPdf(context, "$numeUser ($functieUser)", sectiuni, doarVizualizare)
        } catch (e: Exception) {
            mesajEroare = "Eroare la generarea PDF: ${e.message}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F7FB))
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "📚 INSTRUCȚIUNI UTILIZARE",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF0D6EFD)
                )
                Text(
                    text = "Salut, $numeUser! ($functieUser)",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
        
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { pdf(doarVizualizare = true) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                Text("👁️ VEZI PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Button(onClick = { pdf(doarVizualizare = false) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                Text("📤 TRIMITE PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        if (mesajEroare.isNotEmpty()) {
            Text(mesajEroare, fontSize = 12.sp, color = Color(0xFFC62828), modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Conținut scrollabil
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card general
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "👋 BUN VENIT ÎN SISTEMUL DE GESTIUNE",
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        color = Color(0xFF0D6EFD)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Acest sistem vă ajută să gestionați producția, stocurile și trasabilitatea în fabrică. Mai jos găsiți instrucțiuni personalizate pentru rolul dumneavoastră.",
                        fontSize = 13.sp,
                        color = Color.DarkGray
                    )
                }
            }
            
            sectiuni.forEach { CardInstructiuni(it) }

            // Card suport
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "❓ NEVOI DE AJUTOR?",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = Color(0xFF0D47A1)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pentru întrebări sau probleme tehnice, contactați administratorul sistemului sau echipa IT.",
                        fontSize = 12.sp,
                        color = Color(0xFF0D47A1)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CardInstructiuni(sectiune: SectiuneGhid) {
    val culoare = Color(sectiune.culoare)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sectiune.pictograma,
                    fontSize = 24.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = sectiune.titlu,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = culoare
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            sectiune.pasi.forEachIndexed { index, instructiune ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${index + 1}.",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = culoare
                    )
                    Text(
                        text = instructiune,
                        fontSize = 12.sp,
                        color = Color.DarkGray,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (index < sectiune.pasi.size - 1) {
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(modifier = Modifier.fillMaxWidth().background(Color(0xFFE8F5E9), RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text("Exemplu", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF2E7D32))
                Text(sectiune.exemplu, fontSize = 12.sp, lineHeight = 17.sp, color = Color(0xFF37474F))
            }
        }
    }
}
