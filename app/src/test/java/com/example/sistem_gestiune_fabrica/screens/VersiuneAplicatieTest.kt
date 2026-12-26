package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VersiuneAplicatieTest {
    @Test fun accepta_doar_numar_intreg_si_link_https() {
        val link = "https://exemplu.ro/app.apk"
        assertNull(verificaVersiunea(" 6 ", " $link "))
        for (gresit in listOf("", "0", "-1", "6.0", "v6")) assertNotNull(gresit, verificaVersiunea(gresit, link))
        for (gresit in listOf("", "exemplu.ro", "https://a b")) assertNotNull(gresit, verificaVersiunea("6", gresit))
    }
}
