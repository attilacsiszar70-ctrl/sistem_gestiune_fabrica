package java.util

import compat.CalendarRomania
import productie.acumMs

class Locale(val language: String, val country: String = "") {
    companion object {
        val US = Locale("en", "US")
        fun getDefault() = Locale("ro", "RO")
    }
}

/** În browser se folosește mereu ora României, indiferent de setarea calculatorului. */
class TimeZone private constructor(val id: String) {
    companion object {
        fun getTimeZone(id: String) = TimeZone(id)
        fun getDefault() = TimeZone("Europe/Bucharest")
    }
}

class Date(val time: Long = acumMs())

class Calendar private constructor() {
    private val c = CalendarRomania(acumMs())
    var timeInMillis: Long
        get() = c.moment()
        set(v) = c.momentNou(v)
    var time: Date
        get() = Date(c.moment())
        set(v) = c.momentNou(v.time)
    var minimalDaysInFirstWeek: Int
        get() = c.zileMinimePrimaSaptamana
        set(v) { c.zileMinimePrimaSaptamana = v }
    var firstDayOfWeek: Int
        get() = MONDAY
        set(v) = require(v == MONDAY) { "Săptămâna începe luni" }
    var timeZone: TimeZone = TimeZone.getDefault()

    fun clear() = c.goleste()
    fun get(camp: Int) = c.ia(camp)
    fun set(camp: Int, valoare: Int) = c.pune(camp, valoare)
    fun add(camp: Int, valoare: Int) = c.adauga(camp, valoare)

    companion object {
        const val YEAR = 1
        const val MONTH = 2
        const val WEEK_OF_YEAR = 3
        const val DAY_OF_MONTH = 5
        const val DAY_OF_YEAR = 6
        const val DAY_OF_WEEK = 7
        const val HOUR_OF_DAY = 11
        const val MINUTE = 12
        const val SECOND = 13
        const val MILLISECOND = 14
        const val SUNDAY = 1
        const val MONDAY = 2
        fun getInstance() = Calendar()
        fun getInstance(@Suppress("UNUSED_PARAMETER") zona: TimeZone) = Calendar()
    }
}
