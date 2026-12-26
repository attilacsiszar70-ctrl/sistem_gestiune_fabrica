package android.util

import kotlin.io.encoding.Base64 as Base64Kotlin
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
object Base64 {
    const val DEFAULT = 0
    const val NO_WRAP = 2
    fun decode(text: String, @Suppress("UNUSED_PARAMETER") mod: Int): ByteArray = Base64Kotlin.decode(text.filterNot { it.isWhitespace() })
    fun encodeToString(date: ByteArray, @Suppress("UNUSED_PARAMETER") mod: Int): String = Base64Kotlin.encode(date)
}
