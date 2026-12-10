package tv.zman.display

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import tv.zman.display.power.WakeActivity

/**
 * Opens the display from the background: at startup, and when the TV is scheduled to switch on.
 *
 * Android blocks apps from opening themselves in the background. An app that may "display
 * over other apps" is allowed to, but only while one of its windows is showing, so this
 * briefly shows a 1-pixel overlay, opens the display, then removes the overlay.
 *
 * Google TV has no on-screen setting for "display over other apps", so it's granted once over adb:
 *   adb shell appops set tv.zman.display SYSTEM_ALERT_WINDOW allow
 */
object DisplayLauncher {
    /**
     * Must be called on the main thread. Finishes [pending] when done. With [wake], also wakes
     * the device, and so the TV, through [WakeActivity].
     */
    fun open(context: Context, wake: Boolean, pending: BroadcastReceiver.PendingResult) {
        val app = context.applicationContext
        val launch = Intent(app, if (wake) WakeActivity::class.java else MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (!Settings.canDrawOverlays(app)) {
            try {
                app.startActivity(launch) // Likely blocked, but harmless to try.
            } finally {
                pending.finish()
            }
            return
        }

        val windowManager = app.getSystemService(WindowManager::class.java)
        val pixel = View(app)
        windowManager.addView(
            pixel,
            WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            ),
        )

        // Give the overlay a moment to be shown before opening the display.
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                app.startActivity(launch)
            } finally {
                windowManager.removeView(pixel)
                pending.finish()
            }
        }, 1_000)
    }
}
