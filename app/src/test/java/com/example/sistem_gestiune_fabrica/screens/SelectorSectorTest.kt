package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class SelectorSectorTest {
    @Test
    fun numeleSectorului() {
        assertEquals("Atelier 0 – Prelucrare", numeSector("Atelier0"))
        assertEquals("Atelier 3 – Finisaj și vopsitorie", numeSector("atelier3"))
        assertEquals("Niciun sector", numeSector(""))
        assertEquals("Hala veche", numeSector("Hala veche"))
    }
}
