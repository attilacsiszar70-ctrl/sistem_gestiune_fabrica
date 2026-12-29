package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MentenantaUtilajeTest {
    private val cnc = UtilajModel(id = "cnc", atelier = "Atelier1", pieseAsociate = listOf("spatar"), durateOperareSecunde = mapOf("spatar" to 10.0))
    private fun raport(reper: String, buc: Int, ts: Long, atelier: String = "Atelier1") =
        mapOf("articolId" to reper, "cantitateOk" to buc.toLong(), "timestamp" to ts, "atelier" to atelier)
    private val spatar = mapOf("reperId" to "spatar", "atelierAsociat" to "Atelier1")

    @Test
    fun adunaDoarPieseleUtilajuluiDinAtelierulLui() {
        val rap = listOf(raport("spatar", 360, 100), raport("spatar", 360, 200), raport("spatar", 999, 200, "Atelier0"), raport("picior", 999, 200))
        // Aceeași piesă în două rețete nu dublează orele
        assertEquals(2f, oreDeLaMentenanta(cnc, listOf(spatar, spatar), rap), 0.001f)
        // Produsul scos din Nomenclator nu șterge orele deja lucrate
        assertEquals(2f, oreDeLaMentenanta(cnc, emptyList(), rap), 0.001f)
    }

    @Test
    fun dupaResetareNumaraDoarRaportarileNoi() {
        val rap = listOf(raport("spatar", 360, 100), raport("spatar", 720, 300))
        assertEquals(2f, oreDeLaMentenanta(cnc.copy(mentenantaResetTimestamp = 200), listOf(spatar), rap), 0.001f)
        assertEquals(0f, oreDeLaMentenanta(cnc.copy(mentenantaResetTimestamp = 300), listOf(spatar), rap), 0.001f)
    }

    @Test
    fun piesaAtasataDinAltAtelierSeNumaraDinAtelierulEi() {
        val flat = cnc.copy(pieseAsociate = listOf("spatar", "traversa_white"), durateOperareSecunde = mapOf("spatar" to 10.0, "traversa_white" to 60.0))
        val traversa = mapOf("reperId" to "traversa_white", "atelierAsociat" to "Atelier3")
        val spatarBrut = mapOf("reperId" to "spatar", "atelierAsociat" to "Atelier0")
        val repere = listOf(spatar, spatarBrut, traversa)
        val rap = listOf(raport("traversa_white", 60, 100, "Atelier3"), raport("spatar", 360, 100), raport("spatar", 999, 100, "Atelier0"))

        // Traversa există doar în Atelier3; spătarul e și în Atelier1, deci bucățile brute din Atelier0 nu se adună
        assertEquals(setOf("traversa_white"), cuPieseDinAlteAteliere(flat, repere).pieseAltAtelier)
        assertEquals(2f, oreDeLaMentenanta(flat, repere, rap), 0.001f)
        assertEquals(1f, oreScula(flat, SculaModel(id = "s", nume = "Burghiu", lucrari = listOf("traversa_white")), repere, rap), 0.001f)
        // O piesă neatașată din alt atelier nu ajunge pe utilaj
        assertFalse(reperApartineUtilajului(cuPieseDinAlteAteliere(cnc, repere), traversa))
    }

    @Test
    fun utilajulDeFazaNumaraDoarFazaLui() {
        val uv = UtilajModel(id = "uv", atelier = "Atelier3", fazeAsociate = listOf("UV"), durateOperareSecunde = mapOf("UV" to 36.0))
        val repere = extindeRetetaCuFaze(listOf(mapOf("reperId" to "sezut", "atelierAsociat" to "Atelier3", "fazaPrelucrare" to "Pulverizat, UV")))
        assertFalse(reperApartineUtilajului(uv, repere[0]))
        assertTrue(reperApartineUtilajului(uv, repere[1]))
        val rap = listOf(raport("sezut__pulverizat", 100, 1, "Atelier3"), raport("sezut", 100, 2, "Atelier3"))
        assertEquals(1f, oreDeLaMentenanta(uv, repere, rap), 0.001f)
    }
}
