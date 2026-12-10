package tv.zman.display.jewish

import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import tv.zman.display.data.ShulData
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

internal val hebrewFormatter = HebrewDateFormatter().apply { isHebrewFormat = true }
private val englishFormatter = HebrewDateFormatter().useSephardiPronunciation()
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a")

/**
 * A zman to display. [roundUp] rounds the time to the next minute (for times you must
 * wait until); otherwise seconds are dropped (for deadlines), so the displayed minute is
 * always on the safe side.
 */
data class Zman(val name: String, val time: Date?, val roundUp: Boolean, val highlight: Boolean = false) {
    fun format(zone: ZoneId): String {
        val t = time ?: return "—"
        var zoned = t.toInstant().atZone(zone)
        if (roundUp && (zoned.second > 0 || zoned.nano > 0)) zoned = zoned.plusMinutes(1)
        return zoned.truncatedTo(ChronoUnit.MINUTES).format(timeFormat)
    }
}

/** Everything about one calendar day that the display shows. */
data class DayInfo(
    val hebrewDate: String,
    val hebrewDateEnglish: String,
    val parsha: String,
    val parshaHebrew: String,
    val specialDay: String,
    val zmanim: List<Zman>,
    val yahrtzeits: List<UpcomingYahrtzeit>,
) {
    companion object {
        fun compute(data: ShulData, date: LocalDate): DayInfo {
            val settings = data.settings
            val today = jewishCalendar(date, settings.inIsrael)
            val shabbos = jewishCalendar(date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)), settings.inIsrael)

            // On a Shabbos that is Yom Tov there is no weekly parsha; show the Yom Tov instead.
            val parsha = englishFormatter.formatParsha(shabbos)
                .ifEmpty { englishFormatter.formatYomTov(shabbos) }
            val parshaHebrew = hebrewFormatter.formatParsha(shabbos)
                .ifEmpty { hebrewFormatter.formatYomTov(shabbos) }

            val specialDay = listOf(
                englishFormatter.formatYomTov(today),
                englishFormatter.formatRoshChodesh(today),
                englishFormatter.formatOmer(today),
            ).filter { it.isNotBlank() }.distinct().joinToString(" · ")

            return DayInfo(
                hebrewDate = hebrewFormatter.format(today),
                hebrewDateEnglish = englishFormatter.format(today),
                parsha = if (shabbos.parshah == JewishCalendar.Parsha.NONE) parsha else "Parashat $parsha",
                parshaHebrew = if (shabbos.parshah == JewishCalendar.Parsha.NONE) parshaHebrew else "פרשת $parshaHebrew",
                specialDay = specialDay,
                zmanim = computeZmanim(data, date),
                yahrtzeits = upcomingYahrtzeits(
                    data.memorial, date, settings.yahrtzeitDaysAhead, settings.adarInLeapYear,
                ),
            )
        }

        private fun computeZmanim(data: ShulData, date: LocalDate): List<Zman> {
            val settings = data.settings
            val timeZone = TimeZone.getTimeZone(settings.zoneId)
            val location = GeoLocation(
                settings.locationName.ifEmpty { settings.shulName },
                settings.latitude,
                settings.longitude,
                settings.elevationMeters,
                timeZone,
            )
            val zc = ComplexZmanimCalendar(location).apply {
                calendar = Calendar.getInstance(timeZone).apply {
                    clear()
                    set(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0)
                }
                candleLightingOffset = settings.candleLightingMinutes.toDouble()
            }

            // Candle lighting before shkiah: Erev Shabbos, or Erev Yom Tov that isn't on Shabbos.
            val jewishDay = jewishCalendar(date, settings.inIsrael)
            val showCandleLighting = date.dayOfWeek == DayOfWeek.FRIDAY ||
                (jewishDay.isErevYomTov && date.dayOfWeek != DayOfWeek.SATURDAY)

            return listOfNotNull(
                Zman("Alot HaShachar", zc.alos72, roundUp = true),
                Zman("Misheyakir", zc.misheyakir10Point2Degrees, roundUp = true),
                Zman("Netz HaChama", zc.sunrise, roundUp = true),
                Zman("Sof Zman Shema (MGA)", zc.sofZmanShmaMGA, roundUp = false),
                Zman("Sof Zman Shema (GRA)", zc.sofZmanShmaGRA, roundUp = false),
                Zman("Sof Zman Tefilah (GRA)", zc.sofZmanTfilaGRA, roundUp = false),
                Zman("Chatzot", zc.chatzos, roundUp = true),
                Zman("Mincha Gedolah", zc.minchaGedola, roundUp = true),
                Zman("Plag HaMincha", zc.plagHamincha, roundUp = true),
                if (showCandleLighting) {
                    Zman("Candle Lighting", zc.candleLighting, roundUp = false, highlight = true)
                } else {
                    null
                },
                Zman("Shekiah", zc.sunset, roundUp = false),
                Zman("Tzeit HaKochavim", zc.tzais, roundUp = true),
            )
        }
    }
}
