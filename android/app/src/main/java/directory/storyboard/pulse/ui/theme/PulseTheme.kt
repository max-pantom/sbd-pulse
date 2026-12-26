package directory.storyboard.pulse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PulseLight {
    val Canvas = Color(0xFFF7F7F5)
    val Card = Color(0xFFFFFFFF)
    val ChipBg = Color(0xFFF1F1EE)
    val Divider = Color(0xFFE6E6E2)
    val TextPrimary = Color(0xFF111113)
    val TextSecondary = Color(0xFF6E6E73)
    val TextMuted = Color(0xFF9A9AA0)
    val Danger = Color(0xFFDC2626)
}

private val PulseLightScheme = lightColorScheme(
    primary = PulseLight.TextPrimary,
    onPrimary = Color.White,
    background = PulseLight.Canvas,
    onBackground = PulseLight.TextPrimary,
    surface = PulseLight.Card,
    onSurface = PulseLight.TextPrimary,
    surfaceVariant = PulseLight.ChipBg,
    onSurfaceVariant = PulseLight.TextSecondary,
    outline = PulseLight.Divider
)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseLightScheme,
        content = content
    )
}
