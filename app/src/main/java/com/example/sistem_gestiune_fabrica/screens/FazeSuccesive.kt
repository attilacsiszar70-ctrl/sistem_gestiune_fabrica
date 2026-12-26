package com.example.sistem_gestiune_fabrica.screens

import java.text.Normalizer

/**
 * În orice atelier, o piesă poate trece prin mai multe faze (ex: Pulverizat -> UV), iar fiecare fază
 * este tratată ca o piesă separată, cu țintă, realizat și stoc propriu.
 *
 * Ultima fază păstrează codul original al piesei, deci atelierele următoare o consumă ca până acum.
 * Fazele dinaintea ei primesc un cod derivat din codul piesei și numele fazei.
 */
fun fazeReper(comp: Map<*, *>): List<String> =
    (comp["fazaPrelucrare"]?.toString() ?: "")
        .split(",", ";")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

fun idReperFaza(reperId: String, faza: String): String {
    val cod = Normalizer.normalize(faza.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
    return "${reperId}__$cod"
}

/** Rețeta în care piesele cu mai multe faze sunt înlocuite cu câte o piesă pentru fiecare fază. */
fun extindeRetetaCuFaze(reteta: List<*>?): List<Map<String, Any>> =
    (reteta ?: emptyList<Any>()).flatMap { nod ->
        val comp = (nod as? Map<*, *>).orEmpty()
            .entries.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v else null }.toMap()
        val reperId = comp["reperId"]?.toString() ?: ""
        val faze = fazeReper(comp)
        if (reperId.isEmpty() || faze.size < 2) {
            return@flatMap listOf(comp)
        }

        val denumire = comp["denumirePiesa"]?.toString() ?: reperId.uppercase()
        val iduri = faze.mapIndexed { i, faza -> if (i == faze.lastIndex) reperId else idReperFaza(reperId, faza) }
        faze.mapIndexed { i, faza ->
            val nodFaza = comp.toMutableMap()
            nodFaza["reperId"] = iduri[i]
            nodFaza["denumirePiesa"] = "$denumire – $faza"
            nodFaza["fazaPrelucrare"] = faza
            nodFaza["fazeList"] = listOf(faza)
            nodFaza["fazeReper"] = faze
            nodFaza["ordineFaza"] = i + 1
            nodFaza["reperParinte"] = reperId
            nodFaza["denumireParinte"] = denumire
            if (i > 0) nodFaza["fazaAnterioaraId"] = iduri[i - 1]
            if (i < faze.lastIndex) {
                // Consumabilele, norma și destinația în montaj țin de piesa terminată
                nodFaza["esteFazaIntermediara"] = true
                nodFaza["subansambluDestinatie"] = iduri[i + 1]
                listOf("consumabileList", "normaConsum", "subansambleList", "cantitatiSubansamble").forEach { nodFaza.remove(it) }
            }
            nodFaza
        }
    }
