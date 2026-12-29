package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class SculeUtilajeTest {
    private val repere = extindeRetetaCuFaze(
        listOf(mapOf("reperId" to "picior", "denumirePiesa" to "Picior", "atelierAsociat" to "Atelier1", "fazaPrelucrare" to "Găurire, Frezare"))
    )
    private val cnc = UtilajModel(
        id = "cnc", atelier = "Atelier1", fazeAsociate = listOf("Găurire", "Frezare"),
        durateOperareSecunde = mapOf("Găurire" to 36.0, "Frezare" to 72.0)
    )
    private val burghiu8 = SculaModel("b8", "Burghiu 8", listOf("picior__gaurire", "picior"), tintaOre = 3f, resetTimestamp = 100)
    private val burghiu10 = SculaModel("b10", "Burghiu 10", listOf("picior__gaurire"), tintaOre = 3f, resetTimestamp = 100)
    private fun raport(reper: String, buc: Int, ts: Long) =
        mapOf("articolId" to reper, "cantitateOk" to buc.toLong(), "timestamp" to ts, "atelier" to "Atelier1")

    @Test
    fun sculaAdunaOreleDinToateFazeleEi() {
        val rap = listOf(raport("picior__gaurire", 100, 200), raport("picior", 100, 200), raport("picior", 500, 50))
        val ore = listOf(burghiu8, burghiu10).associate { it.id to oreScula(cnc, it, repere, rap) }
        assertEquals(3f, ore["b8"]!!, 0.001f)
        assertEquals(1f, ore["b10"]!!, 0.001f)
        assertEquals(listOf(burghiu8), sculeDeSchimbat(listOf(burghiu10, burghiu8), ore))
    }

    @Test
    fun schimbareaUneiSculeNuOReseteazaPeCealalta() {
        val rap = listOf(raport("picior__gaurire", 100, 200))
        assertEquals(0f, oreScula(cnc, burghiu8.copy(resetTimestamp = 200), repere, rap), 0.001f)
        assertEquals(1f, oreScula(cnc, burghiu10, repere, rap), 0.001f)
    }

    @Test
    fun fazeleUtilajuluiApartSeparatCuTimpulLor() {
        assertEquals(
            listOf(LucrareUtilaj("picior", "Picior – Frezare", 72.0), LucrareUtilaj("picior__gaurire", "Picior – Găurire", 36.0)),
            lucrariUtilaj(cnc, repere)
        )
    }

    @Test
    fun citesteSculeleSalvate() {
        val salvat = mapOf("b8" to mapOf("nume" to "Burghiu 8", "lucrari" to listOf("picior__gaurire", "picior"), "tintaOre" to 3.0, "resetTimestamp" to 100L))
        assertEquals(listOf(burghiu8), citesteScule(salvat))
        assertEquals(emptyList<SculaModel>(), citesteScule(null))
    }
}
