package app.hod.domain

import java.time.LocalDate

/** A date in the Solar Hijri calendar used in Afghanistan. */
data class ShamsiDate(val year: Int, val month: Int, val day: Int)

/** Gregorian ↔ Solar Hijri, by the leap-year break table of Borkowski's algorithm. */
object Shamsi {
    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    private class Year(val leap: Int, val gregorian: Int, val march: Int)

    private fun year(jy: Int): Year {
        require(jy >= breaks.first() && jy < breaks.last()) { "Year $jy is out of range" }
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += jump / 33 * 8 + jump % 33 / 4
            jp = jm
        }
        var n = jy - jp
        leapJ += n / 33 * 8 + (n % 33 + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ++
        val leapG = gy / 4 - (gy / 100 + 1) * 3 / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + (jump + 4) / 33 * 33
        var leap = ((n + 1) % 33 - 1) % 4
        if (leap == -1) leap = 4
        return Year(leap, gy, march)
    }

    fun isLeap(jy: Int): Boolean = year(jy).leap == 0

    fun monthLength(jy: Int, jm: Int): Int = if (jm <= 6) 31 else if (jm <= 11 || isLeap(jy)) 30 else 29

    fun toEpochDay(jy: Int, jm: Int, jd: Int): Long {
        val y = year(jy)
        val before = if (jm <= 7) (jm - 1) * 31 else 186 + (jm - 7) * 30
        return LocalDate.of(y.gregorian, 3, y.march).toEpochDay() + before + jd - 1
    }

    fun fromEpochDay(epochDay: Long): ShamsiDate {
        val gy = LocalDate.ofEpochDay(epochDay).year
        var jy = gy - 621
        var first = toEpochDay(jy, 1, 1)
        if (epochDay < first) first = toEpochDay(--jy, 1, 1)
        val k = (epochDay - first).toInt()
        return if (k < 186) ShamsiDate(jy, k / 31 + 1, k % 31 + 1)
        else ShamsiDate(jy, (k - 186) / 30 + 7, (k - 186) % 30 + 1)
    }
}
