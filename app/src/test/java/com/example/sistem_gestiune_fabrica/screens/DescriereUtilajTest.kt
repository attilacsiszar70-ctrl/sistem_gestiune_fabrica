package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class DescriereUtilajTest {
    @Test
    fun descriereaSeCitesteDinFirestore() {
        assertEquals("Freză 5 axe", citesteUtilaj("u", mapOf("descriere" to "Freză 5 axe")).descriere)
    }

    @Test
    fun utilajeleVechiRamanFaraDescriere() {
        assertEquals("", citesteUtilaj("u", emptyMap()).descriere)
    }

    @Test
    fun descriereaEsteLangaUtilajInRaportulDeMentenanta() {
        val utilaje = listOf(UtilajModel(id = "1", cod = "CNC", descriere = "Freză 5 axe"), UtilajModel(id = "2", cod = "UV"))
        val situatie = tabeleMentenanta(utilaje, emptyMap(), emptyList()).first()
        assertEquals(listOf("Utilaj", "Descriere"), situatie.coloane.take(2).map { it.first })
        assertEquals(listOf(listOf("CNC", "Freză 5 axe"), listOf("UV", "–")), situatie.randuri.map { r -> r.take(2).map { it.first } })
    }

    @Test
    fun coloaneleOcupaExactLatimeaPaginii() {
        (tabeleMentenanta(emptyList(), emptyMap(), emptyList()) + tabeleScule(emptyList(), emptyList())).forEach { tabel ->
            assertEquals(tabel.titlu, 547f, tabel.coloane.map { it.second }.sum(), 0.01f)
        }
    }
}
