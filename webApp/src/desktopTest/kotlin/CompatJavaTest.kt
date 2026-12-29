import compat.*
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random
import kotlin.test.*

/** Calculele scrise pentru browser trebuie să dea exact rezultatele claselor Java folosite pe telefon. */
class CompatJavaTest {
    private val zona = TimeZone.getTimeZone("Europe/Bucharest")
    private val sorti = Random(7)
    private fun moment() = sorti.nextLong(1_600_000_000_000, 1_990_000_000_000)
    private fun java(ms: Long) = Calendar.getInstance(zona).apply { firstDayOfWeek = Calendar.MONDAY; minimalDaysInFirstWeek = 4; timeInMillis = ms }

    @Test fun campurileCalendarului() = repeat(20_000) {
        val ms = moment()
        val c = CalendarRomania(ms)
        val j = java(ms)
        for (camp in listOf(1, 2, 3, 5, 6, 7, 11, 12, 13, 14)) assertEquals(j.get(camp), c.ia(camp), "campul $camp la $ms")
        assertEquals(ms, CalendarRomania(ms).moment())
    }

    @Test fun operatiiCuDate() = repeat(20_000) {
        // La prânz, ca să nu cadă pe ora care lipsește sau se repetă la schimbarea orei
        val ms = java(moment()).apply { set(Calendar.HOUR_OF_DAY, 12) }.timeInMillis
        val n = sorti.nextInt(-40, 40)
        // Anii dinainte de regulile actuale ale orei de vară nu apar în aplicație
        for ((camp, cat) in listOf(1 to n / 10, 2 to n, 5 to n, 6 to n, 7 to n)) {
            assertEquals(java(ms).apply { add(camp, cat) }.timeInMillis, CalendarRomania(ms).apply { adauga(camp, cat) }.moment(), "add $camp $cat la $ms")
        }
        fun inceputZi(pune: (Int, Int) -> Unit) = listOf(11, 12, 13, 14).forEach { pune(it, 0) }
        assertEquals(java(ms).apply { inceputZi(::set) }.timeInMillis, CalendarRomania(ms).apply { inceputZi(::pune) }.moment(), "inceputul zilei $ms")
        val (an, luna, zi) = Triple(sorti.nextInt(2024, 2030), sorti.nextInt(0, 12), sorti.nextInt(1, 29))
        fun data(pune: (Int, Int) -> Unit) { pune(5, zi); pune(2, luna); pune(1, an) }
        assertEquals(java(ms).apply { data(::set); inceputZi(::set) }.timeInMillis, CalendarRomania(ms).apply { data(::pune); inceputZi(::pune) }.moment())
    }

    @Test fun inceputulSaptamanii() {
        for (an in 2024..2032) for (sapt in 1..52) {
            val j = java(0).apply { clear(); set(Calendar.YEAR, an); set(Calendar.WEEK_OF_YEAR, sapt); set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
            val c = CalendarRomania(0).apply { goleste(); pune(1, an); pune(3, sapt); pune(7, 2) }
            assertEquals(j.timeInMillis, c.moment(), "$an-S$sapt")
            assertEquals(j.apply { add(Calendar.DAY_OF_WEEK, 6) }.timeInMillis, c.apply { adauga(7, 6) }.moment())
        }
    }

    @Test fun formateDeData() = repeat(3_000) {
        val ms = moment()
        for (model in listOf("HH:mm", "HH:mm:ss", "dd-MM-yyyy", "dd.MM HH:mm", "dd.MM.yyyy HH:mm", "dd/MM HH:mm", "yyyy-MM-dd", "EEEE, dd MMMM yyyy", "dd MMM"))
            assertEquals(SimpleDateFormat(model, Locale("ro", "RO")).apply { timeZone = zona }.format(Date(ms)), formateazaData(model, ms))
    }

    @Test fun numere() {
        val ro = Locale("ro", "RO")
        val valori = List(20_000) { sorti.nextDouble(-5000.0, 5000.0) } + List(5000) { sorti.nextInt(-9999, 9999) / 100.0 } + listOf(0.0, 0.5, 1.5, 2.5, 0.05, 0.15, 999.95, 1e-7, 12345678901.0, 100.0, 0.001)
        for (v in valori) {
            if (v != 0.0) assertEquals(BigDecimal.valueOf(v).stripTrailingZeros().toPlainString(), numarSimplu(v))
            for (model in listOf("%.0f", "%.1f", "%.2f", "%.1f h")) {
                assertEquals(String.format(ro, model, v), formateazaText(model, ',', arrayOf(v)), "$model $v")
                assertEquals(String.format(Locale.US, model, v.toFloat()), formateazaText(model, '.', arrayOf(v.toFloat())), "$model $v float")
            }
        }
        assertEquals(String.format(ro, "%d-S%02d %02d.%02d.%04d %s 100%%", 2026, 5, 1, 12, 2026, "x"), formateazaText("%d-S%02d %02d.%02d.%04d %s 100%%", ',', arrayOf(2026, 5, 1, 12, 2026, "x")))
    }

    /** Sfârșitul lunii se află adunând 31 de zile și alegând apoi ziua 1. */
    @Test fun setDupaAddPornesteDeLaDataNoua() {
        val zona = java.util.TimeZone.getTimeZone("Europe/Bucharest")
        for (luna in 0..35) {
            val inceput = java.util.Calendar.getInstance(zona).apply { clear(); set(2026, luna, 1) }.timeInMillis
            val asteptat = java.util.Calendar.getInstance(zona).apply { timeInMillis = inceput; add(java.util.Calendar.DAY_OF_YEAR, 31); set(java.util.Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            assertEquals(asteptat, compat.CalendarRomania(inceput).apply { adauga(6, 31); pune(5, 1) }.moment(), "luna $luna")
        }
    }
}
