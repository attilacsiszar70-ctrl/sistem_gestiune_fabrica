package com.example.sistem_gestiune_fabrica.screens

import compat.formateazaText
import java.util.Locale
import productie.acumMs

// În Java aceste nume sunt disponibile fără import; aici le găsesc ecranele, fiind în același pachet
internal object System {
    fun currentTimeMillis() = acumMs()
}

private fun separator(limba: Locale) = if (limba.language == "ro") ',' else '.'

internal fun String.format(vararg valori: Any?) = formateazaText(this, ',', valori)
internal fun String.format(limba: Locale, vararg valori: Any?) = formateazaText(this, separator(limba), valori)
internal fun String.Companion.format(limba: Locale, model: String, vararg valori: Any?) = formateazaText(model, separator(limba), valori)

internal fun <K : Comparable<K>, V> Map<K, V>.toSortedMap(): Map<K, V> = entries.sortedBy { it.key }.associate { it.key to it.value }
