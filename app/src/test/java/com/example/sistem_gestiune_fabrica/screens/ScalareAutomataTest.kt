package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ScalareAutomataTest {
    @Test
    fun micsoreazaDoarEcraneleInguste() {
        assertEquals(100, scalareAutomata(411))
        assertEquals(100, scalareAutomata(800))
        assertEquals(85, scalareAutomata(360))
        assertEquals(75, scalareAutomata(320))
        assertEquals(SCALARE_MINIMA, scalareAutomata(200))
        assertEquals(100, scalareAutomata(0))
    }
}
