package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RaportNeconformeTest {
    private fun raport(scaun: String, atelier: String, reper: String, ok: Long, nok: Long, motiv: String = "") = mapOf<String, Any>(
        "modelNumeScaun" to scaun, "atelier" to atelier, "articolId" to reper, "denumirePiesa" to "Piesa $reper",
        "cantitateOk" to ok, "cantitateRebut" to nok, "motivNeconform" to motiv
    )

    private val raportari = listOf(
        raport("Tonstad", "Atelier1", "picior", 50, 2, "Zgârieturi"),
        raport("Tonstad", "Atelier1", "picior", 48, 3, "zgârieturi "),
        raport("Tonstad", "Atelier1", "picior", 100, 0),
        raport("Tonstad", "Atelier1", "traversa", 40, 0),
        raport("Tonstad", "AtelierO", "sezut", 10, 1),
        raport("Rosentorp", "Atelier3", "spatar", 0, 9, "lac curs")
    )

    @Test
    fun grupeazaPeScaunAtelierSiReper() {
        val scaune = grupeazaNeconforme(raportari)
        assertEquals(listOf("ROSENTORP" to 9, "TONSTAD" to 6), scaune.map { it.scaun to it.neconforme })
        val tonstad = scaune[1]
        assertEquals(listOf("Atelier0", "Atelier1"), tonstad.ateliere.map { it.atelier })
        // Traversa nu are neconforme, deci nu apare; conformele piciorului includ și raportările fără neconforme
        val picior = tonstad.ateliere[1].repere.single()
        assertEquals(ReperNeconform("picior", "Piesa picior", 198, 5, listOf("zgârieturi" to 5)), picior)
        assertEquals(listOf("fără motiv" to 1), tonstad.ateliere[0].repere.single().motive)
    }

    @Test
    fun faraNeconformeRaportulEsteGol() {
        assertEquals(emptyList<ScaunNeconform>(), grupeazaNeconforme(listOf(raport("Tonstad", "Atelier1", "picior", 50, 0))))
    }

    @Test
    fun tabelelePdfAuLatimeaPaginiiSiToateRandurile() {
        val tabele = tabeleNeconforme(grupeazaNeconforme(raportari), "30 zile")
        assertEquals(listOf(3, 1, 2), tabele.map { it.randuri.size })
        tabele.forEach { t ->
            assertEquals(547f, t.coloane.map { it.second }.sum(), 0.01f)
            t.randuri.forEach { assertEquals(t.coloane.size, it.size) }
        }
    }
}
