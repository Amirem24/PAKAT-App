package com.pakat.core.domain.model

/** A date in the Jalali (Persian) calendar. Month 1 = Farvardin. */
data class JalaliDate(val year: Int, val month: Int, val day: Int)

/**
 * Gregorian → Jalali conversion: a direct port of the well-known
 * jalaali arithmetic (Birashk's algorithm with the 33-year-cycle break
 * table), the same reference implementation behind jalaali-js. Pure and
 * table-driven — no Android or locale dependency, so it is fully
 * unit-tested against known calendar pairs (including leap Esfand).
 *
 * Division semantics matter: the reference algorithm uses truncating
 * division (JS `~~`), which Kotlin's Int division matches; [mod] is the
 * matching truncating remainder.
 */
object JalaliCalendar {

    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
        1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    private fun div(a: Int, b: Int): Int = a / b
    private fun mod(a: Int, b: Int): Int = a - div(a, b) * b

    fun toJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val jdn = g2d(gy, gm, gd)
        val g = d2g(jdn)
        var jy = g.year - 621
        val cal = jalCal(jy)
        val jdn1f = g2d(g.year, 3, cal.march)
        var k = jdn - jdn1f
        if (k >= 0) {
            return if (k <= 185) {
                JalaliDate(jy, 1 + div(k, 31), mod(k, 31) + 1)
            } else {
                k -= 186
                JalaliDate(jy, 7 + div(k, 30), mod(k, 30) + 1)
            }
        }
        jy -= 1
        k += 179
        if (cal.leap == 1) k += 1
        return JalaliDate(jy, 7 + div(k, 30), mod(k, 30) + 1)
    }

    private data class JalCal(val leap: Int, val gy: Int, val march: Int)

    private fun jalCal(jy: Int): JalCal {
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        var jm = jp
        for (i in 1 until BREAKS.size) {
            jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) {
            n = n - jump + div(jump + 4, 33) * 33
        }
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return JalCal(leap, gy, march)
    }

    private data class GregorianDate(val year: Int, val month: Int, val day: Int)

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        val d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * mod(gm + 9, 12) + 2, 5) +
            gd - 34840408
        return d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
    }

    private fun d2g(jdn: Int): GregorianDate {
        var j = 4 * jdn + 139361631
        j += div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return GregorianDate(gy, gm, gd)
    }
}
