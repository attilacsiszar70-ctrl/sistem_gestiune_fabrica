package com.example.sistem_gestiune_fabrica.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarLucruTest {
    private fun zi(data: String) = citesteDataLansare(data)!!
    private val cnc = UtilajModel(id = "cnc", numarSchimburi = 2, orePerSchimb = 8f)
    // Vineri 25 liber, sâmbătă 26 un schimb, luni 21 trei schimburi
    private val calendar = mapOf("2026-12-25" to 0, "2026-12-26" to 1, "2026-12-21" to 3)
    private val saptamana = intervalFisa(PerioadaFisa.SAPTAMANA, zi("23.12.2026"))

    @Test
    fun calendarulInlocuiesteSchimburileUtilajului() {
        val n = PROGRAM_NORMAL
        val program = programZile(calendar, saptamana, zi("29.12.2026"))
        assertEquals(listOf(3, n, n, n, 0, 1, 0), program)
        assertEquals((3 + 2 + 2 + 2 + 0 + 1) * 8f, oreDisponibile(cnc, program), 0.01f)
        assertEquals(80f, oreDisponibile(cnc, programZile(emptyMap(), saptamana, zi("29.12.2026"))), 0.01f)
        assertEquals(listOf(3, n), programZile(calendar, saptamana, zi("22.12.2026")))
    }

    @Test
    fun raportulTineContDeCalendar() {
        val acum = zi("29.12.2026")
        val r = calculeazaAcoperire(listOf(cnc), emptyList(), emptyList(), PerioadaFisa.SAPTAMANA, saptamana, acum, CalendarLucru(calendar))
        assertEquals(listOf(24f, 16f, 16f, 16f, 0f, 8f, 0f), r.single().parti.map { it.disponibile })
        val tabele = tabeleAcoperire(r, PerioadaFisa.SAPTAMANA, saptamana, acum, CalendarLucru(calendar)) { 0 }
        assertTrue(tabele[0].titlu, tabele[0].titlu.endsWith("5 ZILE LUCRĂTOARE"))
        assertEquals(listOf("3 schimburi", "Nu se lucrează", "1 schimb"), tabele.last().randuri.map { it[2].first })
    }

    @Test
    fun citireDinBazaDeDate() {
        assertEquals(CalendarLucru(mapOf("2026-12-25" to 0, "2026-12-26" to 3)), citesteCalendarLucru(mapOf("zile" to mapOf("2026-12-25" to 0L, "2026-12-26" to 3L, "2026-12-27" to 9L, "x" to "y"))))
        assertEquals(CalendarLucru(), citesteCalendarLucru(null))
        assertEquals(
            CalendarLucru(sectoare = mapOf("Atelier2" to mapOf("2026-12-23" to 0))),
            citesteCalendarLucru(mapOf("sectoare" to mapOf("Atelier2" to mapOf("2026-12-23" to 0L), "Atelier3" to emptyMap<String, Any>())))
        )
    }

    @Test
    fun montajLiberSiFinisajPeDouaSchimburi() {
        val c = CalendarLucru(calendar, mapOf(
            "Atelier2" to mapOf("2026-12-23" to 0, "2026-12-25" to 1), "Atelier3" to mapOf("2026-12-23" to 2), "Atelier0" to mapOf("2026-12-23" to 3)
        ))
        val acum = zi("29.12.2026")
        val utilaje = listOf("Atelier1", "Atelier2", "atelier3", "AtelierO").map { UtilajModel(id = it, cod = it, atelier = it, numarSchimburi = 1, orePerSchimb = 8f) }
        val r = calculeazaAcoperire(utilaje, emptyList(), emptyList(), PerioadaFisa.SAPTAMANA, saptamana, acum, c)
            .associate { it.utilaj.atelier to it.parti.map { p -> p.disponibile } }
        assertEquals(listOf(24f, 8f, 8f, 8f, 0f, 8f, 0f), r["Atelier1"]) // fără excepții: ca fabrica
        assertEquals(listOf(24f, 8f, 0f, 8f, 8f, 8f, 0f), r["Atelier2"])
        assertEquals(listOf(24f, 8f, 16f, 8f, 0f, 8f, 0f), r["atelier3"])
        assertEquals(24f, r["AtelierO"]!![2], 0f)
        val zile = tabeleAcoperire(emptyList(), PerioadaFisa.SAPTAMANA, saptamana, acum, c) { 0 }.last()
        assertEquals(7, zile.randuri.size)
        assertEquals(547f, zile.coloane.map { it.second }.sum(), 0.01f)
    }

    @Test
    fun salvareaScrieDoarZileleModificate() {
        val modificari = mapOf("Atelier2" to mapOf("2026-12-23" to 0, "2026-12-24" to PROGRAM_NORMAL), TOATA_FABRICA to emptyMap())
        // Fără "zile": o hartă goală ar șterge programul fabricii
        assertEquals(mapOf("sectoare" to mapOf("Atelier2" to mapOf("2026-12-23" to 0, "2026-12-24" to "STERGE"))), campuriCalendar(modificari, "STERGE"))
        assertEquals(mapOf("zile" to mapOf("2026-12-25" to 0)), campuriCalendar(mapOf(TOATA_FABRICA to mapOf("2026-12-25" to 0)), "STERGE"))
        val c = CalendarLucru(calendar, mapOf("Atelier2" to mapOf("2026-12-24" to 2))).cu(modificari)
        assertEquals(CalendarLucru(calendar, mapOf("Atelier2" to mapOf("2026-12-23" to 0))), c)
    }
}
