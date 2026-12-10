package tv.zman.display.power

import tv.zman.display.data.Settings
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class TvPowerAction { ON, OFF }

data class TvPowerEvent(val action: TvPowerAction, val time: ZonedDateTime)

/**
 * The weekly on/off times from the Settings tab ("TvOnSunday", "TvOffSunday", ...), in the
 * shul's time zone. Each one is a single switch at that moment, like a timer: a blank day
 * leaves the TV as it is, and someone can still turn it on or off by hand in between.
 */
object TvSchedule {
    /** The first switch strictly after [after], or null if no times are set. */
    fun next(settings: Settings, after: ZonedDateTime): TvPowerEvent? {
        val start = after.toLocalDate()
        return events(settings, start.minusDays(1), start.plusDays(8), after.zone)
            .firstOrNull { it.time.isAfter(after) }
    }

    /** The most recent switch at or before [now], or null if no times are set. */
    fun latest(settings: Settings, now: ZonedDateTime): TvPowerEvent? {
        val today = now.toLocalDate()
        return events(settings, today.minusDays(8), today.plusDays(1), now.zone)
            .lastOrNull { !it.time.isAfter(now) }
    }

    private fun events(settings: Settings, from: LocalDate, to: LocalDate, zone: ZoneId): List<TvPowerEvent> =
        generateSequence(from) { it.plusDays(1) }
            .takeWhile { !it.isAfter(to) }
            .flatMap { date ->
                settings.tvOnTimes(date.dayOfWeek).map { TvPowerEvent(TvPowerAction.ON, date.atTime(it).atZone(zone)) } +
                    settings.tvOffTimes(date.dayOfWeek).map { TvPowerEvent(TvPowerAction.OFF, date.atTime(it).atZone(zone)) }
            }
            .sortedBy { it.time }
            .toList()
}
