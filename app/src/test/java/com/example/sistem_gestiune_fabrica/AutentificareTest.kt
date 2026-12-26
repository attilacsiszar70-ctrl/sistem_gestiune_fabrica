package com.example.sistem_gestiune_fabrica

import org.junit.Assert.assertEquals
import org.junit.Test

class AutentificareTest {
    /** Aceleași exemple ca în webApp (PanouTest.kt): numele trebuie să ducă la același cont pe telefon și pe web. */
    @Test
    fun numeleMergeCuSauFaraDiacritice() {
        assertEquals("ion", Autentificare.cheie(" ION "))
        assertEquals(listOf("catalina", "catalina", "stefan"), listOf("Cătălina", "catalina", "ȘTEFAN").map(Autentificare::cheie))
    }
}
