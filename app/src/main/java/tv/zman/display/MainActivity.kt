package tv.zman.display

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import tv.zman.display.data.ShulData
import tv.zman.display.data.SheetRepository
import tv.zman.display.jewish.DayInfo
import tv.zman.display.power.TvPower
import tv.zman.display.ui.FixedCanvas
import tv.zman.display.ui.MainScreen
import tv.zman.display.ui.MemorialPageSize
import tv.zman.display.ui.MemorialScreen
import java.time.Instant

private const val RefreshMillis = 10 * 60 * 1000L
private const val MainScreenPage = -1

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A wall display: never let the TV dim or start its screensaver.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val repository = SheetRepository(applicationContext, BuildConfig.SHEET_ID)
        setContent {
            FixedCanvas {
                DisplayTvApp(repository)
            }
        }
    }
}

@Composable
private fun DisplayTvApp(repository: SheetRepository) {
    val context = LocalContext.current.applicationContext
    var data by remember { mutableStateOf<ShulData?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            data = repository.load().also { TvPower.schedule(context, it.settings) }
            delay(RefreshMillis)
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
    LaunchedEffect(memorialPages, settings.mainScreenSeconds, settings.memorialPageSeconds, settings.memorialPagesPerRotation) {
        var nextPage = 0
        while (true) {
            screen = MainScreenPage
            delay(settings.mainScreenSeconds * 1000L)
            repeat(minOf(settings.memorialPagesPerRotation, memorialPages)) {
                screen = nextPage
                delay(settings.memorialPageSeconds * 1000L)
                nextPage = (nextPage + 1) % memorialPages
            }
        }
    }

    Crossfade(screen, label = "screen") { page ->
        if (page == MainScreenPage || page >= memorialPages) {
            MainScreen(shul, day, zonedNow)
        } else {
            MemorialScreen(shul, page, upcomingThisWeek)
        }
    }
}
