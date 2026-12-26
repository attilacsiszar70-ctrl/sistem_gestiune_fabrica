package com.example.sistem_gestiune_fabrica.screens

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.roundToInt

const val SCALARE_MINIMA = 70
const val SCALARE_MAXIMA = 130

/** Lățimea ecranului pe care a fost proiectată aplicația. */
private const val LATIME_REFERINTA_DP = 411

data class SetareScalare(val procent: Int = 100, val ignoraFontTelefon: Boolean = false)

/** Micșorează doar ecranele mai înguste decât cel de referință, în pași de 5%. */
fun scalareAutomata(latimeEcranDp: Int): Int {
    if (latimeEcranDp <= 0) return 100
    val procent = floor(latimeEcranDp * 100f / LATIME_REFERINTA_DP / 5f).toInt() * 5
    return if (latimeEcranDp >= LATIME_REFERINTA_DP) 100 else procent.coerceIn(SCALARE_MINIMA, 100)
}

/** Setarea se ține separat de datele de login, ca să nu se piardă la deconectare. */
object ScalareEcran {
    private fun prefs(context: Context) = context.getSharedPreferences("ScalareEcranPrefs", Context.MODE_PRIVATE)

    fun citeste(context: Context) = SetareScalare(
        procent = prefs(context).getInt("procent", 100).coerceIn(SCALARE_MINIMA, SCALARE_MAXIMA),
        ignoraFontTelefon = prefs(context).getBoolean("ignora_font", false)
    )

    fun salveaza(context: Context, setare: SetareScalare) {
        prefs(context).edit()
            .putInt("procent", setare.procent)
            .putBoolean("ignora_font", setare.ignoraFontTelefon)
            .commit() // sincron: activitatea se recreează imediat după salvare
    }

    /** Configurația care scalează toată activitatea (inclusiv dialoguri și meniuri) sau null dacă nu e nimic de schimbat. */
    fun configuratie(context: Context): Configuration? {
        val setare = citeste(context)
        val sistem = context.resources.configuration
        if (setare.procent == 100 && !setare.ignoraFontTelefon) return null
        return Configuration().apply {
            fontScale = if (setare.ignoraFontTelefon) 1f else sistem.fontScale
            densityDpi = (sistem.densityDpi * setare.procent / 100f).roundToInt()
        }
    }
}

@Composable
internal fun DialogDimensiuneAfisare(onInchide: () -> Unit) {
    val context = LocalContext.current
    val initial = remember { ScalareEcran.citeste(context) }
    // Valorile telefonului, neafectate de scalarea aplicației
    val sistem = remember { context.applicationContext.resources.configuration }
    var procent by remember { mutableStateOf(initial.procent) }
    var ignoraFont by remember { mutableStateOf(initial.ignoraFontTelefon) }

    AlertDialog(
        onDismissRequest = onInchide,
        containerColor = Color.White,
        titleContentColor = Color(0xFF212529),
        textContentColor = Color(0xFF212529),
        title = { Text("Dimensiune afișare", fontWeight = FontWeight.SemiBold, fontSize = 20.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Micșorați dacă textele se rup pe litere. Setarea este doar pentru acest telefon.", fontSize = 13.sp, color = Color(0xFF5C636A))
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedIconButton(
                        onClick = { procent = (procent - 5).coerceAtLeast(SCALARE_MINIMA) },
                        enabled = procent > SCALARE_MINIMA,
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = VerdeMeniu),
                        border = BorderStroke(1.dp, Color(0xFFDEE2E6))
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Micșorează")
                    }
                    Text("$procent%", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = VerdeMeniu)
                    OutlinedIconButton(
                        onClick = { procent = (procent + 5).coerceAtMost(SCALARE_MAXIMA) },
                        enabled = procent < SCALARE_MAXIMA,
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = VerdeMeniu),
                        border = BorderStroke(1.dp, Color(0xFFDEE2E6))
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Mărește")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { ignoraFont = !ignoraFont },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = ignoraFont,
                        onCheckedChange = { ignoraFont = it },
                        colors = CheckboxDefaults.colors(checkedColor = VerdeMeniu, checkmarkColor = Color.White)
                    )
                    Text("Ignoră mărimea fontului din setările telefonului", fontSize = 13.sp)
                }
                TextButton(onClick = { procent = scalareAutomata(sistem.screenWidthDp); ignoraFont = true }) {
                    Text("Potrivire automată", fontWeight = FontWeight.SemiBold, color = VerdeMeniu)
                }

                Text("Exemplu", fontSize = 12.sp, color = Color(0xFF5C636A))
                Spacer(modifier = Modifier.height(4.dp))
                val curenta = LocalDensity.current
                val densitatePreview = Density(
                    density = curenta.density * procent / initial.procent,
                    fontScale = if (ignoraFont) 1f else sistem.fontScale
                )
                CompositionLocalProvider(LocalDensity provides densitatePreview) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F3F5))) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("TONSTAD OAK 49", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF5C636A))
                                Text("Picior spate stanga", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF212529))
                            }
                            Text("2800 buc", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = VerdeMeniu)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = VerdeMeniu, contentColor = Color.White), onClick = {
                val noua = SetareScalare(procent, ignoraFont)
                onInchide()
                if (noua != initial) {
                    ScalareEcran.salveaza(context, noua)
                    (context as? Activity)?.recreate()
                }
            }) { Text("Aplică") }
        },
        dismissButton = { TextButton(onClick = onInchide) { Text("Anulează", color = Color(0xFF495057)) } }
    )
}
