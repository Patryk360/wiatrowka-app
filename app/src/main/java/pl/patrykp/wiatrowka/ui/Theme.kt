package pl.patrykp.wiatrowka.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E5B3A),
    onPrimary = Color.White,
    secondary = Color(0xFFD8433B),
    background = Color(0xFFF4F6F1),
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FCB9B),
    onPrimary = Color(0xFF0B2417),
    secondary = Color(0xFFFF8A80),
    background = Color(0xFF10231A),
    surface = Color(0xFF183126),
)

@Composable
fun WiatrowkaTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        content = content,
    )
}
