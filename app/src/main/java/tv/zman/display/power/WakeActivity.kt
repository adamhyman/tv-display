package tv.zman.display.power

import android.app.Activity
import android.content.Intent
import tv.zman.display.MainActivity

/**
 * Opened at the scheduled on time to wake the Streamer, which switches the TV on over HDMI-CEC.
 *
 * Android only wakes the screen for an activity marked turnScreenOn (see the manifest) as it's
 * newly shown. The display is usually already the top activity, so asking it to wake would
 * do nothing; this short-lived activity is always new. It hands over to the display at once.
 */
class WakeActivity : Activity() {
    override fun onResume() {
        super.onResume()
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}
