package com.example.sistem_gestiune_fabrica

import com.example.sistem_gestiune_fabrica.screens.extindeRetetaCuFaze
import com.example.sistem_gestiune_fabrica.screens.idReperFaza
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FazeSuccesiveTest {
    private fun piesa(atelier: String, faze: String) = mapOf(
        "reperId" to "sezut", "denumirePiesa" to "Sezut white", "atelierAsociat" to atelier,
        "cantitateNecesara" to 1L, "fazaPrelucrare" to faze, "subansambluDestinatie" to "",
        "consumabileList" to listOf(mapOf("numeConsumabil" to "Lac"))
    )

    @Test
    fun fiecareFazaDevinePiesaLegataDeCeaAnterioara() {
        val r = extindeRetetaCuFaze(listOf(piesa("Atelier3", "Grund, Pulverizat, UV")))
        assertEquals(listOf("sezut__grund", "sezut__pulverizat", "sezut"), r.map { it["reperId"] })
        assertEquals(listOf(null, "sezut__grund", "sezut__pulverizat"), r.map { it["fazaAnterioaraId"] })
        assertEquals("Sezut white – UV", r.last()["denumirePiesa"])
        assertEquals("sezut__pulverizat", r[0]["subansambluDestinatie"])
        assertEquals("", r.last()["subansambluDestinatie"])
    }

    @Test
    fun consumabileleRamanDoarLaUltimaFaza() {
        val r = extindeRetetaCuFaze(listOf(piesa("Atelier3", "Pulverizat, UV")))
        assertFalse(r[0].containsKey("consumabileList"))
        assertEquals(1, (r[1]["consumabileList"] as List<*>).size)
    }

    @Test
    fun fazeleSeImpartInToateAtelierele() {
        listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4").forEach { atelier ->
            val r = extindeRetetaCuFaze(listOf(piesa(atelier, "Frezare; Gaurire")))
            assertEquals(listOf("sezut__frezare", "sezut"), r.map { it["reperId"] })
            assertEquals(listOf(1, 2), r.map { it["ordineFaza"] })
            assertEquals(listOf(atelier, atelier), r.map { it["atelierAsociat"] })
        }
    }

    @Test
    fun pieseleCuCelMultOFazaRamanNeschimbate() {
        val reteta = listOf(piesa("Atelier3", "Faza finala"), piesa("Atelier3", ""), piesa("Atelier0", "Faza finala"))
        assertEquals(reteta, extindeRetetaCuFaze(reteta))
        assertNull(extindeRetetaCuFaze(reteta)[0]["fazaAnterioaraId"])
        assertEquals(emptyList<Any>(), extindeRetetaCuFaze(null))
    }

    @Test
    fun codulFazeiNuContineDiacriticeSauSpatii() {
        assertEquals("sezut__slefuire-fina", idReperFaza("sezut", " Șlefuire fină "))
    }
}
