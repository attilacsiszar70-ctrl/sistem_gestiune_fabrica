package screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Procentul de neconforme raportat la realizat, ex. "2,5%"; gol dacă nu există încă realizat. */
fun textProcentNeconform(neconforme: Int, realizat: Int): String {
    if (neconforme <= 0 || realizat <= 0) return ""
    val zecimi = (neconforme * 1000.0 / realizat).roundToInt()
    return when {
        zecimi < 1 -> "<0,1%"
        zecimi % 10 == 0 -> "${zecimi / 10}%"
        else -> "${zecimi / 10},${zecimi % 10}%"
    }
}

/** „Neconforme: X buc” cu procentul din realizat scris mic alături. Nu afișează nimic dacă nu sunt neconforme. */
@Composable
fun TextNeconforme(neconforme: Int, realizat: Int, modifier: Modifier = Modifier) {
    if (neconforme <= 0) return
    val procent = textProcentNeconform(neconforme, realizat)
    Text(
        text = buildAnnotatedString {
            append("Neconforme: $neconforme buc")
            if (procent.isNotEmpty()) withStyle(SpanStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal)) { append("  ($procent)") }
        },
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFFC53030),
        modifier = modifier
    )
}
