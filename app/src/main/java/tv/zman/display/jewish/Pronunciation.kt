package tv.zman.display.jewish

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import java.util.EnumMap

/** KosherJava's Ashkenazi transliterations, word by word, in Sephardi / modern pronunciation. */
private val sephardiWords = mapOf(
    // Months and holidays
    "Teves" to "Tevet",
    "Shavuos" to "Shavuot",
    "Succos" to "Sukkot",
    "Atzeres" to "Atzeret",
    "Simchas" to "Simchat",
    "Tishah" to "Tisha",
    // Parashiyot
    "Bereshis" to "Bereshit",
    "Toldos" to "Toldot",
    "Shemos" to "Shemot",
    "Yisro" to "Yitro",
    "Sisa" to "Tisa",
    "Achrei" to "Acharei",
    "Mos" to "Mot",
    "Shmini" to "Shemini",
    "Bechukosai" to "Bechukotai",
    "Nasso" to "Naso",
    "Beha'aloscha" to "Beha'alotcha",
    "Sh'lach" to "Shelach",
    "Chukas" to "Chukat",
    "Matos" to "Matot",
    "Vaeschanan" to "Vaetchanan",
    "Seitzei" to "Tetze",
    "Savo" to "Tavo",
    "Vezos" to "Vezot",
    "Habracha" to "Haberacha",
)

private fun sephardi(text: String) = text.split(" ").joinToString(" ") { sephardiWords[it] ?: it }

/** Switches a formatter's English month, holiday and parasha names to Sephardi / modern pronunciation. */
fun HebrewDateFormatter.useSephardiPronunciation() = apply {
    transliteratedMonthList = transliteratedMonthList.map(::sephardi).toTypedArray()
    transliteratedHolidayList = transliteratedHolidayList.map(::sephardi).toTypedArray()
    transliteratedParshiosList = EnumMap(transliteratedParshiosList.mapValues { sephardi(it.value) })
}
