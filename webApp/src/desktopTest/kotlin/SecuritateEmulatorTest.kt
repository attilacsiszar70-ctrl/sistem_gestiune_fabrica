import EmulatoareLocale.api
import EmulatoareLocale.cont
import EmulatoareLocale.pornite
import EmulatoareLocale.pune
import EmulatoareLocale.user
import cont.*
import firebase.*
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class SecuritateEmulatorTest {
    @Test fun regulileSiConturile() {
        if (!pornite) return println("SARIT: fara emulatoare")
        EmulatoareLocale.goleste()
        val vechi = StocareSesiune.citeste()
        try { runBlocking {
            pune("utilizatori_sistem/sefa", user("Administrator", "Sefa")); cont("sefa", "1111")
            pune("utilizatori_sistem/ion", user("Operator", "ion")); cont("ion", "2222")
            pune("utilizatori_sistem/vizitator", user("Operator", "vizitator", """"doar_citire":{"booleanValue":true}""")); cont("vizitator", "3333")
            pune("stocuri_faze/x", """{"stocDisponibil":{"integerValue":"5"}}""")
            pune("comenzi_productie/m", """{"stare":{"stringValue":"In Lucru"}}""")
            pune("setari_sistem/versiune_app", """{"numar_versiune":{"stringValue":"6"}}""")
            val scriere = listOf(Scriere("stocuri_faze", "x", incrementuri = mapOf("stocDisponibil" to 1L)))

            // Fără conectare: nimic în afară de versiunea aplicației
            val strain = api()
            assertNotNull(strain.getDocument("setari_sistem", "versiune_app"))
            for (c in listOf("stocuri_faze", "utilizatori_sistem", "conturi", "autentificare", "comenzi_productie")) assertTrue(strain.getCollection(c).isEmpty(), c)
            assertEquals(RezultatScriere.EROARE, strain.scrieAtomic(scriere))
            // Un cont creat de un străin nu primește acces
            strain.conturi.creeaza("strain@x.invalid", "parola-lunga"); strain.conturi.conecteaza("strain@x.invalid", "parola-lunga")
            assertTrue(strain.getCollection("stocuri_faze").isEmpty())
            assertEquals(RezultatScriere.EROARE, strain.scrieAtomic(listOf(Scriere("conturi", strain.conturi.sesiune!!.uid, mapOf("utilizator" to "sefa")))))

            // PIN greșit / utilizator inexistent
            assertEquals("Utilizator sau PIN incorect.", assertFailsWith<EroareAutentificare> { autentifica(api(), "ion", "9999", false) }.message)
            assertEquals("Utilizator sau PIN incorect.", assertFailsWith<EroareAutentificare> { autentifica(api(), "nimeni", "2222", false) }.message)

            // Operator: citește și raportează, nu umblă la comenzi, drepturi sau conturi
            val ion = api()
            assertEquals("ion", autentifica(ion, " ION ", "2222", false)["idDoc"])
            assertEquals(1, ion.getCollection("stocuri_faze").size)
            assertEquals(3, ion.getCollection("utilizatori_sistem").size)
            assertEquals(RezultatScriere.OK, ion.scrieAtomic((1..12).map { Scriere("istoric_productie", "r$it", mapOf("a" to 1)) } + scriere))
            for (s in listOf(Scriere("comenzi_productie", "m", mapOf("stare" to "x")), Scriere("utilizatori_sistem", "ion", mapOf("functie" to "ADMIN")),
                Scriere("setari_sistem", "versiune_app", mapOf("url_download" to "x")), Scriere("autentificare", "sefa", mapOf("email" to "x")), Scriere("alta", "x", mapOf("a" to 1))))
                assertEquals(RezultatScriere.EROARE, ion.scrieAtomic(listOf(s)), s.colectie)

            // Doar citire
            val viz = api(); autentifica(viz, "vizitator", "3333", false)
            assertEquals(1, viz.getCollection("stocuri_faze").size)
            assertEquals(RezultatScriere.EROARE, viz.scrieAtomic(scriere))

            // Administratorul: cont nou, PIN schimbat, ștergere
            val sefa = api(); autentifica(sefa, "sefa", "1111", true)
            assertEquals("sefa", reiaSesiunea(api())!!["idDoc"])
            assertEquals(RezultatScriere.OK, sefa.scrieAtomic(listOf(Scriere("comenzi_productie", "m", mapOf("stare" to "y")))))
            assertEquals(RezultatScriere.EROARE, sefa.scrieAtomic(listOf(Scriere("utilizatori_sistem", "ion", mapOf("pin" to "2222")))))
            assertNull(creeazaUtilizator(sefa, "Ana.Pop", "4444", mapOf("functie" to "Operator")))
            assertEquals("Există deja un utilizator cu acest nume.", creeazaUtilizator(sefa, "ana.pop", "5555", emptyMap()))
            val ana = api()
            val docAna = autentifica(ana, "ana.pop", "4444", false)
            assertNull(schimbaPin(sefa, docAna, "7777"))
            assertTrue(ana.getCollection("stocuri_faze").isEmpty(), "sesiunea veche trebuie oprită")
            assertFailsWith<EroareAutentificare> { autentifica(api(), "ana.pop", "4444", false) }
            val docNou = autentifica(ana, "ana.pop", "7777", false)
            assertTrue(stergeUtilizator(sefa, docNou))
            assertTrue(ana.getCollection("stocuri_faze").isEmpty())
            deconecteaza(sefa); assertNull(StocareSesiune.citeste())
            println("SECURITATE OK")
        } } finally { StocareSesiune.scrie(vechi) }
    }
}
