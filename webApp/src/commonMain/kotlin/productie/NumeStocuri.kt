package productie

/**
 * Documentele din stocuri_faze conțin de regulă doar cantitatea, iar piesa se deduce din ID (reper[_produs]_AtelierX).
 * Adaugă „eticheta” (denumirea din rețete) și „detaliu” (atelier, produse, cod), sortate pe ateliere.
 */
fun stocuriCuDenumiri(stocuri: List<Map<String, Any?>>, comenzi: List<Map<String, Any?>>): List<Map<String, Any?>> {
    val denumiri = mutableMapOf<String, String>()
    val produse = mutableMapOf<String, MutableSet<String>>()
    fun adauga(cod: String, denumire: String, produs: String) {
        denumiri.getOrPut(cod.lowercase()) { denumire }
        if (produs.isNotEmpty()) produse.getOrPut(cod.lowercase()) { linkedSetOf() }.add(produs)
    }
    comenzi.forEach { comanda ->
        val modelId = comanda["modelId"]?.toString() ?: ""
        val produs = comanda["modelNume"]?.toString()?.substringBefore("(")?.trim() ?: ""
        if (modelId.isNotEmpty()) adauga(modelId, "Scaun Complet Ambalat", produs)
        @Suppress("UNCHECKED_CAST")
        val reteta = (comanda["retetaBOM"] as? List<*>).orEmpty().mapNotNull { it as? Map<String, Any?> }
        extindeRetetaCuFaze(reteta).forEach { comp ->
            val id = comp["reperId"]?.toString() ?: ""
            if (id.isEmpty()) return@forEach
            val denumire = comp["denumirePiesa"]?.toString()?.ifBlank { null } ?: id
            adauga(id, denumire, produs)
            if (modelId.isNotEmpty()) adauga("${id}_$modelId", denumire, produs)
        }
    }
    return stocuri.map { stoc ->
        val id = stoc["idDoc"]?.toString() ?: ""
        val atelier = id.substringAfterLast("_", "").takeIf { it.startsWith("Atelier", ignoreCase = true) } ?: ""
        val cod = if (atelier.isEmpty()) id else id.substringBeforeLast("_")
        val nume = listOf("denumirePiesa", "reperDenumire", "denumire").firstNotNullOfOrNull { stoc[it]?.toString()?.ifBlank { null } }
        stoc + mapOf(
            "eticheta" to (nume ?: denumiri[cod.lowercase()] ?: cod),
            "detaliu" to listOf(
                normalizeazaAtelier(atelier).replace("Atelier", "Atelierul "),
                produse[cod.lowercase()].orEmpty().joinToString(", "),
                "Cod: $cod"
            ).filter { it.isNotEmpty() }.joinToString(" • ")
        )
    }.sortedWith(compareBy({ it["detaliu"].toString().substringBefore(" •") }, { it["eticheta"].toString().lowercase() }))
}
