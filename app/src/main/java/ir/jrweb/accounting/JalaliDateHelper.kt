package ir.jrweb.accounting

import java.util.Calendar
import java.util.GregorianCalendar

data class JalaliDate(val year: Int, val month: Int, val day: Int) {
    fun format(): String = String.format("%04d/%02d/%02d", year, month, day)

    fun shortFormat(): String = String.format("%02d/%02d", month, day)

    fun toComparableInt(): Int = year * 10000 + month * 100 + day

    companion object {
        fun parse(dateStr: String): JalaliDate? {
            val parts = dateStr.trim().split("/", "-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return JalaliDate(y, m, d)
        }
    }
}

object JalaliCalendarUtil {
    private val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val weekDays = arrayOf(
        "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه", "شنبه"
    )

    fun getMonthName(month: Int): String = monthNames.getOrElse(month - 1) { "" }

    fun today(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun getDayOfWeekName(jDate: JalaliDate): String {
        val g = jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val cal = GregorianCalendar(g[0], g[1] - 1, g[2])
        return weekDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
    }

    fun addDays(jDate: JalaliDate, days: Int): JalaliDate {
        val g = jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val cal = GregorianCalendar(g[0], g[1] - 1, g[2])
        cal.add(Calendar.DAY_OF_MONTH, days)
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun getWeekRange(jDate: JalaliDate): Pair<JalaliDate, JalaliDate> {
        val g = jalaliToGregorian(jDate.year, jDate.month, jDate.day)
        val cal = GregorianCalendar(g[0], g[1] - 1, g[2])
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val offsetFromSaturday = if (dow == Calendar.SATURDAY) 0 else dow
        val start = addDays(jDate, -offsetFromSaturday)
        val end = addDays(start, 6)
        return Pair(start, end)
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) (gy + 1) else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + (days / 31) else 7 + ((days - 186) / 30)
        val jd = 1 + (if (days < 186) (days % 31) else ((days - 186) % 30))
        return JalaliDate(jy, jm, jd)
    }

    fun jalaliToGregorian(jyInput: Int, jm: Int, jd: Int): IntArray {
        val jy = jyInput + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
                (if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186)
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days--
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return intArrayOf(gy, gm, gd)
    }
}
