package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FazePiesaTest {
    private val faze = listOf(FazaPiesa("Găurire", 36), FazaPiesa("Frezare", 72))
    private val cnc = UtilajModel(
        id = "cnc", atelier = "Atelier1", pieseAsociate = listOf("picior"),
        durateOperareSecunde = mapOf("picior" to 108), fazePiese = mapOf("picior" to faze)
    )
    private val repere = listOf(mapOf("reperId" to "picior", "denumirePiesa" to "Picior", "atelierAsociat" to "Atelier1"))
    private val raportari = listOf(mapOf("articolId" to "picior", "cantitateOk" to 100L, "timestamp" to 10L, "atelier" to "Atelier1"))
    private fun ore(vararg lucrari: String) = oreScula(cnc, SculaModel("s", "Burghiu", lucrari.toList(), 5f, 0L), repere, raportari)

    @Test
    fun sculaNumaraDoarFazeleAleseAlePiesei() {
        assertEquals(1f, ore("picior||Găurire"), 0.001f)
        assertEquals(3f, ore("picior||Găurire", "picior||Frezare"), 0.001f)
        assertEquals(0f, ore("picior||Fază ștearsă"), 0.001f)
        // Contorul de mentenanță folosește suma fazelor
        assertEquals(3f, oreDeLaMentenanta(cnc, repere, raportari), 0.001f)
    }

    @Test
    fun sculaPusaPeToataPiesaPrimesteToateFazele() {
        val scula = SculaModel("s", "Burghiu", listOf("picior"), 5f, 0L)
        assertEquals(setOf("picior||Găurire", "picior||Frezare"), lucrariScula(cnc, scula))
        assertEquals(3f, ore("picior"), 0.001f)
    }

    @Test
    fun fazelePieseiAparSeparatLaScule() {
        assertEquals(
            listOf(LucrareUtilaj("picior||Găurire", "Picior – Găurire", 36), LucrareUtilaj("picior||Frezare", "Picior – Frezare", 72)),
            lucrariUtilaj(cnc, repere)
        )
    }

    @Test
    fun adaugareSiCitire() {
        assertNull(adaugaFazaPiesa(faze, " găurire ", 10))
        assertNull(adaugaFazaPiesa(faze, "Șlefuire", 0))
        assertEquals(3, adaugaFazaPiesa(faze, "Șlefuire", 10)!!.size)
        val salvat = mapOf("picior" to faze.map { mapOf("nume" to it.nume, "secunde" to it.secunde.toLong()) }, "gol" to emptyList<Any>())
        assertEquals(mapOf("picior" to faze), citesteFazePiese(salvat))
    }
}
