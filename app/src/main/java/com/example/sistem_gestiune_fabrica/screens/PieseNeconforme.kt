package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Piesele neconforme se salvează în raportul de producție, în câmpul "cantitateRebut" (același ca în aplicația web).
 * Nu intră pe raft și nici la realizat, dar materialul lor s-a consumat.
 */
fun cantitateNeconforma(raport: Map<String, Any>): Int = (raport["cantitateRebut"] as? Number)?.toInt() ?: 0

/** Bucățile pentru care s-a consumat material: conforme + neconforme. */
fun cantitateCuConsum(raport: Map<String, Any>): Int =
    ((raport["cantitateOk"] as? Number)?.toInt() ?: 0) + cantitateNeconforma(raport)

/** Procentul de neconforme raportat la realizat, ex. "2,5%"; gol dacă nu există încă realizat. */
fun textProcentNeconform(neconforme: Int, realizat: Int): String {
    if (neconforme <= 0 || realizat <= 0) return ""
    val procent = neconforme * 100.0 / realizat
    return if (procent < 0.1) "<0,1%" else String.format(Locale.US, "%.1f", procent).removeSuffix(".0").replace('.', ',') + "%"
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
