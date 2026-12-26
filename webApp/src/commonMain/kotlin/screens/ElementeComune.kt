package screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** O coloană pe telefon, două pe ecrane late. */
@Composable
internal fun <T> PeColoane(elemente: List<T>, continut: @Composable (T) -> Unit) {
    BoxWithConstraints {
        val coloane = if (maxWidth >= 720.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            elemente.chunked(coloane).forEach { rand ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    rand.forEach { Box(modifier = Modifier.weight(1f)) { continut(it) } }
                    repeat(coloane - rand.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Titlul unui ecran, cu butonul de întoarcere la panou. */
@Composable
internal fun AntetEcran(titlu: String, descriere: String, onInapoi: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titlu, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
            Text(descriere, fontSize = 13.sp, color = Color(0xFF5C636A))
        }
        OutlinedButton(onClick = onInapoi) { Text("Înapoi") }
    }
}
