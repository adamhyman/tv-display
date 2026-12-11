package tv.zman.display

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import tv.zman.display.data.ShulData
import tv.zman.display.data.SheetRepository
import tv.zman.display.data.forDisplay
import tv.zman.display.jewish.DayInfo
import tv.zman.display.power.TvPower
import tv.zman.display.ui.FixedCanvas
import tv.zman.display.ui.MainScreen
import tv.zman.display.ui.MemorialPageSize
import tv.zman.display.ui.MemorialScreen
import tv.zman.display.ui.Palette
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val RefreshMillis = 60 * 60 * 1000L
private const val MainScreenPage = -1
private const val NoticeMillis = 5_000L
private val noticeTimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/** The buttons that download the Google Sheet again: OK on the remote (or Enter on a keyboard). */
private val refreshKeys = setOf(
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_BUTTON_SELECT,
)

/** A short message along the bottom of the screen; [done] ones go away by themselves. */
private data class Notice(val text: String, val done: Boolean)

class MainActivity : ComponentActivity() {
    /** Asks for the Google Sheet to be downloaded now, instead of at the next hourly check. */
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A wall display: never let the TV dim or start its screensaver.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val repository = SheetRepository(applicationContext, BuildConfig.SHEET_ID)
        setContent {
            FixedCanvas {
                DisplayTvApp(repository, refreshRequests)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode !in refreshKeys) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) refreshRequests.trySend(Unit)
        return true
    }
}

@Composable
private fun DisplayTvApp(repository: SheetRepository, refreshRequests: Channel<Unit>) {
    val context = LocalContext.current.applicationContext
    var data by remember { mutableStateOf<ShulData?>(null) }
    var notice by remember { mutableStateOf<Notice?>(null) }
    LaunchedEffect(Unit) {
        var asked = false
        while (true) {
            if (asked) notice = Notice("Updating from the Google Sheet…", done = false)
            val loaded = repository.load()
            data = loaded
            TvPower.schedule(context, loaded.settings)
            if (asked) {
                val text = when {
                    loaded.isDemo -> "No Google Sheet set: showing demo data"
                    loaded.isOffline -> "Couldn't reach the Google Sheet"
                    else -> "Updated " + noticeTimeFormat.format(Instant.now().atZone(loaded.settings.zoneId))
                }
                notice = Notice(text, done = true)
            }
            // Wait for the next check, or until the OK button is pressed.
            asked = withTimeoutOrNull(RefreshMillis) { refreshRequests.receive() } != null
        }
    }
    LaunchedEffect(notice) {
        if (notice?.done == true) {
            delay(NoticeMillis)
            notice = null
        }
    }

    // Ticks at the start of every second.
    val now by produceState(Instant.now()) {
        while (true) {
            delay(1000 - System.currentTimeMillis() % 1000)
            value = Instant.now()
        }
    }

    val shul = data ?: return
    val zonedNow = now.atZone(shul.settings.zoneId)
    val today = zonedNow.toLocalDate()
    val day = remember(shul, today) { DayInfo.compute(shul, today) }
    val upcomingThisWeek = remember(day) {
        day.yahrtzeits.filter { !it.date.isAfter(today.plusDays(7)) }.map { it.entry }.toSet()
    }

    // Alternate between the main screen and a few pages of the memorial board,
    // continuing through the board on each rotation.
    val settings = shul.settings
    val memorialPages = (shul.memorial.size + MemorialPageSize - 1) / MemorialPageSize
    var screen by remember { mutableIntStateOf(MainScreenPage) }
    // Counts each time the main screen comes back; "{a|b|c}" choices in the sheet change with it.
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(memorialPages, settings.mainScreenSeconds, settings.memorialPageSeconds, settings.memorialPagesPerRotation) {
        var nextPage = 0
        while (true) {
            screen = MainScreenPage
            round++
            delay(settings.mainScreenSeconds * 1000L)
            repeat(minOf(settings.memorialPagesPerRotation, memorialPages)) {
                screen = nextPage
                delay(settings.memorialPageSeconds * 1000L)
                nextPage = (nextPage + 1) % memorialPages
            }
        }
    }

    val shown = remember(shul, round) { shul.forDisplay(round) }
    Box(Modifier.fillMaxSize()) {
        Crossfade(screen, label = "screen") { page ->
            if (page == MainScreenPage || page >= memorialPages) {
                MainScreen(shown, day, zonedNow)
            } else {
                MemorialScreen(shown, page, upcomingThisWeek)
            }
        }
        Crossfade(notice?.text, Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp), label = "notice") { text ->
            if (text != null) {
                Text(
                    text,
                    color = Palette.Text,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .background(Palette.Highlight, RoundedCornerShape(8.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}
