package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
internal val ConturMeniu = Color(0xFFDEE2E6)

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

/** Iconița de cont din antet, cu deconectarea. */
@Composable
fun MeniuCont(onDeconectare: () -> Unit) {
    var deschis by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { deschis = true }) {
            Icon(Icons.Filled.AccountCircle, contentDescription = "Cont și setări", tint = VerdeMeniu, modifier = Modifier.size(32.dp))
        }
        DropdownMenu(expanded = deschis, onDismissRequest = { deschis = false }, containerColor = Color.White) {
            DropdownMenuItem(
                text = { Text("Deconectare", fontSize = 15.sp, color = Color(0xFFC53030)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color(0xFFC53030)) },
                onClick = { deschis = false; onDeconectare() }
            )
        }
    }
}

@Composable
fun CardSectorProgres(
    titlu: String,
    descriere: String,
    pictograma: ImageVector,
    procent: Float,
    textStoc: String,
    areDreptApasare: Boolean,
    onClick: () -> Unit
) {
    val accent = if (areDreptApasare) Color(0xFF1B5E20) else Color(0xFF6C757D)
    val procentSigur = if (procent.isNaN()) 0f else procent
    Card(
        onClick = onClick,
        enabled = areDreptApasare,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White, disabledContainerColor = Color.White),
        border = BorderStroke(1.dp, if (areDreptApasare) Color(0xFF2E7D32) else Color(0xFFDEE2E6))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(if (areDreptApasare) Color(0xFFE8F5E9) else Color(0xFFF1F3F5), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(pictograma, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = titlu, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                Text(text = descriere, fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFF5C636A))
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = textStoc, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                CircularProgressIndicator(
                    progress = { procentSigur },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 5.dp,
                    trackColor = Color(0xFFE9ECEF),
                    color = accent
                )
                Text(text = "${(procentSigur * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }
    }
}
