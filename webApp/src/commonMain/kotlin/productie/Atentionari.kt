package productie

/** Atenționările de pe panoul principal, cu aceleași reguli ca în MainActivity.kt. */
data class StocNegativ(val piesa: String, val produs: String, val cantitate: Int)

fun stocuriNegative(stocuri: List<Map<String, Any?>>, comenzi: List<Map<String, Any?>>, user: Map<String, Any?>, toataFabrica: Boolean): List<StocNegativ> {
    val negative = stocuri.filter { ((it["stocDisponibil"] as? Number)?.toInt() ?: 0) < 0 }
    if (negative.isEmpty()) return emptyList()
    val piese = mutableMapOf<String, String>()
    val produse = mutableMapOf<String, String>()
    val ateliere = mutableMapOf<String, String>()
    comenzi.forEach { comanda ->
        val model = comanda["modelNume"]?.toString()?.trim() ?: "Produs"
        comanda["modelId"]?.toString()?.trim()?.lowercase()?.ifEmpty { null }?.let { produse[it] = model; piese[it] = "Produs Finit ($model)" }
        @Suppress("UNCHECKED_CAST")
        extindeRetetaCuFaze((comanda["retetaBOM"] as? List<*>).orEmpty().mapNotNull { it as? Map<String, Any?> }).forEach { comp ->
            val id = comp["reperId"]?.toString()?.trim()?.lowercase().orEmpty()
            if (id.isEmpty()) return@forEach
            comp["atelierAsociat"]?.toString()?.trim()?.ifEmpty { null }?.let { ateliere[id] = normalizeazaAtelier(it) }
            comp["denumirePiesa"]?.toString()?.trim()?.ifEmpty { null }?.let { piese[id] = it }
            produse[id] = model
        }
    }
    val aleMele = ateliereCuDreptDeRaportare(user)
    return negative.mapNotNull { doc ->
        val idDoc = doc["idDoc"]?.toString() ?: ""
        val reper = if ("_" in idDoc) idDoc.substringBeforeLast("_") else idDoc
        fun cauta(harta: Map<String, String>) = harta[reper.lowercase()] ?: harta[idDoc.lowercase()]
        val sufix = if ("_" in idDoc) idDoc.substringAfterLast("_") else ""
        val dinFaza = Regex("Atelier ?([0-4])", RegexOption.IGNORE_CASE).find(doc["faza"]?.toString().orEmpty())?.let { "Atelier" + it.groupValues[1] }
        val atelier = listOf(doc["atelier"]?.toString(), sufix.takeIf { it.startsWith("Atelier", ignoreCase = true) }, dinFaza, cauta(ateliere))
            .firstOrNull { !it.isNullOrBlank() }.orEmpty().trim()
        // Un reper fără atelier cunoscut se arată oricui are cel puțin un atelier
        val alMeu = if (atelier.isEmpty()) aleMele.isNotEmpty() else aleMele.any { it.equals(normalizeazaAtelier(atelier), ignoreCase = true) }
        if (!toataFabrica && !alMeu) return@mapNotNull null
        StocNegativ(
            piesa = listOf("denumirePiesa", "denumire", "reperDenumire").firstNotNullOfOrNull { doc[it]?.toString() } ?: cauta(piese) ?: reper,
            produs = doc["modelNume"]?.toString() ?: doc["modelNumeScaun"]?.toString() ?: cauta(produse) ?: "",
            cantitate = (doc["stocDisponibil"] as Number).toInt()
        )
    }
}

/** Culorile rămase cu 1-19 unități. */
fun cerneluriSub20(tranzactii: List<Map<String, Any?>>): List<String> {
    return listOf("Cyan", "Magenta", "Yellow", "Black").filter { culoare ->
        tranzactii.filter { it["culoare"]?.toString() == culoare }
            .sumOf { val n = (it["cantitate"] as? Number)?.toInt() ?: 0; if (it["tip"]?.toString() == "intrare") n else -n } in 1..19
    }
}
