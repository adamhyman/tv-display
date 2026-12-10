package tv.zman.display.jewish

import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import tv.zman.display.data.HebrewMonth
import tv.zman.display.data.MemorialEntry
import java.time.LocalDate

data class UpcomingYahrtzeit(val entry: MemorialEntry, val date: LocalDate, val hebrewDate: String)

/** Yahrtzeits falling from [today] through [daysAhead] days later, soonest first. */
fun upcomingYahrtzeits(
    entries: List<MemorialEntry>,
    today: LocalDate,
    daysAhead: Int,
    adarInLeapYear: HebrewMonth,
): List<UpcomingYahrtzeit> {
    val end = today.plusDays(daysAhead.toLong())
    val thisYear = jewishCalendar(today).jewishYear
    return entries.flatMap { entry ->
        (thisYear..thisYear + 1).mapNotNull { year ->
            val observed = observedDate(entry, year, adarInLeapYear) ?: return@mapNotNull null
            val date = observed.toLocalDate()
            if (date.isBefore(today) || date.isAfter(end)) return@mapNotNull null
            UpcomingYahrtzeit(entry, date, formatDayAndMonth(observed.jewishDayOfMonth, monthName(observed)))
        }
    }.sortedBy { it.date }
}

/**
 * The date a yahrtzeit is observed in [hebrewYear].
 *
 * - Adar in a regular year → Adar I or Adar II in a leap year, per the shul's [adarInLeapYear] setting.
 * - Adar I / Adar II → plain Adar in a regular year.
 * - 30 Cheshvan / 30 Kislev in a year where that month has 29 days → 1st of the next month.
 * - 30 Adar I in a regular year → 30 Shevat.
 */
fun observedDate(entry: MemorialEntry, hebrewYear: Int, adarInLeapYear: HebrewMonth): JewishDate? {
    val day = entry.day ?: return null
    val month = entry.month ?: return null
    val leap = JewishDate(hebrewYear, JewishDate.TISHREI, 1).isJewishLeapYear

    val observedMonth = when (month) {
        HebrewMonth.ADAR -> if (leap) adarInLeapYear.number else JewishDate.ADAR
        HebrewMonth.ADAR_I -> JewishDate.ADAR
        HebrewMonth.ADAR_II -> if (leap) JewishDate.ADAR_II else JewishDate.ADAR
        else -> month.number
    }

    val daysInMonth = JewishDate(hebrewYear, observedMonth, 1).daysInJewishMonth
    return when {
        day <= daysInMonth -> JewishDate(hebrewYear, observedMonth, day)
        month == HebrewMonth.ADAR_I -> JewishDate(hebrewYear, JewishDate.SHEVAT, 30)
        month == HebrewMonth.CHESHVAN || month == HebrewMonth.KISLEV ->
            JewishDate(hebrewYear, observedMonth + 1, 1)
        else -> JewishDate(hebrewYear, observedMonth, daysInMonth)
    }
}

/** e.g. "ז׳ טבת" for an entry on the memorial board. */
fun MemorialEntry.hebrewDateText(): String {
    val day = day ?: return ""
    val month = month ?: return ""
    return formatDayAndMonth(day, month.hebrew)
}

private fun formatDayAndMonth(day: Int, monthName: String) =
    "${hebrewFormatter.formatHebrewNumber(day)} $monthName"

private fun monthName(date: JewishDate) = when {
    date.jewishMonth == JewishDate.ADAR && date.isJewishLeapYear -> HebrewMonth.ADAR_I.hebrew
    else -> HebrewMonth.entries.first { it.number == date.jewishMonth }.hebrew
}

fun jewishCalendar(date: LocalDate, inIsrael: Boolean = false) = JewishCalendar().apply {
    setGregorianDate(date.year, date.monthValue - 1, date.dayOfMonth)
    this.inIsrael = inIsrael
}

private fun JewishDate.toLocalDate(): LocalDate =
    LocalDate.of(gregorianYear, gregorianMonth + 1, gregorianDayOfMonth)
