package tv.zman.display.power

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import tv.zman.display.BuildConfig
import tv.zman.display.DisplayLauncher
import tv.zman.display.data.Settings
import tv.zman.display.data.SheetRepository
import java.time.Instant
import kotlin.concurrent.thread

private const val Tag = "DisplayTvPower"
private const val ExtraAction = "tv.zman.display.power.ACTION"
private const val ExtraTime = "tv.zman.display.power.TIME"

/**
 * Switches the TV on and off on the schedule in the Settings tab.
 *
 * "On" wakes the Streamer by opening the display; over HDMI-CEC it then switches the TV on. A
 * Roku TV is also told to power on over the network ([RokuTv]).
 *
 * "Off" puts the Streamer to sleep. Over HDMI-CEC it then asks the TV to go to standby, but
 * Roku TVs ignore that and just show "looking for signal", so a Roku TV is first told to power
 * off over the network.
 *
 * Putting the Streamer to sleep needs the app to be a device admin, granted once over adb:
 *   adb shell dpm set-active-admin tv.zman.display/.power.TvAdmin
 */
object TvPower {

    /** Sets an alarm for the next on/off switch after [after], replacing any earlier one. */
    fun schedule(context: Context, settings: Settings, after: Instant = Instant.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, TvPowerReceiver::class.java)
        val event = TvSchedule.next(settings, after.atZone(settings.zoneId))
        if (event == null) {
            PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let(alarms::cancel)
            return
        }

        val at = event.time.toInstant().toEpochMilli()
        intent.putExtra(ExtraAction, event.action.name).putExtra(ExtraTime, at)
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
        Log.i(Tag, "Next: TV ${event.action} at ${event.time}")
    }

    /** True if the schedule says the TV should be off right now. */
    fun shouldBeOff(settings: Settings, now: Instant = Instant.now()) =
        TvSchedule.latest(settings, now.atZone(settings.zoneId))?.action == TvPowerAction.OFF

    /**
     * Switches the TV off, then puts the Streamer to sleep. False if neither could be done.
     * Uses the network: never call it on the main thread.
     */
    fun turnOff(context: Context, settings: Settings): Boolean {
        val tvOff = RokuTv.press(context, settings, RokuTv.PowerOff)
        val policy = context.getSystemService(DevicePolicyManager::class.java)
        if (!policy.isAdminActive(ComponentName(context, TvAdmin::class.java))) {
            Log.w(Tag, "Can't put the Streamer to sleep: run adb shell dpm set-active-admin tv.zman.display/.power.TvAdmin")
            return tvOff
        }
        policy.lockNow()
        return true
    }

    /**
     * Switches the TV on and opens the display, waking the Streamer. Uses the network: never call
     * it on the main thread. Finishes [pending] when done.
     */
    fun turnOn(context: Context, settings: Settings, pending: BroadcastReceiver.PendingResult) {
        RokuTv.press(context, settings, RokuTv.PowerOn)
        Handler(Looper.getMainLooper()).post { DisplayLauncher.open(context, wake = true, pending = pending) }
    }
}

/** Fires at each scheduled switch, then sets the alarm for the one after it. */
class TvPowerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val action = intent.getStringExtra(ExtraAction)?.let { runCatching { TvPowerAction.valueOf(it) }.getOrNull() }
        val due = Instant.ofEpochMilli(intent.getLongExtra(ExtraTime, 0))
        Log.i(Tag, "TV $action (due $due)")

        val settings = SheetRepository(app, BuildConfig.SHEET_ID).savedSettings()
        TvPower.schedule(app, settings, after = maxOf(Instant.now(), due))

        if (action == null) return
        val pending = goAsync()
        thread {
            when (action) {
                TvPowerAction.OFF -> try {
                    TvPower.turnOff(app, settings)
                } finally {
                    pending.finish()
                }
                TvPowerAction.ON -> TvPower.turnOn(app, settings, pending)
            }
        }
    }
}

/** Lets the app put the device to sleep. It asks for nothing else. */
class TvAdmin : DeviceAdminReceiver()
