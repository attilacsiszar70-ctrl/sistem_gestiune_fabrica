package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataLansareTest {
    private fun lot(stare: String, cantitate: Long, lansare: Long? = 1000L) =
        mapOf("stare" to stare, "cantitateScaune" to cantitate, "timestampLansare" to lansare)

    @Test
    fun suplimentareaPastreazaLotulActiv() {
        assertTrue(esteSuplimentare(lot("In Lucru", 50)))
        assertFalse(esteSuplimentare(lot("In Lucru", 0)))
        assertFalse(esteSuplimentare(lot("In Asteptare", 50)))
        assertFalse(esteSuplimentare(lot("Finalizata", 50)))
    }

    @Test
    fun modificareaNuReseteazaRealizatul() {
        assertFalse(incepeLotNou(lot("In Lucru", 50), "In Lucru"))
        assertFalse(incepeLotNou(lot("In Asteptare", 50), "In Lucru")) // pauză
        assertFalse(incepeLotNou(lot("Finalizata", 50), "In Asteptare"))
        assertTrue(incepeLotNou(lot("Finalizata", 50), "In Lucru"))
        assertTrue(incepeLotNou(lot("In Asteptare", 0), "In Lucru")) // lot șters
        assertTrue(incepeLotNou(lot("In Lucru", 50, null), "In Lucru"))
    }

    @Test
    fun dataSeCitesteLaOraRomaniei() {
        assertEquals(1796076000000L, citesteDataLansare("01.12.2026"))
        assertEquals("01.12.2026", textDataLansare(1796076000000L))
        assertEquals("29.02.2028", textDataLansare(citesteDataLansare(" 29.2.2028 ")!!))
        listOf("", "31.02.2026", "01.13.2026", "1.12", "ab.12.2026", "01.12.26").forEach { assertNull(it, citesteDataLansare(it)) }
    }
}
