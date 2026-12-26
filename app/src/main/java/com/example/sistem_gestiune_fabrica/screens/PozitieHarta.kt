package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Coordonatele X/Y salvate sunt pixelii telefonului de referință (420 dpi), pe care a fost așezată harta. Pe orice alt
 * ecran sau pe web se convertesc cu densitatea lui, ca pozițiile să rămână în aceeași proporție cu mărimea cardurilor.
 */
private const val DENSITATE_REFERINTA = 2.625f

/** Câți pixeli ai ecranului curent înseamnă o unitate X/Y de pe hartă. */
fun pixeliPeUnitate(densitate: Float): Float = densitate / DENSITATE_REFERINTA

/** Poziția după mutare, în unități întregi și fără să iasă din hartă în stânga sau sus. */
fun pozitieMutata(pozitie: Offset, miscarePixeli: Offset, densitate: Float): Offset {
    val noua = pozitie + miscarePixeli / pixeliPeUnitate(densitate)
    return Offset(noua.x.coerceAtLeast(0f), noua.y.coerceAtLeast(0f))
}

/** Așază un utilaj sau un atelier exact la X/Y-ul lui și, dacă e permis, îl lasă mutat cu degetul sau cu mouse-ul. */
@Composable
fun Modifier.asezatPeHarta(
    id: String,
    posX: Float,
    posY: Float,
    latime: Float,
    inaltime: Float,
    sePoateMuta: Boolean,
    onMutat: (Float, Float) -> Unit
): Modifier {
    val densitate = LocalDensity.current.density
    // Doar cât ține mutarea; în rest cardul stă la poziția salvată
    var inMutare by remember(id) { mutableStateOf<Offset?>(null) }
    val salvata by rememberUpdatedState(Offset(posX, posY))
    val salveaza by rememberUpdatedState(onMutat)
    return this
        .offset {
            val p = (inMutare ?: salvata) * pixeliPeUnitate(densitate)
            IntOffset(p.x.roundToInt(), p.y.roundToInt())
        }
        // Un card mai mare decât ecranul își păstrează mărimea setată
        .wrapContentSize(Alignment.TopStart, unbounded = true)
        .size(latime.dp, inaltime.dp)
        .then(if (!sePoateMuta) Modifier else Modifier.pointerInput(id, densitate) {
            detectDragGestures(
                onDragStart = { inMutare = salvata },
                onDrag = { change, miscare ->
                    change.consume()
                    inMutare = pozitieMutata(inMutare ?: salvata, miscare, densitate)
                },
                onDragEnd = {
                    inMutare?.let { salveaza(it.x.roundToInt().toFloat(), it.y.roundToInt().toFloat()) }
                    inMutare = null
                },
                onDragCancel = { inMutare = null }
            )
        })
}
