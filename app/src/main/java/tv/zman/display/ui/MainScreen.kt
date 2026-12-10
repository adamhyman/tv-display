package tv.zman.display.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tv.zman.display.R
import tv.zman.display.data.ShulData
import tv.zman.display.jewish.DayInfo
import tv.zman.display.jewish.UpcomingYahrtzeit
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val clockFormat = DateTimeFormatter.ofPattern("h:mm")
private val amPmFormat = DateTimeFormatter.ofPattern("a")
private val longDateFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")
private val shortDateFormat = DateTimeFormatter.ofPattern("EEE, MMM d")
private val updatedFormat = DateTimeFormatter.ofPattern("MMM d, h:mm a")

@Composable
fun MainScreen(data: ShulData, day: DayInfo, now: ZonedDateTime) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Header(data, day, now)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ZmanimCard(day, data, Modifier.weight(1f))
            DaveningCard(data, Modifier.weight(1f))
            YahrtzeitCard(day.yahrtzeits, now.toLocalDate(), Modifier.weight(1.15f))
        }
        Footer(data)
    }
}

@Composable
private fun Header(data: ShulData, day: DayInfo, now: ZonedDateTime) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Image(
                painterResource(R.drawable.logo),
                contentDescription = data.settings.shulName,
                modifier = Modifier.height(64.dp),
                colorFilter = ColorFilter.tint(Palette.Gold),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Label(now.format(clockFormat), 54.sp, Palette.Text, FontWeight.Light)
            Label(now.format(amPmFormat), 18.sp, Palette.Muted, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Label(day.hebrewDate, 22.sp, Palette.Text)
            Label("${now.format(longDateFormat)} · ${day.hebrewDateEnglish}", 12.sp, Palette.Muted)
            Label(listOf(day.parsha, day.specialDay).filter { it.isNotBlank() }.joinToString(" · "), 14.sp, Palette.Gold)
        }
    }
}

@Composable
private fun ZmanimCard(day: DayInfo, data: ShulData, modifier: Modifier) {
    Card("Zmanim", "זמנים", modifier) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
            day.zmanim.forEach { zman ->
                val color = if (zman.highlight) Palette.Gold else Palette.Text
                Row {
                    Label(zman.name, 14.sp, color, modifier = Modifier.weight(1f))
                    Label(zman.format(data.settings.zoneId), 14.sp, color, FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DaveningCard(data: ShulData, modifier: Modifier) {
    Card("Davening Times", "זמני תפילה", modifier) {
        data.davening.groupBy { it.section }.forEach { (section, times) ->
            if (section.isNotBlank()) {
                Label(section, 13.sp, Palette.Gold, FontWeight.SemiBold, Modifier.padding(top = 6.dp, bottom = 2.dp))
            }
            times.forEach { time ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Label(time.name, 15.sp, Palette.Text, modifier = Modifier.weight(1f))
                    Label(time.time, 15.sp, Palette.Text, FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun YahrtzeitCard(yahrtzeits: List<UpcomingYahrtzeit>, today: LocalDate, modifier: Modifier) {
    Card("Upcoming Yahrtzeits", "יארצייט", modifier) {
        if (yahrtzeits.isEmpty()) {
            Label("No yahrtzeits in the coming weeks", 14.sp, Palette.Muted)
            return@Card
        }
        PagedItems(yahrtzeits, pageSize = 6, intervalMillis = 8_000, Modifier.weight(1f)) { y ->
            val isToday = y.date == today
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isToday) Palette.Highlight else Color.Transparent)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(y.entry.englishName, 15.sp, Palette.Text)
                    Label(y.entry.hebrewName, 13.sp, Palette.Muted)
                }
                Column(horizontalAlignment = Alignment.End) {
                    val whenText = when (y.date) {
                        today -> "Today"
                        today.plusDays(1) -> "Tomorrow"
                        else -> y.date.format(shortDateFormat)
                    }
                    Label(whenText, 13.sp, if (isToday) Palette.Gold else Palette.Text)
                    Label(y.hebrewDate, 13.sp, Palette.Gold)
                }
            }
        }
    }
}

@Composable
private fun Footer(data: ShulData) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(data.settings.message, 15.sp, Palette.Text, modifier = Modifier.weight(1f))
        val status = when {
            data.isDemo -> "Demo data — connect a Google Sheet"
            data.isOffline && data.lastUpdated != null ->
                "Offline · last updated ${data.lastUpdated.atZone(data.settings.zoneId).format(updatedFormat)}"
            data.isOffline -> "Offline · can't reach the Google Sheet"
            else -> ""
        }
        Label(status, 11.sp, Palette.Muted)
    }
}

@Composable
fun Card(title: String, hebrewTitle: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(title, 18.sp, Palette.Gold, FontWeight.SemiBold, Modifier.weight(1f))
            Label(hebrewTitle, 18.sp, Palette.Gold)
        }
        Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(Palette.Gold.copy(alpha = 0.35f)))
        content()
    }
}

/** Shows [items] a page at a time, moving to the next page every [intervalMillis]. */
@Composable
fun <T> PagedItems(
    items: List<T>,
    pageSize: Int,
    intervalMillis: Long,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val pages = items.chunked(pageSize)
    var page by remember(pages.size) { mutableIntStateOf(0) }
    LaunchedEffect(pages.size) {
        while (pages.size > 1) {
            delay(intervalMillis)
            page = (page + 1) % pages.size
        }
    }
    Column(modifier) {
        Crossfade(page, Modifier.weight(1f), label = "page") { p ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                pages.getOrElse(p) { emptyList() }.forEach { itemContent(it) }
            }
        }
        if (pages.size > 1) {
            Label("${page + 1} / ${pages.size}", 11.sp, Palette.Muted, modifier = Modifier.align(Alignment.End))
        }
    }
}

/** Single-line text. Hebrew is left-aligned like English so names line up in lists. */
@Composable
fun Label(
    text: String,
    size: TextUnit,
    color: Color,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier,
        color = color,
        fontSize = size,
        fontWeight = weight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Left,
    )
}
