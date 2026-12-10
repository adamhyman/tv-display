package tv.zman.display.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

object Palette {
    val Background = Color(0xFF0B1626)
    val Card = Color(0xFF14243A)
    val Highlight = Color(0xFF243A5C)
    val Gold = Color(0xFFD9B45A)
    val Text = Color(0xFFF4EEDF)
    val Muted = Color(0xFF9FB0C6)
}

private val DesignWidth = 960.dp
private val DesignHeight = 540.dp

/**
 * Lays out [content] on a fixed 960×540 canvas scaled to fill the screen, so the
 * display looks the same on any TV, resolution or emulator.
 */
@Composable
fun FixedCanvas(content: @Composable () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Palette.Background),
        contentAlignment = Alignment.Center,
    ) {
        val scale = minOf(maxWidth / DesignWidth, maxHeight / DesignHeight)
        val density = LocalDensity.current.density * scale
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
            Box(Modifier.requiredSize(DesignWidth, DesignHeight)) {
                content()
            }
        }
    }
}
