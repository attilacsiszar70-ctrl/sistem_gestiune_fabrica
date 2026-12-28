package productie

/*
 * Aceleași reguli ca în aplicația Android (RaportareProductieScreen.kt și FazeSuccesive.kt).
 * O modificare a regulilor de stoc trebuie făcută în ambele locuri.
 */

data class PiesaRaportare(
    val reperId: String,
    val denumire: String,
    val atelier: String,
    val modelNume: String,
    val modelId: String,
    val tinta: Int,
    val realizat: Int,
    val neconforme: Int,
    val stocPeRaft: Int,
    val idDocStoc: String,
    val reteta: List<Map<String, Any?>>,
    val faza: String = "",
    val stocSeparat: Boolean = false,
    val fazaAnterioaraId: String = "",
    val reperParinte: String = "",
    val denumireParinte: String = "",
    val ordineFaza: Int = 1,
    val esteFazaIntermediara: Boolean = false
) {
    val ramas: Int get() = (tinta - realizat).coerceAtLeast(0)
    val procent: Int get() = if (tinta > 0) (realizat * 100L / tinta).toInt().coerceIn(0, 100) else 0
}

/** Modificarea unui stoc. Dacă documentul preferat nu există, se folosește cel alternativ (cod fără atelier). */
data class ModificareStoc(
    val idPreferat: String,
    val delta: Long,
    val idAlternativ: String? = null,
    val creeazaAlternativ: Boolean = false
) {
    fun idDocument(exista: (String) -> Boolean): String = when {
        exista(idPreferat) || idAlternativ == null -> idPreferat
        creeazaAlternativ || exista(idAlternativ) -> idAlternativ
        else -> idPreferat
    }
}

data class ConsumConsumabil(val nume: String, val unitate: String, val cantitate: Double) {
    val idDocument: String get() = nume.lowercase().replace(" ", "_")
}

private fun Any?.text(): String = this?.toString() ?: ""
private fun Any?.intreg(): Int? = (this as? Number)?.toInt()
private fun Any?.adevarat(): Boolean = this == true || this?.toString() == "true"

fun normalizeazaAtelier(atelier: String): String = if (atelier.equals("AtelierO", ignoreCase = true)) "Atelier0" else atelier

@Suppress("UNCHECKED_CAST")
private fun listaHarti(valoare: Any?): List<Map<String, Any?>> =
    (valoare as? List<*>).orEmpty().mapNotNull { it as? Map<String, Any?> }

private fun fazeReper(comp: Map<String, Any?>): List<String> =
    comp["fazaPrelucrare"].text().split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

private val FARA_DIACRITICE = mapOf('ă' to 'a', 'â' to 'a', 'î' to 'i', 'ș' to 's', 'ş' to 's', 'ț' to 't', 'ţ' to 't',
    'á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ö' to 'o', 'ő' to 'o', 'ú' to 'u', 'ü' to 'u', 'ű' to 'u')

internal fun faraDiacritice(text: String) = text.map { FARA_DIACRITICE[it] ?: it }.joinToString("")

fun idReperFaza(reperId: String, faza: String): String {
    val cod = faraDiacritice(faza.lowercase())
        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return "${reperId}__$cod"
}

/** Rețeta în care piesele cu mai multe faze sunt înlocuite cu câte o piesă pentru fiecare fază. */
fun extindeRetetaCuFaze(reteta: List<Map<String, Any?>>): List<Map<String, Any?>> = reteta.flatMap { comp ->
    val reperId = comp["reperId"].text()
    val faze = fazeReper(comp)
    if (reperId.isEmpty() || faze.size < 2) return@flatMap listOf(comp)
    val denumire = comp["denumirePiesa"]?.toString() ?: reperId.uppercase()
    val iduri = faze.mapIndexed { i, f -> if (i == faze.lastIndex) reperId else idReperFaza(reperId, f) }
    faze.mapIndexed { i, faza ->
        val nod = comp.toMutableMap()
        nod["reperId"] = iduri[i]
        nod["denumirePiesa"] = "$denumire – $faza"
        nod["fazaPrelucrare"] = faza
        nod["ordineFaza"] = i + 1
        nod["reperParinte"] = reperId
        nod["denumireParinte"] = denumire
        if (i > 0) nod["fazaAnterioaraId"] = iduri[i - 1]
        if (i < faze.lastIndex) {
            nod["esteFazaIntermediara"] = true
            nod["subansambluDestinatie"] = iduri[i + 1]
            listOf("consumabileList", "normaConsum", "subansambleList", "cantitatiSubansamble").forEach { nod.remove(it) }
        }
        nod
    }
}

private fun numeScurt(model: String) = model.split("(").first().trim()

/** Reperele de raportat din comenzile „In Lucru”, pentru atelierele date, cu realizat, neconforme și stoc. */
fun pieseDeRaportat(
    comenzi: List<Map<String, Any?>>,
    stocuri: List<Map<String, Any?>>,
    istoric: List<Map<String, Any?>>,
    ateliere: List<String>
): List<PiesaRaportare> {
    val stocDupaId = stocuri.associate { it["idDoc"].text() to it["stocDisponibil"].intreg() }
    val dupaArticol = istoric.groupBy { it["articolId"].text().trim().lowercase() }
    fun List<Map<String, Any?>>.ok() = sumOf { it["cantitateOk"].intreg() ?: 0 }
    fun List<Map<String, Any?>>.rebut() = sumOf { it["cantitateRebut"].intreg() ?: 0 }
    fun ts(m: Map<String, Any?>, camp: String) = (m[camp] as? Number)?.toLong() ?: 0L

    val active = comenzi.filter { (it["stare"]?.toString() ?: "In Lucru") == "In Lucru" }
    val piese = mutableListOf<PiesaRaportare>()
    // Versiunile vechi ale aplicației nu salvau modelul; acele rapoarte se numără doar la reperele unui singur model
    val modelePeReper = active.flatMap { c ->
        extindeRetetaCuFaze(listaHarti(c["retetaBOM"])).map {
            (it["reperId"].text() to normalizeazaAtelier(it["atelierAsociat"]?.toString() ?: "Atelier1")) to c["modelId"].text()
        }
    }.distinct().groupingBy { it.first }.eachCount()

    active.forEach { comanda ->
        val scaune = comanda["cantitateScaune"].intreg() ?: 0
        val modelNume = comanda["modelNume"]?.toString() ?: "Scaun"
        val modelId = comanda["modelId"].text()
        val lansare = ts(comanda, "timestampLansare")
        val stocSeparat = comanda["stocSeparatPerProdus"] == true
        val reteta = listaHarti(comanda["retetaBOM"])

        extindeRetetaCuFaze(reteta).forEach { comp ->
            val reperId = comp["reperId"].text()
            val atelier = normalizeazaAtelier(comp["atelierAsociat"]?.toString() ?: "Atelier1")
            if (reperId.isEmpty() || ateliere.none { it.equals(atelier, ignoreCase = true) }) return@forEach
            val raportari = dupaArticol[reperId.trim().lowercase()].orEmpty().filter {
                it["articolId"].text() == reperId && it["atelier"].text() == atelier && ts(it, "timestamp") >= lansare &&
                    (modelId.isEmpty() || it["modelId"].text() == modelId ||
                        it["modelNumeScaun"]?.toString()?.equals(numeScurt(modelNume), ignoreCase = true) == true ||
                        (it["modelId"].text().isBlank() && it["modelNumeScaun"].text().isBlank() && modelePeReper[reperId to atelier] == 1))
            }
            val idStoc = if (stocSeparat && modelId.isNotEmpty()) "${reperId}_${modelId}_$atelier" else "${reperId}_$atelier"
            piese += PiesaRaportare(
                reperId = reperId,
                denumire = comp["denumirePiesa"]?.toString() ?: reperId.uppercase(),
                atelier = atelier,
                modelNume = modelNume,
                modelId = modelId,
                tinta = scaune * (comp["cantitateNecesara"].intreg() ?: 1),
                realizat = raportari.ok(),
                neconforme = raportari.rebut(),
                stocPeRaft = stocDupaId[idStoc] ?: stocDupaId["${reperId}_Atelier3"]
                    ?: stocDupaId["${reperId}_${modelId}_Atelier3"] ?: stocDupaId[reperId] ?: 0,
                idDocStoc = idStoc,
                reteta = reteta,
                faza = comp["fazaPrelucrare"].text(),
                stocSeparat = stocSeparat,
                fazaAnterioaraId = comp["fazaAnterioaraId"].text(),
                reperParinte = comp["reperParinte"].text(),
                denumireParinte = comp["denumireParinte"].text(),
                ordineFaza = comp["ordineFaza"].intreg() ?: 1,
                esteFazaIntermediara = comp["esteFazaIntermediara"] == true
            )
        }

        val atelierFinal = comanda["atelierAsociat"]?.toString() ?: "Atelier4"
        if (modelId.isNotEmpty() && atelierFinal in ateliere) {
            val raportari = dupaArticol[modelId.trim().lowercase()].orEmpty().filter {
                it["articolId"].text() == modelId && it["atelier"].text() == atelierFinal && ts(it, "timestamp") >= lansare
            }
            val idStoc = "${modelId}_$atelierFinal"
            piese += PiesaRaportare(
                reperId = modelId, denumire = "Scaun Complet Ambalat", atelier = atelierFinal, modelNume = modelNume,
                modelId = modelId, tinta = scaune, realizat = raportari.ok(), neconforme = raportari.rebut(),
                stocPeRaft = stocDupaId[idStoc] ?: 0, idDocStoc = idStoc, reteta = reteta, stocSeparat = stocSeparat
            )
        }
    }

    // Reperele identice din Atelierul 0 se cumulează: au stoc comun pentru toate produsele
    val (atelier0, altele) = piese.partition { it.atelier.equals("Atelier0", ignoreCase = true) }
    return atelier0.groupBy { it.reperId.trim().lowercase() }.map { (cheie, grup) ->
        if (grup.size == 1) return@map grup.first()
        val prima = grup.first()
        val lansareMin = active
            .filter { c -> extindeRetetaCuFaze(listaHarti(c["retetaBOM"])).any { it["reperId"].text().trim().equals(cheie, ignoreCase = true) } }
            .mapNotNull { (it["timestampLansare"] as? Number)?.toLong() }.minOrNull() ?: 0L
        val raportari = dupaArticol[cheie].orEmpty().filter {
            it["atelier"].text().equals("Atelier0", ignoreCase = true) && ts(it, "timestamp") >= lansareMin
        }
        val cuParinte = grup.firstOrNull { it.reperParinte.isNotEmpty() }
        prima.copy(
            tinta = grup.sumOf { it.tinta },
            realizat = raportari.ok(),
            neconforme = raportari.rebut(),
            modelNume = "COMUN: " + grup.map { numeScurt(it.modelNume) }.distinct().joinToString(", "),
            modelId = "",
            idDocStoc = "${prima.reperId}_Atelier0",
            reteta = grup.flatMap { it.reteta }.distinct(),
            faza = grup.flatMap { it.faza.split(",", ";") }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", "),
            stocSeparat = false,
            fazaAnterioaraId = grup.firstOrNull { it.fazaAnterioaraId.isNotEmpty() }?.fazaAnterioaraId ?: "",
            reperParinte = cuParinte?.reperParinte ?: "",
            denumireParinte = cuParinte?.denumireParinte ?: "",
            ordineFaza = grup.maxOf { it.ordineFaza }
        )
    } + altele
}

/** Stocul fazei anterioare din care se consumă, sau "" dacă piesa consumă după rețetă. */
fun stocFazaConsumat(p: PiesaRaportare): String = when {
    p.fazaAnterioaraId.isEmpty() -> ""
    p.stocSeparat && p.modelId.isNotEmpty() -> "${p.fazaAnterioaraId}_${p.modelId}_${p.atelier}"
    else -> "${p.fazaAnterioaraId}_${p.atelier}"
}

/** Piesele conforme intră pe raft; materialul se scade pentru conforme + neconforme. */
fun modificariStoc(piesa: PiesaRaportare, conforme: Int, neconforme: Int): List<ModificareStoc> {
    val rezultat = mutableListOf<ModificareStoc>()
    if (conforme != 0) rezultat += ModificareStoc(piesa.idDocStoc, conforme.toLong(), idAlternativ = piesa.reperId)
    val total = conforme + neconforme
    if (total == 0) return rezultat

    val stocFaza = stocFazaConsumat(piesa)
    if (stocFaza.isNotEmpty()) {
        rezultat += ModificareStoc(stocFaza, -total.toLong())
        return rezultat
    }
    // Prima fază consumă reperul brut după codul piesei din Nomenclator
    val p = if (piesa.reperParinte.isEmpty()) piesa else piesa.copy(reperId = piesa.reperParinte, denumire = piesa.denumireParinte)
    p.reteta.forEach { comp ->
        val bucati = consumPeBucata(p, comp)
        if (bucati > 0) {
            val id = comp["reperId"].text()
            val atelier = comp["atelierAsociat"].text()
            val idCuAtelier = if (p.stocSeparat && p.modelId.isNotEmpty()) "${id}_${p.modelId}_$atelier" else "${id}_$atelier"
            rezultat += ModificareStoc(idCuAtelier, -total.toLong() * bucati, idAlternativ = id, creeazaAlternativ = true)
        }
    }
    return rezultat
}

/** Câte bucăți din componenta [comp] se consumă la o bucată din [p]; 0 dacă nu se consumă. */
private fun consumPeBucata(p: PiesaRaportare, comp: Map<String, Any?>): Int {
    val sursa = comp["atelierAsociat"].text()
    val dest = comp["subansambluDestinatie"].text()
    val id = comp["reperId"].text()
    val subansamble = (comp["subansambleList"] as? List<*>).orEmpty().map { it.toString().trim() }
    val destinatii = subansamble.ifEmpty { dest.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
    val destFaraSpatii = dest.replace(" ", "")

    fun esteP(s: String) = s.equals(p.reperId, ignoreCase = true) || (s.isNotEmpty() && s.equals(p.denumire, ignoreCase = true))
    val destinatPiesei = destinatii.any { esteP(it) } || dest.equals(p.reperId, ignoreCase = true) || dest.equals(p.denumire, ignoreCase = true)

    val dinAt0PentruCurent = sursa == "Atelier0" && (
        destinatPiesei || (id == p.reperId && p.atelier != "Atelier0") ||
            (p.atelier != "Atelier3" && destFaraSpatii.equals(p.atelier, ignoreCase = true)))

    val seConsuma = dinAt0PentruCurent || when (p.atelier) {
        "Atelier1" -> sursa == "Atelier0" && (dest.isEmpty() || destFaraSpatii.contains("atelier1", ignoreCase = true))
        "Atelier2" -> destinatii.any { esteP(it) } || dest.contains(p.reperId, ignoreCase = true) ||
            (sursa == "Atelier3" && p.reperId.contains(id, ignoreCase = true))
        "Atelier3" -> {
            val idCurat = id.lowercase().removeSuffix("_crud").removeSuffix("_brut").removeSuffix("_at0").removeSuffix("_bruta").trim()
            val denCurata = comp["denumirePiesa"].text().lowercase()
                .removeSuffix(" brut").removeSuffix(" bruta").removeSuffix(" crud").removeSuffix(" cruda").trim()
            sursa == "Atelier0" && (id.equals(p.reperId, ignoreCase = true) || destinatPiesei ||
                (idCurat.isNotEmpty() && p.reperId.lowercase().contains(idCurat)) ||
                (denCurata.length >= 4 && p.denumire.lowercase().contains(denCurata)))
        }
        "Atelier4" -> sursa == "Atelier2" ||
            (sursa == "Atelier4" && dest.isEmpty()) ||
            (sursa == "Atelier1" && dest.isEmpty() && subansamble.isEmpty()) ||
            (sursa == "Atelier3" && (dest.isEmpty() || listOf("ambalaj", "direct", "final").any { dest.contains(it, ignoreCase = true) }))
        else -> false
    }
    if (!seConsuma) return 0
    if (p.atelier == "Atelier1" || sursa == "Atelier0" || sursa == "Atelier3") return 1

    val necesar = comp["cantitateNecesara"].intreg() ?: 1
    if (p.atelier != "Atelier2") return necesar
    val reper = p.reperId.trim().lowercase()
    val denumire = p.denumire.trim().lowercase()
    val configurat = (comp["cantitatiSubansamble"] as? Map<*, *>).orEmpty().entries.firstOrNull { (k, _) ->
        val cheie = k.toString().trim().lowercase()
        cheie.isNotEmpty() && (reper.contains(cheie) || denumire.contains(cheie))
    }?.value.intreg()
    return when {
        configurat != null && configurat > 0 -> configurat
        destinatii.size > 1 -> (necesar / destinatii.size).coerceAtLeast(1)
        else -> necesar
    }
}

fun consumuriConsumabile(piesa: PiesaRaportare, total: Int): List<ConsumConsumabil> {
    val comp = piesa.reteta.find { it["reperId"].text() == piesa.reperId && it["atelierAsociat"].text() == piesa.atelier }
        ?: piesa.reteta.find { it["reperId"].text() == piesa.reperId } ?: return emptyList()
    return listaHarti(comp["consumabileList"]).mapNotNull { c ->
        val nume = c["numeConsumabil"].text().trim()
        val norma = (c["normaPerBuc"] as? Number)?.toDouble() ?: 0.0
        if (nume.isEmpty() || norma <= 0.0 || total == 0) null
        else ConsumConsumabil(nume, c["unitate"]?.toString() ?: "buc", total * norma)
    }
}

/** Documentul din istoric_productie, cu aceleași câmpuri ca pe Android, ca să poată fi corectat și șters de acolo. */
fun documentRaport(piesa: PiesaRaportare, conforme: Int, neconforme: Int, motiv: String, operator: String, acum: Long): Map<String, Any?> {
    val doc = mutableMapOf<String, Any?>(
        "articolId" to piesa.reperId,
        "denumirePiesa" to piesa.denumire,
        "cantitateOk" to conforme,
        "cantitateRebut" to neconforme,
        "motivNeconform" to if (neconforme > 0) motiv.trim() else "",
        "operator" to operator,
        "atelier" to piesa.atelier,
        "modelNumeScaun" to numeScurt(piesa.modelNume),
        "modelId" to piesa.modelId,
        "timestamp" to acum,
        "perioada" to perioadaLuna(acum)
    )
    val numeFaza = piesa.faza.ifBlank { if (piesa.atelier == "Atelier0") "Frezare / Profilare" else "" }
    if (numeFaza.isNotEmpty()) {
        doc["numarOrdineFaza"] = piesa.ordineFaza
        doc["numeFaza"] = numeFaza
    }
    if (piesa.esteFazaIntermediara) doc["esteFazaIntermediara"] = true
    val stocFaza = stocFazaConsumat(piesa)
    if (stocFaza.isNotEmpty()) {
        doc["consumaFazaId"] = piesa.fazaAnterioaraId
        doc["consumaStocFaza"] = stocFaza
    }
    return doc
}

/** Atelierele în care utilizatorul poate raporta. */
fun ateliereCuDreptDeRaportare(user: Map<String, Any?>): List<String> {
    val functie = user["functie"].text().uppercase()
    val sef = functie.contains("ADMIN") || functie.contains("MAISTRU")
    val drepturi = user["drepturiAteliere"] as? Map<*, *> ?: emptyMap<Any, Any>()
    return listOf("Atelier0", "Atelier1", "Atelier2", "Atelier3", "Atelier4").filter {
        sef || drepturi[it].adevarat() || (it == "Atelier0" && drepturi["AtelierO"].adevarat())
    }
}
