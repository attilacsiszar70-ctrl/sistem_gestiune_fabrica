package com.example.sistem_gestiune_fabrica.screens

/** O secțiune din instrucțiuni; același text apare pe ecran și în PDF. */
data class SectiuneGhid(
    val titlu: String,
    val pictograma: String, // doar pe ecran
    val culoare: Long,
    val pasi: List<String>,
    val exemplu: String
)

private fun bifa(drepturi: Any?, cheie: String) = (drepturi as? Map<*, *>)?.get(cheie)?.toString() == "true"

/** Instrucțiunile pentru ecranele pe care utilizatorul le are în meniu. */
fun sectiuniGhid(userData: Map<String, Any?>): List<SectiuneGhid> {
    val functie = (userData["functie"]?.toString() ?: "").uppercase()
    val drepturi = userData["drepturiFerestre"]
    val sectoare = userData["drepturiAteliere"]
    val sef = functie.contains("ADMIN") || functie.contains("MAISTRU")
    val admin = bifa(drepturi, "administrare_drepturi")
    val doarCitire = bifa(drepturi, "doar_citire")
    val areSector = sef || listOf("Atelier0", "AtelierO", "Atelier1", "Atelier2", "Atelier3", "Atelier4").any { bifa(sectoare, it) }

    return buildList {
        add(SectiuneGhid(
            "PRIMII PAȘI", "👋", 0xFF0D6EFD,
            listOf(
                "Conectați-vă cu numele de utilizator și PIN-ul primit de la administrator. Nu dați PIN-ul altcuiva: raportările se salvează pe numele dumneavoastră.",
                "Pe ecranul principal vedeți produsul în lucru, progresul fiecărui atelier și, mai jos, meniul.",
                "În meniu apar doar ecranele la care aveți drept. Dacă lipsește unul, cereți-l administratorului.",
                "Din iconița de cont, sus, schimbați „Dimensiune afișare” sau vă deconectați."
            ),
            "Textul este prea mic pe telefon: apăsați iconița de cont, apoi „Dimensiune afișare” și alegeți o dimensiune mai mare."
        ))
        if (areSector && !doarCitire) add(SectiuneGhid(
            "RAPORTARE PRODUCȚIE", "📝", 0xFF00695C,
            listOf(
                "Pe ecranul principal, apăsați cardul atelierului în care lucrați.",
                "Găsiți piesa cu filtrul de produs sau cu „Caută reperul”.",
                "Apăsați „+” pe cardul piesei.",
                "Scrieți bucățile bune la „Conforme” și pe cele greșite la „Neconforme”. La neconforme puteți scrie și motivul.",
                "Apăsați „CONFIRMĂ”. Piesele neconforme nu intră la realizat, dar materialul lor se scade din stoc.",
                "Dacă ați greșit, coborâți la „Istoricul Raportărilor tale” și folosiți „Corectează” sau „Șterge”. Stocul se recalculează."
            ),
            "Ținta este 200 de bucăți și sunt deja 120 realizate. Raportați 50 conforme și 2 neconforme, cu motivul „zgârieturi”. Cardul arată: realizat 170, rămas 30, adică 85%."
        ))
        if (areSector && !doarCitire) add(SectiuneGhid(
            "PIESE CU MAI MULTE FAZE", "🔁", 0xFF5E35B1,
            listOf(
                "O piesă cu faze succesive are un card și un stoc pentru fiecare fază.",
                "Raportați la faza pe care ați lucrat-o, în ordinea fazelor.",
                "La faza următoare, textul „Se scade din” arată câte bucăți sunt pe raft de la faza dinainte."
            ),
            "La „Frezare CNC” sunt 80 de bucăți pe raft. Raportați 30 conforme la „Șlefuire”: la frezare rămân 50, iar la șlefuire intră 30."
        ))
        if (sef || admin || bifa(drepturi, "sarcini_maistri")) add(SectiuneGhid(
            "SARCINI MAIȘTRI", "✅", 0xFF455A64,
            listOf(
                "Deschideți „Sarcini maiștri” ca să vedeți ce piese trebuie lucrate întâi.",
                "Culoarea arată cât este acoperit din țintă: roșu sub 25%, portocaliu sub 50%, galben sub 100%, verde complet.",
                "Folosiți butoanele de culoare ca să afișați doar o categorie."
            ),
            "Ținta este de 200 de bucăți și sunt disponibile 40, adică 20%. Sarcina apare cu roșu și trebuie lucrată prima."
        ))
        if (bifa(drepturi, "lansare_planuri")) add(SectiuneGhid(
            "LANSARE PLANURI", "🚀", 0xFF1976D2,
            listOf(
                "Deschideți „Lansare planuri” și alegeți scaunul.",
                "Scrieți cantitatea și apăsați „LANSEAZĂ PRODUCȚIA LOTULUI”.",
                "Dacă scaunul este deja în lucru, cantitatea scrisă se adaugă la lotul activ, iar ce s-a realizat până atunci se păstrează.",
                "Din listă, „Modifică” schimbă cantitatea totală sau starea lotului, iar „Șterge” îl scoate de pe linie.",
                "„Realizat” numără rapoartele de la data lansării. Dacă lipsesc bucăți, corectați data din „Modifică”."
            ),
            "Un scaun are 4 picioare. Lansați 50 de scaune, deci ținta este de 200 de picioare. Adăugați apoi 20 de scaune: lotul devine 70, iar ținta 280 de picioare."
        ))
        add(SectiuneGhid(
            "HARTA UTILAJELOR", "🗺️", 0xFF00838F,
            listOf(
                "Deschideți „Hartă utilaje”. Alegeți produsul și perioada: „Azi”, „Săpt.”, „Lună” sau o zi din calendar.",
                "„Prod” arată bucățile raportate în perioada aleasă, de la lansarea comenzii, față de țintă.",
                "„Acoperire” arată orele lucrate față de orele disponibile ale utilajului în zilele lucrătoare din perioada aleasă.",
                "Iconița de informații de pe card deschide descrierea completă a utilajului.",
                "Măriți sau micșorați harta cu „+” și „−” din colț, cu două degete sau, pe calculator, cu rotița mouse-ului. Apăsați procentul ca să reveniți la mărimea inițială. Trageți de o zonă liberă ca să mutați harta.",
                "„RAPORT ACOPERIRE” face un PDF pe săptămâna sau luna aleasă, cu orele disponibile, acoperite și neacoperite ale fiecărui utilaj. Pentru perioada în curs se socotește doar până azi.",
                "„Calendar de activitate”, de pe panoul principal, arată zilele libere și cele cu 1, 2 sau 3 schimburi. O zi nesetată este normală: de luni până vineri fiecare utilaj lucrează cu schimburile lui, iar în weekend este liber. Programul se pune pentru toată fabrica sau doar pentru un sector, de exemplu Montaj liber și Finisaj pe 2 schimburi. Doar administratorul poate modifica zilele.",
                "„RAPORT MENTENANȚĂ” și „RAPORT SCULE” trimit raportul PDF, iar „VEZI” de lângă fiecare îl deschide direct."
            ),
            "Utilajul lucrează 90 de secunde pe bucată și are un schimb de 8 ore. Azi s-au raportat 240 de bucăți: 240 × 90 secunde = 6 ore, deci acoperirea este 6h / 8h = 75%."
        ))
        if (functie.contains("ADMIN") && !doarCitire) add(SectiuneGhid(
            "CONFIGURAREA HĂRȚII", "⚙️", 0xFF37474F,
            listOf(
                "Verificați ca butonul de sus să fie pe „Edit”, nu pe „Read-Only”.",
                "Adăugați ateliere și utilaje cu butoanele „+” de sus, apoi trageți-le la locul lor.",
                "Creionul de pe card schimbă numele, codul, descrierea, dimensiunea, schimburile, sectorul și poza.",
                "Apăsați pe card ca să atașați piese sau faze și timpul lor, în secunde pe bucată (se pot scrie și zecimale, de exemplu 3,2). Fără timp, orele nu se pot calcula.",
                "Cu „Conectare”, apăsați utilajul sursă și apoi destinația, ca să trasați fluxul dintre ele."
            ),
            "Pentru CNC-01 scrieți la descriere „Freză 5 axe, masă 3000 × 1500 mm”, puneți 2 schimburi a câte 8 ore și atașați piesa „Picior față” cu 90 de secunde. Capacitatea pe zi devine 16 ore."
        ))
        if (!doarCitire && bifa(drepturi, "mentenanta_utilaje")) add(SectiuneGhid(
            "MENTENANȚA UTILAJELOR", "🔧", 0xFFE65100,
            listOf(
                "Pe harta utilajelor, apăsați rândul „Ment” de pe cardul utilajului.",
                "Scrieți la câte ore se face mentenanța și apăsați „Salvează intervalul”.",
                "Bifați verificările făcute, apoi apăsați „Mentenanță făcută – resetează”. Contorul pornește de la 0.",
                "Raportul PDF păstrează data, orele, persoana și verificările, inclusiv cele nebifate."
            ),
            "Intervalul este de 200 de ore. De la 160 de ore, raportul arată „În curând”. La 200 de ore arată „SCADENTĂ”, iar pe hartă numele utilajului devine portocaliu."
        ))
        if (!doarCitire && bifa(drepturi, "responsabil_scule")) add(SectiuneGhid(
            "SCULELE UTILAJELOR", "🛠️", 0xFF6D4C41,
            listOf(
                "Pe harta utilajelor, apăsați eticheta de scule de pe card. Puteți modifica doar sculele din sectoarele dumneavoastră.",
                "Cu „Adaugă sculă” scrieți numele, după câte ore se schimbă și fazele la care lucrează.",
                "Când scula ajunge la țintă, apare avertizarea „Scule de schimbat și dus la ascuțit”.",
                "După schimbare apăsați „Am schimbat scula”. Orele pornesc de la 0, iar schimbarea intră în istoric."
            ),
            "„Burghiu 8” are ținta de 10 ore și lucrează 45 de secunde pe bucată. După 800 de bucăți raportate (800 × 45 secunde = 10 ore) trebuie schimbat."
        ))
        add(SectiuneGhid(
            "TRASABILITATE", "🔀", 0xFFC62828,
            listOf(
                "Deschideți „Trasabilitate” ca să urmăriți produsul prin toate atelierele, până la ambalare.",
                "Apăsați pe o piesă ca să vedeți stocul de pe raft, fazele și cât a rămas de produs.",
                "„GÂTUIRE CRITICĂ IDENTIFICATĂ” arată piesa care ține producția pe loc.",
                "„EXPORT PDF A4” vă lasă să deschideți sau să trimiteți raportul."
            ),
            "Pentru un lot de 100 de scaune sunt gata toate piesele, în afară de traverse, unde sunt 10. Traversa apare ca gâtuire, deci ea trebuie lucrată prima."
        ))
        add(SectiuneGhid(
            "INVENTARIERE STOCURI", "📦", 0xFF00796B,
            buildList {
                add("Deschideți „Inventariere stocuri” și filtrați după atelier și model.")
                if (!doarCitire) {
                    add("Apăsați „Propune Ajustare” la piesa numărată și scrieți zona sau paletul.")
                    add("Alegeți „+ Adaugă zonă/palet” ca să adunați la stoc sau „= Stoc total absolut” ca să înlocuiți stocul.")
                    add("Apăsați „Trimite Propunere”. Atenție: stocul se schimbă imediat.")
                }
                add("Pentru numărare, în „FIȘĂ INVENTAR / PDF” scoateți „FORMULAR DE INVENTARIERE”: fiecare atelier are foaia lui, cu reperele grupate pe scaune și stocul actual. Reperele folosite la mai multe scaune sunt la sfârșit, la „Repere comune”. Scrieți cu pixul fiecare palet în căsuța lui (câte 10 în Zona A și Zona B), apoi totalul zonei și totalul general.")
                add("În „FIȘĂ INVENTAR / PDF” alegeți operatorul, sectorul și perioada, apoi „VEZI PDF” sau „TRIMITE PDF”.")
            },
            if (doarCitire) "Vreți fișa Atelierului 1 pe luna aceasta: alegeți sectorul, apoi „LUNĂ” și „VEZI PDF”."
            else "Stocul arată 100 și găsiți încă 30 pe Paletul 2. Cu „+ Adaugă zonă/palet” și 30, stocul devine 130. Cu „= Stoc total absolut” și 30, stocul ar deveni 30."
        ))
        if (sef || admin || bifa(drepturi, "gestiune_consumabile")) add(SectiuneGhid(
            "CONSUMABILE ȘI AUXILIARE", "🧪", 0xFF558B2F,
            listOf(
                "La „Intrări” scrieți materialul, cantitatea și unitatea, apoi salvați intrarea în depozit.",
                "Consumul se scade automat la raportarea producției, după norma din rețetă.",
                "„Corectează” schimbă stocul după ce ați numărat. O intrare greșită se anulează din istoricul intrărilor.",
                "„Săpt.” și „Lunar” arată consumul, iar „EXPORTĂ PDF” face raportul de stoc."
            ),
            "Aveți 40 kg de Aracet D3 și intră 25 kg, deci 65 kg. Norma este de 0,05 kg pe bucată: la 200 de bucăți raportate se scad 10 kg și rămân 55 kg."
        ))
        if (bifa(drepturi, "gestiune_cerneluri")) add(SectiuneGhid(
            "CERNELURI IMPRIMARE", "🎨", 0xFF9C27B0,
            listOf(
                "Deschideți „Cerneluri imprimare”. Barele arată stocul pentru Cyan, Magenta, Yellow și Black.",
                "Scrieți cantitatea sub culoarea dorită.",
                "Apăsați „INTRARE” când primiți cerneală sau „IEȘIRE” când o folosiți.",
                "Mișcările apar în „ISTORIC TRANZACȚII”."
            ),
            "Cyan are stoc 12. Scrieți 5 și apăsați „INTRARE”: stocul devine 17. Folosiți apoi 3 și apăsați „IEȘIRE”: rămân 14."
        ))
        add(SectiuneGhid(
            if (sef || admin) "FIȘĂ ZILNICĂ OPERATORI" else "FIȘA MEA ZILNICĂ", "📑", 0xFF1565C0,
            buildList {
                add("Deschideți fișa zilnică din „Rapoarte și analiză”. Se deschide pe ziua de azi.")
                add("Schimbați ziua cu „ZIUA ANT.” și „ZIUA URM.”.")
                if (sef || admin) add("Filtrați după atelier sau după operator ca să vedeți cine ce a lucrat.")
                add("Fiecare piesă arată totalul zilei și tranșele în care a fost raportată.")
                add("Pentru PDF alegeți „Azi”, „Săptămâna” sau „Luna”, apoi „VEZI PDF” ori „TRIMITE PDF”. Fișa are totalul pe sectoare, pe repere și pe zile.")
                add("Pentru o săptămână sau o lună trecută, mergeți întâi la o zi din ea.")
                if (sef || admin) add("Cu „Operator” alegeți a cui fișă o deschideți.")
            },
            "Ați raportat aceeași piesă de două ori: 50 dimineața și 30 după-amiaza. Fișa arată 80 buc (2 tranșe)."
        ))
        if (bifa(drepturi, "rapoarte_analiza")) add(SectiuneGhid(
            "RAPOARTE PRODUCȚIE", "📊", 0xFFEF6C00,
            listOf(
                "Deschideți „Rapoarte producție” și alegeți săptămâna sau luna.",
                "Pentru fiecare produs vedeți, pe ateliere, cât s-a realizat din țintă.",
                "„Anulează” șterge o raportare greșită și scade bucățile ei din stoc. Folosiți-l cu atenție."
            ),
            "Pentru săptămâna aleasă, o piesă arată 150 / 200 buc, adică 75% gata."
        ))
        if (sef || admin || bifa(drepturi, "rapoarte_analiza")) add(SectiuneGhid(
            "PIESE NECONFORME", "⚠️", 0xFFC53030,
            listOf(
                "Deschideți „Piese neconforme” din „Rapoarte și analiză” și alegeți perioada.",
                "Piesele sunt grupate pe scaun, atelier și reper, cu motivele scrise la raportare.",
                "Procentul arată cât reprezintă neconformele față de bucățile conforme ale aceluiași reper.",
                "„VEZI PDF” deschide raportul, iar „TRIMITE PDF” îl trimite mai departe."
            ),
            "La „Picior față” s-au raportat 200 de bucăți conforme și 5 neconforme: 3 cu zgârieturi și 2 lovite. Raportul arată 5 buc (2,5%), motive: zgârieturi (3), lovite (2)."
        ))
        if (admin || bifa(drepturi, "dashboard") || bifa(drepturi, "detector_gatuiri")) add(SectiuneGhid(
            "ANALIZĂ PREDICTIVĂ", "🔍", 0xFFD32F2F,
            listOf(
                "Deschideți „Analiză predictivă” și alegeți sectorul și produsul.",
                "Ecranul arată câte bucăți se pot face acum cu piesele existente.",
                "Piesa cu cele mai puține seturi disponibile limitează producția."
            ),
            "Un cadru are nevoie de 4 picioare și 2 traverse. Pe raft sunt 100 de picioare (25 de seturi) și 60 de traverse (30 de seturi), deci se pot monta 25 de cadre."
        ))
        if (bifa(drepturi, "retete_nomenclator")) {
            add(SectiuneGhid(
                "NOMENCLATOR REȚETE", "🔧", 0xFF7B1FA2,
                listOf(
                    "Deschideți „Nomenclator rețete” și alegeți modelul sau creați unul nou.",
                    "La fiecare piesă scrieți codul unic, denumirea, cantitatea pe scaun și atelierul.",
                    "Adăugați fazele în ordinea lucrului, subansamblul în care se montează și consumabilele.",
                    "Pentru un model asemănător, folosiți „DUPLICĂ TOATĂ STRUCTURA” în loc să scrieți rețeta din nou.",
                    "„VEZI PDF” și „TRIMITE PDF” fac harta tehnologică a rețetei."
                ),
                "Piesa „Picior față”: 2 bucăți pe scaun, Atelier 1, fazele „Frezare CNC” și „Șlefuire”, consumabil Aracet 0,05 kg pe bucată."
            ))
            add(SectiuneGhid(
                "GRAFIC NORME CONSUM", "📈", 0xFF00897B,
                listOf(
                    "Completați „Normă consum” la piesele din nomenclator.",
                    "Deschideți „Grafic norme consum” și alegeți afișarea în scaune sau în metri pătrați.",
                    "Apăsați pe o bară ca să vedeți detaliile săptămânii."
                ),
                "Norma este de 0,25 mp și s-au realizat 200 de bucăți: 0,25 × 200 = 50 mp."
            ))
        }
        if (admin) {
            add(SectiuneGhid(
                "DREPTURI OPERATORI", "👤", 0xFF546E7A,
                listOf(
                    "Deschideți „Drepturi operatori” și adăugați numele, utilizatorul, PIN-ul (4-8 cifre) și funcția.",
                    "Bifați ecranele la care are acces și secțiile AT0–AT4 în care poate raporta.",
                    "„MOD DOAR CITIRE” lasă utilizatorul să vadă datele, fără să raporteze sau să modifice.",
                    "Dacă uită PIN-ul, folosiți „Schimbă PIN-ul”. Cel vechi nu mai funcționează."
                ),
                "Un operator de la digital print: bifați doar AT1. Un responsabil de scule la montaj: bifați „Responsabil Scule” și AT2."
            ))
            add(SectiuneGhid(
                "VERSIUNE ȘI AUDIT", "🛡️", 0xFF455A64,
                listOf(
                    "„Versiune aplicație”: urcați întâi APK-ul nou la link, apoi schimbați numărul versiunii. Altfel telefoanele descarcă versiunea veche.",
                    "„Audit stocuri”: verificați stocurile și activitatea operatorilor pe zile.",
                    "„Audit nomenclator”: găsiți piesele cu atelier lipsă sau scris greșit."
                ),
                "Treceți de la versiunea 7 la 8: urcați APK-ul nou la link, scrieți 8 la „Număr versiune” (doar număr întreg, fără punct) și confirmați anunțul."
            ))
        }
    }
}
