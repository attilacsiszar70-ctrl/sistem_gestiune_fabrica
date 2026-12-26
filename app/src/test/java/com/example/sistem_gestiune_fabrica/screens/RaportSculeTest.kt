package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RaportSculeTest {
    @Test
    fun celeMaiUzateSculeSuntPrimele() {
        val a = SculaModel("a", "Burghiu 8", tintaOre = 100f)
        val b = SculaModel("b", "Burghiu 10", tintaOre = 5f)
        val c = SculaModel("c", "Freză", tintaOre = 10f)
        val utilaje = listOf(
            SculeRaport(UtilajModel(id = "1", scule = listOf(a, b)), mapOf("a" to 50f, "b" to 6f), emptyList()),
            SculeRaport(UtilajModel(id = "2", scule = listOf(c)), mapOf("c" to 9f), emptyList())
        )
        assertEquals(listOf(b, c, a), sculeDupaUzura(utilaje).map { it.second })
    }

    @Test
    fun citesteSchimbareaSalvata() {
        val salvat = mapOf(
            "utilajNume" to "CNC", "sculaNume" to "Burghiu 8", "timestamp" to 10L, "oreLaSchimbare" to 5.5,
            "tintaOre" to 5.0, "numeOperator" to "Operator", "functie" to "Maistru"
        )
        assertEquals(SchimbareScula("CNC", "Burghiu 8", 10L, 5.5f, 5f, "Operator", "Maistru"), citesteSchimbareScula(salvat))
    }
}
