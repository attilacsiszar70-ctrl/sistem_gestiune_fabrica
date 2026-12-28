package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GhidUtilizareTest {
    private fun titluri(user: Map<String, Any?>) = sectiuniGhid(user).map { it.titlu }

    @Test
    fun operatorulVedeDoarCeAreInMeniu() {
        val t = titluri(mapOf("functie" to "Operator", "drepturiAteliere" to mapOf("Atelier1" to true)))
        assertTrue("RAPORTARE PRODUCȚIE" in t && "HARTA UTILAJELOR" in t && "FIȘA MEA ZILNICĂ" in t)
        assertFalse("LANSARE PLANURI" in t || "DREPTURI OPERATORI" in t || "MENTENANȚA UTILAJELOR" in t)
    }

    @Test
    fun modulDoarCitireNuPrimesteInstructiuniDeModificare() {
        val t = titluri(mapOf("functie" to "ADMIN", "drepturiFerestre" to mapOf("doar_citire" to true, "responsabil_scule" to true)))
        assertFalse("RAPORTARE PRODUCȚIE" in t || "CONFIGURAREA HĂRȚII" in t || "SCULELE UTILAJELOR" in t)
    }

    @Test
    fun toateSectiunileAuPasiSiExemplu() {
        val drepturi = listOf("administrare_drepturi", "lansare_planuri", "retete_nomenclator", "rapoarte_analiza", "gestiune_cerneluri", "mentenanta_utilaje", "responsabil_scule")
        val sectiuni = sectiuniGhid(mapOf("functie" to "ADMIN", "drepturiFerestre" to drepturi.associateWith { true }))
        assertEquals(21, sectiuni.size)
        assertEquals(sectiuni.size, sectiuni.map { it.titlu }.distinct().size)
        assertTrue(sectiuni.all { it.pasi.isNotEmpty() && it.exemplu.isNotBlank() })
    }
}
