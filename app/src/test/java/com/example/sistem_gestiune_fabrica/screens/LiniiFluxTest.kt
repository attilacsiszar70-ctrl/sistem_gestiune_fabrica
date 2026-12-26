package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiniiFluxTest {
    private val a = UtilajModel(id = "A", posX = 0f, posY = 0f, latime = 100f, inaltime = 50f)
    private val b = UtilajModel(id = "B", posX = 600f, posY = 0f, latime = 100f, inaltime = 50f)
    private val c = UtilajModel(id = "C", posX = 0f, posY = 400f, latime = 100f, inaltime = 50f)

    private fun conn(din: String, spre: String, faza: String = "", reper: String = "") =
        ConexiuneFlux(id = "$din$spre$faza", fromUtilajId = din, toUtilajId = spre, fazaNume = faza, reperId = reper, descriere = "")

    @Test
    fun sageataMergeDeLaMargineLaMargine() {
        // Densitate 2: cardul de 100x50 dp are 200x100 px, iar pozițiile se convertesc în aceeași proporție
        val k = pixeliPeUnitate(2f)
        val orizontala = legaturiFlux(listOf(conn("A", "B")), listOf(a, b, c), emptyMap(), 2f).single()
        assertEquals(200f, orizontala.start.x, 0.01f)
        assertEquals(600f * k, orizontala.sfarsit.x, 0.01f)
        assertEquals(50f, orizontala.sfarsit.y, 0.01f)
        val verticala = legaturiFlux(listOf(conn("A", "C")), listOf(a, b, c), emptyMap(), 2f).single()
        assertEquals(100f, verticala.start.y, 0.01f)
        assertEquals(400f * k, verticala.sfarsit.y, 0.01f)
    }

    @Test
    fun fazeleDintreAceleasiUtilajeSuntToateInEticheta() {
        val conexiuni = listOf(conn("A", "B", "Frezare", "R1"), conn("A", "B", "Găurire"))
        val leg = legaturiFlux(conexiuni, listOf(a, b), mapOf("R1" to "Spătar"), 2f).single()
        assertEquals("Frezare • Spătar, Găurire", leg.eticheta)
    }

    @Test
    fun dusIntorsNuSeSuprapunSiUtilajulLipsaEIgnorat() {
        val leg = legaturiFlux(listOf(conn("A", "B"), conn("B", "A"), conn("A", "X")), listOf(a, b), emptyMap(), 2f)
        assertEquals(2, leg.size)
        assertTrue(leg[0].start.y != leg[1].start.y)
    }
}
