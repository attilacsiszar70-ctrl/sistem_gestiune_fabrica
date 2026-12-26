package java.math

import compat.numarSimplu

class BigDecimal private constructor(private val valoare: Double) {
    fun stripTrailingZeros() = this
    fun toPlainString() = numarSimplu(valoare)
    companion object {
        fun valueOf(valoare: Double) = BigDecimal(valoare)
    }
}
