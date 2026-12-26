package directory.storyboard.pulse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PulseColors {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0D0D10)
    val SurfaceElevated = Color(0xFF16161B)
    val Border = Color(0xFF222228)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF8E8E93)
    val TextMuted = Color(0xFF52525B)
    val Signup = Color(0xFFFFFFFF)
    val Checkout = Color(0xFFF59E0B)
    val Paid = Color(0xFF22C55E)
    val PaidSurface = Color(0xFF0D2818)
    val CheckoutSurface = Color(0xFF2A1D08)
    val ErrorRed = Color(0xFFEF4444)
}

private val PulseDarkScheme = darkColorScheme(
    primary = PulseColors.TextPrimary,
    onPrimary = PulseColors.Black,
    background = PulseColors.Black,
    onBackground = PulseColors.TextPrimary,
    surface = PulseColors.Surface,
    onSurface = PulseColors.TextPrimary,
    surfaceVariant = PulseColors.SurfaceElevated,
    onSurfaceVariant = PulseColors.TextSecondary,
    outline = PulseColors.Border
)

@Composable
fun PulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseDarkScheme,
        content = content
    )
}
