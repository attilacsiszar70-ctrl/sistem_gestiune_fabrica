package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.pow
import kotlin.math.roundToInt

const val PAS_ZOOM = 1.25f

/** Mărirea hărții și deplasarea ei față de centrul zonei vizibile. */
data class VedereHarta(val zoom: Float = 1f, val deplasare: Offset = Offset.Zero) {
    /** Mărește cu [factor], păstrând pe loc ce se află la [punct], măsurat din centrul zonei vizibile. */
    fun marita(factor: Float, punct: Offset = Offset.Zero): VedereHarta {
        val nou = (zoom * factor).coerceIn(0.4f, 2.5f)
        return VedereHarta(nou, punct - (punct - deplasare) * (nou / zoom))
    }
}

/** Rotița mouse-ului (sau două degete pe touchpad) mărește și micșorează harta în locul unde este cursorul. */
@Composable
fun Modifier.zoomCuRotita(onZoom: (factor: Float, punct: Offset) -> Unit): Modifier {
    val zoom by rememberUpdatedState(onZoom)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                // Harta primește rotița înaintea cardurilor de sub cursor
                val eveniment = awaitPointerEvent(PointerEventPass.Initial)
                val cursor = eveniment.changes.firstOrNull() ?: continue
                if (eveniment.type != PointerEventType.Scroll || cursor.scrollDelta.y == 0f) continue
                // Browserele trimit valori foarte diferite pentru aceeași mișcare a rotiței
                val pas = -cursor.scrollDelta.y.coerceIn(-1f, 1f)
                zoom(1.15f.pow(pas), cursor.position - Offset(size.width / 2f, size.height / 2f))
                eveniment.changes.forEach { it.consume() }
            }
        }
    }
}

/** Butoanele de pe hartă; apăsarea procentului revine la mărimea inițială. */
@Composable
fun ButoaneZoom(zoom: Float, onZoom: (Float) -> Unit, onInitial: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.background(Color.White, RoundedCornerShape(10.dp)).border(1.dp, Color(0xFF90A4AE), RoundedCornerShape(10.dp))) {
        ButonZoom("+", 24, "Mărește harta") { onZoom(PAS_ZOOM) }
        ButonZoom("${(zoom * 100).roundToInt()}%", 12, "Revino la mărimea inițială", onInitial)
        ButonZoom("−", 24, "Micșorează harta") { onZoom(1 / PAS_ZOOM) }
    }
}

@Composable
private fun ButonZoom(text: String, marime: Int, descriere: String, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(48.dp).height(44.dp).clickable(onClickLabel = descriere, onClick = onClick)) {
        Text(text, fontSize = marime.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00695C), maxLines = 1)
    }
}
