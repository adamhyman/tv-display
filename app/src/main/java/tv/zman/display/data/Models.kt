package tv.zman.display.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Everything the display needs from the Google Sheet. */
data class ShulData(
    val settings: Settings,
    val davening: List<DaveningTime>,
    val memorial: List<MemorialEntry>,
    /** True when running on the built-in demo data (no sheet configured). */
    val isDemo: Boolean,
    /** When the sheet was last downloaded successfully, or null if it never was. */
    val lastUpdated: Instant?,
    /** True when the latest download failed and saved data is being shown. */
    val isOffline: Boolean,
)

/** One row of the "Davening" tab, shown grouped by [section]. */
data class DaveningTime(val section: String, val name: String, val time: String)

/** One row of the "Memorial" tab. [day]/[month] are null if the sheet has an unreadable date. */
data class MemorialEntry(
    val englishName: String,
    val hebrewName: String,
    val day: Int?,
    val month: HebrewMonth?,
    val year: String,
)

/**
 * The "Settings" tab: a list of Setting / Value rows. Keys are case-insensitive. If a setting
 * is on more than one row, the last one counts, except for the TV times, which use them all.
 */
class Settings(rows: List<Pair<String, String>>) {
    private val values = rows.groupBy({ it.first.trim().lowercase() }, { it.second.trim() })

    /** A copy with every value passed through [transform]. */
    fun mapValues(transform: (String) -> String) =
        Settings(values.flatMap { (key, list) -> list.map { key to transform(it) } })

    private fun all(key: String) = values[key.lowercase()].orEmpty().filter { it.isNotEmpty() }
    private fun get(key: String) = all(key).lastOrNull()
    private fun double(key: String, default: Double) = get(key)?.toDoubleOrNull() ?: default
    private fun int(key: String, default: Int) = get(key)?.toIntOrNull() ?: default
    private fun yes(key: String) = get(key)?.lowercase() in setOf("yes", "y", "true", "1")

    val shulName get() = get("ShulName") ?: "Our Shul"
    val locationName get() = get("LocationName") ?: ""
    val latitude get() = double("Latitude", 40.7128)
    val longitude get() = double("Longitude", -74.0060)
    val elevationMeters get() = double("ElevationMeters", 0.0)
    val zoneId: ZoneId
        get() = get("TimeZone")?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
    val candleLightingMinutes get() = int("CandleLightingMinutes", 18)
    val inIsrael get() = yes("InIsrael")

    /** Which Adar to use in a leap year for someone who passed away in Adar of a regular year. */
    val adarInLeapYear: HebrewMonth
        get() = if (HebrewMonth.parse(get("AdarYahrtzeitInLeapYear") ?: "") == HebrewMonth.ADAR_II) {
            HebrewMonth.ADAR_II
        } else {
            HebrewMonth.ADAR_I
        }

    val message get() = get("Message") ?: ""
    val yahrtzeitDaysAhead get() = int("YahrtzeitDaysAhead", 30)
    val mainScreenSeconds get() = int("MainScreenSeconds", 60).coerceAtLeast(5)
    val memorialPageSeconds get() = int("MemorialPageSeconds", 15).coerceAtLeast(3)
    val memorialPagesPerRotation get() = int("MemorialPagesPerRotation", 2).coerceAtLeast(0)

    /**
     * When the TV switches itself on that day ("TvOnSunday"). There can be several, in one
     * cell ("6:00 AM, 1:30 PM") or on repeated rows; none leaves the TV alone that day.
     */
    fun tvOnTimes(day: DayOfWeek) = times("TvOn" + day.englishName())

    /** When the TV switches itself off that day ("TvOffSunday"), like [tvOnTimes]. */
    fun tvOffTimes(day: DayOfWeek) = times("TvOff" + day.englishName())

    /** The Roku TV's network address, if the TV shouldn't just be found on the network. */
    val rokuTvAddress get() = get("RokuTvAddress")

    private fun times(key: String) = all(key).flatMap { it.split(',', ';', '\n') }.mapNotNull(::parseClockTime)

    private fun DayOfWeek.englishName() = getDisplayName(TextStyle.FULL, Locale.US)
}

private val clockTimePattern = Regex("""(\d{1,2})(?::(\d{2}))?\s*(?:([ap])\.?\s*m?\.?)?""", RegexOption.IGNORE_CASE)

/** Reads a time as a gabbai might type it: "6:00 AM", "6am", "10:30 p.m.", "18:30". */
internal fun parseClockTime(text: String): LocalTime? {
    val match = clockTimePattern.matchEntire(text.trim()) ?: return null
    val (hourText, minuteText, amPm) = match.destructured
    var hour = hourText.toInt()
    val minute = minuteText.ifEmpty { "0" }.toInt()
    if (minute > 59) return null
    when (amPm.lowercase()) {
        "a" -> if (hour in 1..12) hour %= 12 else return null
        "p" -> if (hour in 1..12) hour = hour % 12 + 12 else return null
        else -> if (hour > 23) return null
    }
    return LocalTime.of(hour, minute)
}

/** Hebrew months as written in the sheet. [number] uses KosherJava's numbering (Nissan = 1). */
enum class HebrewMonth(val number: Int, val hebrew: String, private vararg val spellings: String) {
    NISSAN(1, "ניסן", "nissan", "nisan", "ניסן"),
    IYAR(2, "אייר", "iyar", "iyyar", "אייר"),
    SIVAN(3, "סיון", "sivan", "סיון", "סיוון"),
    TAMMUZ(4, "תמוז", "tammuz", "tamuz", "תמוז"),
    AV(5, "אב", "av", "menachemav", "אב"),
    ELUL(6, "אלול", "elul", "אלול"),
    TISHREI(7, "תשרי", "tishrei", "tishri", "תשרי"),
    CHESHVAN(8, "חשון", "cheshvan", "heshvan", "marcheshvan", "חשון", "חשוון"),
    KISLEV(9, "כסלו", "kislev", "כסלו"),
    TEVES(10, "טבת", "teves", "tevet", "טבת"),
    SHEVAT(11, "שבט", "shevat", "shvat", "שבט"),
    ADAR(12, "אדר", "adar", "אדר"),
    ADAR_I(12, "אדר א׳", "adari", "adar1", "adara", "אדרא"),
    ADAR_II(13, "אדר ב׳", "adarii", "adar2", "adarb", "veadar", "אדרב");

    companion object {
        fun parse(text: String): HebrewMonth? {
            val key = text.lowercase().filter { it.isLetterOrDigit() }
            return entries.firstOrNull { key in it.spellings }
        }
    }
}
