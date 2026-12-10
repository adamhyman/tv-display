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

/**
 * Opens the display when the TV starts up, so it comes back by itself after a power cut.
 *
 * Android blocks apps from opening themselves in the background. An app that may "display
 * over other apps" is allowed to, but only while one of its windows is showing, so this
 * briefly shows a 1-pixel overlay, opens the display, then removes the overlay.
 *
 * Google TV has no on-screen setting for "display over other apps", so it's granted once over adb:
 *   adb shell appops set tv.zman.display SYSTEM_ALERT_WINDOW allow
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext
        val launch = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (!Settings.canDrawOverlays(app)) {
            app.startActivity(launch) // Likely blocked, but harmless to try.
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
        val pending = goAsync()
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
