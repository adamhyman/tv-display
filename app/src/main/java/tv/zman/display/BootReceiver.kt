package tv.zman.display

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import tv.zman.display.data.SheetRepository
import tv.zman.display.power.TvPower
import kotlin.concurrent.thread

/**
 * Opens the display when the TV starts up, so it comes back by itself after a power cut.
 * If the Streamer starts during the scheduled off hours, it goes back to sleep instead.
 *
 * Alarms don't survive a restart or an app update, so this also sets the next on/off switch.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val settings = SheetRepository(app, BuildConfig.SHEET_ID).savedSettings()
        TvPower.schedule(app, settings)

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        if (!TvPower.shouldBeOff(settings)) {
            DisplayLauncher.open(app, wake = false, pending = pending)
            return
        }
        thread {
            if (TvPower.turnOff(app, settings)) {
                pending.finish()
            } else {
                Handler(Looper.getMainLooper()).post { DisplayLauncher.open(app, wake = false, pending = pending) }
            }
        }
    }
}
