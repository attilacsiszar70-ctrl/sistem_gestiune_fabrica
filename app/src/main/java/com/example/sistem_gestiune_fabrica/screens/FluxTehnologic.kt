package com.example.sistem_gestiune_fabrica.screens

/** O piesă din rețetă (sau produsul finit) în diagrama de flux. */
data class NodFlux(
    val id: Int,
    val coloana: String,
    val denumire: String,
    val cod: String,
    val bucati: Int,
    val faze: List<String>
)

data class LegaturaFlux(val deLa: Int, val la: Int)

data class FluxTehnologic(
    val noduri: List<NodFlux>,
    val legaturi: List<LegaturaFlux>,
    val coloane: List<String>,
    val avertismente: List<String>
)

const val COLOANA_PRODUS_FINIT = "ProdusFinit"

fun atelierNormalizat(comp: Map<*, *>): String {
    val text = comp["atelierAsociat"]?.toString()?.trim() ?: ""
    if (text.equals("AtelierO", ignoreCase = true)) return "Atelier0"
    return (0..4).map { "Atelier$it" }.firstOrNull { it.equals(text, ignoreCase = true) } ?: "Atelier1"
}

fun destinatiiReper(comp: Map<*, *>): List<String> {
    val lista = (comp["subansambleList"] as? List<*>)?.map { it.toString().trim() }?.filter { it.isNotEmpty() } ?: emptyList()
    return lista.ifEmpty { (comp["subansambluDestinatie"]?.toString() ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() } }
}

private fun faraSufixBrut(text: String) =
    text.trim().lowercase().replace(Regex("[_ ](crud|cruda|brut|bruta|at0)$"), "").trim()

/** Construiește traseul real al pieselor, după aceleași destinații folosite la scăderea stocurilor. */
fun construiesteFlux(numeProdus: String, reteta: List<Map<*, *>>): FluxTehnologic {
    val noduri = reteta.mapIndexed { i, comp ->
        val cod = comp["reperId"]?.toString()?.trim() ?: ""
        NodFlux(
            id = i,
            coloana = atelierNormalizat(comp),
            denumire = comp["denumirePiesa"]?.toString()?.trim()?.ifEmpty { null } ?: cod,
            cod = cod,
            bucati = (comp["cantitateNecesara"] as? Number)?.toInt() ?: 1,
            faze = fazeReper(comp)
        )
    }
    val produs = NodFlux(noduri.size, COLOANA_PRODUS_FINIT, numeProdus, "", 1, emptyList())
    val legaturi = linkedSetOf<LegaturaFlux>()
    val avertismente = mutableListOf<String>()

    fun dupaDestinatie(nod: NodFlux, destinatii: List<String>, ateliere: List<String>) = destinatii.flatMap { dest ->
        ateliere.firstNotNullOfOrNull { at ->
            noduri.filter { it.id != nod.id && it.coloana == at && (it.cod.equals(dest, true) || it.denumire.equals(dest, true)) }
                .takeIf { it.isNotEmpty() }
        } ?: emptyList()
    }

    for (nod in noduri) {
        val destinatii = destinatiiReper(reteta[nod.id])
        val directLaAmbalare = destinatii.isEmpty() || destinatii.any { d ->
            listOf("ambalaj", "direct", "final").any { d.contains(it, ignoreCase = true) }
        }
        fun acelasiCod(vararg ateliere: String) = noduri.filter { it.coloana in ateliere && nod.cod.isNotEmpty() && it.cod.equals(nod.cod, true) }

        val tinte: List<NodFlux> = when (nod.coloana) {
            "Atelier0" -> (dupaDestinatie(nod, destinatii, listOf("Atelier2", "Atelier1", "Atelier3", "Atelier4")) + acelasiCod("Atelier1", "Atelier3"))
                .ifEmpty {
                    // Reperul brut corespunde piesei finisate al cărei cod sau nume îl conține
                    val cod = faraSufixBrut(nod.cod)
                    val nume = faraSufixBrut(nod.denumire)
                    noduri.filter {
                        it.coloana == "Atelier3" && ((cod.isNotEmpty() && it.cod.contains(cod, true)) || (nume.length >= 4 && it.denumire.contains(nume, true)))
                    }
                }
            "Atelier1" -> dupaDestinatie(nod, destinatii, listOf("Atelier2", "Atelier3", "Atelier4")) + acelasiCod("Atelier3")
            "Atelier2" -> dupaDestinatie(nod, destinatii, listOf("Atelier3", "Atelier4")).ifEmpty { listOf(produs) }
            "Atelier3" -> dupaDestinatie(nod, destinatii, listOf("Atelier2", "Atelier4"))
            else -> dupaDestinatie(nod, destinatii, listOf("Atelier4"))
        }
        val finale = tinte.ifEmpty { if (directLaAmbalare && nod.coloana != "Atelier0") listOf(produs) else emptyList() }
        finale.forEach { legaturi.add(LegaturaFlux(nod.id, it.id)) }

        val atelier = nod.coloana.replace("Atelier", "Atelier ")
        if (finale.isEmpty()) {
            val detaliu = if (destinatii.isEmpty()) "nu are destinație" else "destinația „${destinatii.joinToString(", ")}” nu duce la o piesă din rețetă"
            avertismente.add("${nod.denumire} ($atelier): $detaliu.")
        }
    }

    noduri.filter { it.coloana == "Atelier2" }.forEach { agregat ->
        if (legaturi.none { it.la == agregat.id }) avertismente.add("${agregat.denumire} (Atelier 2): agregatul nu are componente asociate.")
        noduri.filter { it.coloana != "Atelier2" && it.cod.isNotEmpty() && it.cod.equals(agregat.cod, true) && !it.denumire.equals(agregat.denumire, true) }
            .forEach { avertismente.add("${it.denumire} (${it.coloana.replace("Atelier", "Atelier ")}): are același cod ca agregatul ${agregat.denumire}.") }
    }

    // Finisajul stă înaintea montajului când piesele finisate intră în agregate
    val finisajInainteDeMontaj = legaturi.any { l -> l.la < noduri.size && noduri[l.deLa].coloana == "Atelier3" && noduri[l.la].coloana == "Atelier2" }
    val ordine = if (finisajInainteDeMontaj) listOf(0, 1, 3, 2, 4) else listOf(0, 1, 2, 3, 4)
    val coloane = ordine.map { "Atelier$it" }.filter { at -> noduri.any { it.coloana == at } } + COLOANA_PRODUS_FINIT
    return FluxTehnologic(noduri + produs, legaturi.toList(), coloane, avertismente)
}
