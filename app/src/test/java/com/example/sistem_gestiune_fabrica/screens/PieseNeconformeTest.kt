package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PieseNeconformeTest {
    @Test
    fun raportVechiFaraNeconforme() {
        val raport = mapOf<String, Any>("cantitateOk" to 50L)
        assertEquals(0, cantitateNeconforma(raport))
        assertEquals(50, cantitateCuConsum(raport))
    }

    @Test
    fun neconformeleConsumaMaterial() {
        val raport = mapOf<String, Any>("cantitateOk" to 50L, "cantitateRebut" to 3L)
        assertEquals(3, cantitateNeconforma(raport))
        assertEquals(53, cantitateCuConsum(raport))
    }

    @Test
    fun raportDoarCuNeconforme() {
        assertEquals(4, cantitateCuConsum(mapOf("cantitateOk" to 0L, "cantitateRebut" to 4L)))
    }

    @Test
    fun procentulEsteDinRealizat() {
        assertEquals("5%", textProcentNeconform(5, 100))
        assertEquals("2,5%", textProcentNeconform(5, 200))
        assertEquals("<0,1%", textProcentNeconform(1, 5000))
        assertEquals("", textProcentNeconform(3, 0))
        assertEquals("", textProcentNeconform(0, 100))
    }
}
