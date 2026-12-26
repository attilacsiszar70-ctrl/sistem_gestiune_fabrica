package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class InfoReperTest {
    private fun comanda(produs: String, vararg piese: Pair<String, String>) = mapOf<String, Any>(
        "modelNume" to produs,
        "retetaBOM" to piese.map { (id, nume) -> mapOf("reperId" to id, "denumirePiesa" to nume) }
    )

    @Test
    fun denumireaSiToateProduselePiesei() {
        val info = infoRepere(listOf(
            comanda("TONSTAD OAK 5", "spatar_5" to "Spatar", "surub" to "Șurub"),
            comanda("TONSTAD OAK 49", "spatar_49" to "Spatar", "surub" to "Șurub"),
            comanda("TONSTAD OAK 49", "spatar_49" to "Spatar")
        ))
        assertEquals(InfoReper("Spatar", "TONSTAD OAK 5"), info["spatar_5"])
        assertEquals(InfoReper("Spatar", "TONSTAD OAK 49"), info["spatar_49"])
        assertEquals(InfoReper("Șurub", "TONSTAD OAK 5, TONSTAD OAK 49"), info["surub"])
    }

    @Test
    fun codulApareDoarLaPieseIdentice() {
        val info = infoRepere(listOf(comanda("SCAUN", "p1" to "Picior", "p2" to "Picior", "x" to "")))
        assertEquals("Picior (p1)", info["p1"]!!.denumire)
        assertEquals("Picior (p2)", info["p2"]!!.denumire)
        assertEquals("x", info["x"]!!.denumire)
    }
}
