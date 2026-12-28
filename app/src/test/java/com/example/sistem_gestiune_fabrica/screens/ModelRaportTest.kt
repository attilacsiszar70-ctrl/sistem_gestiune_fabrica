package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRaportTest {
    private val vechi = mapOf("articolId" to "agregat_fata_5", "atelier" to "Atelier2", "cantitateOk" to 70L)

    @Test
    fun raportulVechiFaraModelSeNumaraLaReperulUnic() {
        assertTrue(raportDeLaModel(vechi, "oak_5", "Oak 5", reperUnic = true))
        assertFalse(raportDeLaModel(vechi, "oak_5", "Oak 5", reperUnic = false))
    }

    @Test
    fun raportulCuModelRamaneLaModelulLui() {
        assertTrue(raportDeLaModel(vechi + ("modelId" to "oak_5"), "oak_5", "Oak 5", false))
        assertTrue(raportDeLaModel(vechi + ("modelNumeScaun" to "OAK 5"), "oak_5", "Oak 5 (lot)", false))
        assertFalse(raportDeLaModel(vechi + ("modelId" to "oak_49"), "oak_5", "Oak 5", true))
        assertFalse(raportDeLaModel(vechi + ("modelNumeScaun" to "Oak 49"), "oak_5", "Oak 5", true))
    }

    @Test
    fun numaraDoarModeleleInLucru() {
        fun lot(id: String, stare: String, vararg repere: String) = mapOf(
            "modelId" to id, "stare" to stare,
            "retetaBOM" to repere.map { mapOf("reperId" to it, "atelierAsociat" to "Atelier2") }
        )
        val n = modelePeReper(listOf(lot("a", "In Lucru", "x", "comun"), lot("b", "In Lucru", "comun"), lot("c", "Finalizata", "x")))
        assertEquals(1, n["x" to "Atelier2"])
        assertEquals(2, n["comun" to "Atelier2"])
    }
}
