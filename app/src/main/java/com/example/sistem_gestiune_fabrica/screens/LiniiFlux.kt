package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

private val CuloareFlux = Color(0xFF00796B)

/** O săgeată de pe hartă; start și sfarsit sunt pe marginile celor două carduri, în pixeli. */
data class SageataFlux(val start: Offset, val sfarsit: Offset, val eticheta: String)

/** Cât din drumul centru -> exterior, pe direcția dată, se află în interiorul cardului. */
private fun distantaPanaLaMargine(card: Rect, dir: Offset): Float = minOf(
    if (abs(dir.x) < 0.0001f) Float.MAX_VALUE else card.width / 2f / abs(dir.x),
    if (abs(dir.y) < 0.0001f) Float.MAX_VALUE else card.height / 2f / abs(dir.y)
)

/**
 * Săgețile dintre utilaje. Poziția utilajului este în unitățile hărții, iar dimensiunea în dp, de aceea e nevoie de densitate.
 * Conexiunile cu același sens între aceleași utilaje formează o singură săgeată, cu toate fazele în etichetă.
 */
fun legaturiFlux(
    conexiuni: List<ConexiuneFlux>,
    utilaje: List<UtilajModel>,
    denumiriRepere: Map<String, String>,
    densitate: Float
): List<SageataFlux> {
    val carduri = utilaje.associate {
        it.id to Rect(Offset(it.posX, it.posY) * pixeliPeUnitate(densitate), Size(it.latime * densitate, it.inaltime * densitate))
    }
    val grupuri = conexiuni.groupBy { it.fromUtilajId to it.toUtilajId }
    return grupuri.mapNotNull { (capete, lista) ->
        val sursa = carduri[capete.first] ?: return@mapNotNull null
        val destinatie = carduri[capete.second] ?: return@mapNotNull null
        val delta = destinatie.center - sursa.center
        val distanta = delta.getDistance()
        if (distanta < 1f) return@mapNotNull null
        val dir = delta / distanta

        var start = sursa.center + dir * distantaPanaLaMargine(sursa, dir)
        var sfarsit = destinatie.center - dir * distantaPanaLaMargine(destinatie, dir)
        // Carduri suprapuse: nu există spațiu între margini, legăm centrele
        if ((sfarsit - start).let { it.x * dir.x + it.y * dir.y } <= 0f) {
            start = sursa.center
            sfarsit = destinatie.center
        }
        // Flux dus-întors: cele două săgeți merg în paralel, nu una peste alta
        if ((capete.second to capete.first) in grupuri) {
            val lateral = Offset(-dir.y, dir.x) * (9f * densitate)
            start += lateral
            sfarsit += lateral
        }

        val eticheta = lista.map { conn ->
            val reper = denumiriRepere[conn.reperId] ?: conn.reperId
            listOf(conn.fazaNume, reper).filter { it.isNotBlank() }.joinToString(" • ")
        }.filter { it.isNotBlank() }.distinct().joinToString(", ")
        SageataFlux(start, sfarsit, eticheta)
    }
}

@Composable
fun LiniiFlux(legaturi: List<SageataFlux>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        legaturi.forEach { leg ->
            val delta = leg.sfarsit - leg.start
            val lungime = delta.getDistance()
            if (lungime < 1f) return@forEach
            val dir = delta / lungime
            val varf = minOf(12.dp.toPx(), lungime)
            val baza = leg.sfarsit - dir * varf
            val lateral = Offset(-dir.y, dir.x) * (varf * 0.6f)
            val sageata = Path().apply {
                moveTo(leg.sfarsit.x, leg.sfarsit.y)
                lineTo(baza.x + lateral.x, baza.y + lateral.y)
                lineTo(baza.x - lateral.x, baza.y - lateral.y)
                close()
            }
            // Contur alb, ca linia să se vadă pe orice culoare de atelier
            drawLine(Color.White, leg.start, baza, strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawPath(sageata, Color.White, style = Stroke(3.dp.toPx()))
            drawLine(CuloareFlux, leg.start, baza, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawPath(sageata, CuloareFlux)
        }
    }
}

@Composable
fun EticheteFlux(legaturi: List<SageataFlux>, modifier: Modifier = Modifier) {
    val masurator = rememberTextMeasurer()
    Canvas(modifier) {
        legaturi.filter { it.eticheta.isNotEmpty() }.forEach { leg ->
            val text = masurator.measure(
                text = leg.eticheta,
                style = TextStyle(color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2,
                constraints = Constraints(maxWidth = 120.dp.roundToPx())
            )
            val margine = Offset(5.dp.toPx(), 2.dp.toPx())
            val dimensiune = Size(text.size.width + 2 * margine.x, text.size.height + 2 * margine.y)
            val delta = leg.sfarsit - leg.start
            val lungime = delta.getDistance().coerceAtLeast(1f)
            val dir = delta / lungime
            val lungimeAcoperita = minOf(
                if (abs(dir.x) < 0.0001f) Float.MAX_VALUE else dimensiune.width / abs(dir.x),
                if (abs(dir.y) < 0.0001f) Float.MAX_VALUE else dimensiune.height / abs(dir.y)
            )
            // Săgeată scurtă (carduri apropiate): eticheta stă lângă ea, ca să nu o acopere
            val decalaj = if (lungimeAcoperita + 24.dp.toPx() <= lungime) Offset.Zero else {
                val lateral = Offset(-dir.y, dir.x).let { if (it.x < 0f) -it else it }
                lateral * ((abs(lateral.x) * dimensiune.width + abs(lateral.y) * dimensiune.height) / 2f + 9.dp.toPx())
            }
            val colt = (leg.start + leg.sfarsit) / 2f + decalaj - Offset(dimensiune.width / 2f, dimensiune.height / 2f)
            val raza = CornerRadius(6.dp.toPx())
            drawRoundRect(CuloareFlux, colt, dimensiune, raza)
            drawRoundRect(Color.White, colt, dimensiune, raza, style = Stroke(1.dp.toPx()))
            drawText(text, topLeft = colt + margine)
        }
    }
}
