package tv.zman.display.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tv.zman.display.data.MemorialEntry
import tv.zman.display.data.ShulData
import tv.zman.display.jewish.hebrewDateText

const val MemorialColumns = 4
const val MemorialRows = 7
const val MemorialPageSize = MemorialColumns * MemorialRows

/**
 * One page of the memorial board. Names read down each column, in the order of the
 * sheet. Names whose yahrtzeit is in the next week are highlighted.
 */
@Composable
fun MemorialScreen(data: ShulData, page: Int, upcomingThisWeek: Set<MemorialEntry>) {
    val pages = data.memorial.chunked(MemorialPageSize)
    val entries = pages.getOrElse(page) { emptyList() }
    // Spread a partly filled last page across the columns instead of stacking it in the first.
    val columns = entries.chunked(((entries.size + MemorialColumns - 1) / MemorialColumns).coerceAtLeast(1))

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("In Loving Memory", 26.sp, Palette.Gold, FontWeight.SemiBold, Modifier.weight(1f))
            Label("לזכר נשמת", 26.sp, Palette.Gold, FontWeight.SemiBold)
        }
        Row {
            Label("${data.settings.shulName} Memorial Board", 13.sp, Palette.Muted, modifier = Modifier.weight(1f))
            Label("Page ${page + 1} of ${pages.size}", 13.sp, Palette.Muted)
        }
        Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(1.dp).background(Palette.Gold.copy(alpha = 0.35f)))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(MemorialColumns) { c ->
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    columns.getOrElse(c) { emptyList() }.forEach { entry ->
                        MemorialCell(entry, entry in upcomingThisWeek, Modifier.weight(1f))
                    }
                    // Keep cell heights equal on a partly filled last page.
                    repeat(MemorialRows - columns.getOrElse(c) { emptyList() }.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MemorialCell(entry: MemorialEntry, highlighted: Boolean, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (highlighted) Palette.Highlight else Palette.Card),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(if (highlighted) Palette.Gold else Color.Transparent))
        Column(
            Modifier.padding(horizontal = 10.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            Label(entry.englishName, 14.sp, Palette.Text, FontWeight.SemiBold)
            Label(entry.hebrewName, 13.sp, Palette.Text)
            val date = entry.hebrewDateText().ifEmpty { entry.year }
            Label(if (highlighted) "Yahrtzeit this week · $date" else date, 11.sp, Palette.Gold)
        }
    }
}
