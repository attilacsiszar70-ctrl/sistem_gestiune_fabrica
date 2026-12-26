package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** O intrare din meniul principal; [ecran] este ruta deschisă la apăsare. */
data class OptiuneMeniu(
    val ecran: String,
    val titlu: String,
    val descriere: String,
    val pictograma: ImageVector
)

internal val VerdeMeniu = Color(0xFF1B5E20)
private val VerdeMeniuDeschis = Color(0xFFE8F5E9)
private val ConturMeniu = Color(0xFFDEE2E6)

/** Grup de opțiuni într-un singur card. Nu afișează nimic dacă utilizatorul nu are acces la nicio opțiune. */
@Composable
fun SectiuneMeniu(titlu: String, optiuni: List<OptiuneMeniu>, onDeschide: (String) -> Unit) {
    if (optiuni.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = titlu,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF495057),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, ConturMeniu)
        ) {
            optiuni.forEachIndexed { index, optiune ->
                if (index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(start = 76.dp), color = ConturMeniu)
                }
                RandMeniu(optiune) { onDeschide(optiune.ecran) }
            }
        }
    }
}

@Composable
private fun RandMeniu(optiune: OptiuneMeniu, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(VerdeMeniuDeschis, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(optiune.pictograma, contentDescription = null, tint = VerdeMeniu, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(optiune.titlu, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
            Text(optiune.descriere, fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF5C636A))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF868E96),
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Iconița de cont din antet: setările de afișare și deconectarea, ca să nu ocupe loc pe panou. */
@Composable
fun MeniuCont(onDeconectare: () -> Unit) {
    var deschis by remember { mutableStateOf(false) }
    var dimensiuneDeschisa by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { deschis = true }) {
            Icon(Icons.Filled.AccountCircle, contentDescription = "Cont și setări", tint = VerdeMeniu, modifier = Modifier.size(32.dp))
        }
        DropdownMenu(expanded = deschis, onDismissRequest = { deschis = false }, containerColor = Color.White) {
            DropdownMenuItem(
                text = { Text("Dimensiune afișare", fontSize = 15.sp, color = Color(0xFF212529)) },
                leadingIcon = { Icon(Icons.Filled.FormatSize, contentDescription = null, tint = VerdeMeniu) },
                onClick = { deschis = false; dimensiuneDeschisa = true }
            )
            HorizontalDivider(color = ConturMeniu)
            DropdownMenuItem(
                text = { Text("Deconectare", fontSize = 15.sp, color = Color(0xFFC53030)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color(0xFFC53030)) },
                onClick = { deschis = false; onDeconectare() }
            )
        }
    }
    if (dimensiuneDeschisa) DialogDimensiuneAfisare(onInchide = { dimensiuneDeschisa = false })
}
