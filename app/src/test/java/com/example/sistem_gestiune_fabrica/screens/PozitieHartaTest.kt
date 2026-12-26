package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class PozitieHartaTest {
    @Test
    fun distantaFataDeMarimeaCarduluiEsteAceeasiPeOriceEcran() {
        // Card de 200 dp la stânga, vecinul la X = 621: spațiul dintre ele, în dp, nu depinde de ecran
        listOf(1f, 1.25f, 2f, 2.625f, 3.5f).forEach { densitate ->
            val spatiuDp = (621f * pixeliPeUnitate(densitate) - 200f * densitate) / densitate
            assertEquals(621f / 2.625f - 200f, spatiuDp, 0.01f)
        }
        // Pe telefonul de referință harta rămâne exact cum a fost așezată
        assertEquals(1f, pixeliPeUnitate(2.625f), 0.0001f)
    }

    @Test
    fun mutareaUrmaresteDegetulSiNuIeseDinHarta() {
        assertEquals(Offset(100f + 262.5f, 50f), pozitieMutata(Offset(100f, 50f), Offset(100f, 0f), 1f))
        assertEquals(Offset(0f, 60f), pozitieMutata(Offset(100f, 50f), Offset(-500f, 10f), 2.625f))
    }
}
