package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FazePiesaTest {
    private val faze = listOf(FazaPiesa("Găurire", 36.0), FazaPiesa("Frezare", 72.0))
    private val cnc = UtilajModel(
        id = "cnc", atelier = "Atelier1", pieseAsociate = listOf("picior"),
        durateOperareSecunde = mapOf("picior" to 108.0), fazePiese = mapOf("picior" to faze)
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
            listOf(LucrareUtilaj("picior||Găurire", "Picior – Găurire", 36.0), LucrareUtilaj("picior||Frezare", "Picior – Frezare", 72.0)),
            lucrariUtilaj(cnc, repere)
        )
    }

    @Test
    fun adaugareSiCitire() {
        assertNull(adaugaFazaPiesa(faze, " găurire ", 10.0))
        assertNull(adaugaFazaPiesa(faze, "Șlefuire", 0.0))
        assertEquals(3, adaugaFazaPiesa(faze, "Șlefuire", 10.0)!!.size)
        val salvat = mapOf("picior" to faze.map { mapOf("nume" to it.nume, "secunde" to it.secunde.toLong()) }, "gol" to emptyList<Any>())
        assertEquals(mapOf("picior" to faze), citesteFazePiese(salvat))
    }

    @Test
    fun secundeCuZecimale() {
        assertEquals(3.2, citesteSecunde("3.2")!!, 0.0)
        assertEquals(3.2, citesteSecunde("3,2")!!, 0.0)
        assertEquals(3.0, citesteSecunde("3,")!!, 0.0)
        assertNull(citesteSecunde(""))
        assertNull(citesteSecunde(","))
        assertEquals("3,25", filtreazaSecunde("3,2,59s"))
        assertEquals("60", formatSecunde(60.0))
        assertEquals("0", formatSecunde(0.0))
        assertEquals("3.2", formatSecunde(3.2).replace(',', '.'))
        assertEquals(4.3, rotunjesteSecunde(3.2 + 1.1), 0.0)
        assertEquals(listOf(FazaPiesa("UV", 3.2)), citesteFazePiese(mapOf("p" to listOf(mapOf("nume" to "UV", "secunde" to 3.2))))["p"])
        // 4500 bucăți × 3,2 secunde = 4 ore
        val utilaj = citesteUtilaj("cnc", mapOf("atelier" to "Atelier1", "pieseAsociate" to listOf("picior"), "durateOperareSecunde" to mapOf("picior" to 3.2)))
        assertEquals(4f, oreDeLaMentenanta(utilaj, repere, listOf(raportari[0] + ("cantitateOk" to 4500L))), 0.001f)
    }
}
