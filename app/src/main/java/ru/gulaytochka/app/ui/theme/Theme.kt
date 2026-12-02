package ru.gulaytochka.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Scheme = lightColorScheme(
    primary = River,
    onPrimary = Color.White,
    secondary = Park,
    onSecondary = Color.White,
    tertiary = Signal,
    onTertiary = Ink,
    background = Fog,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    outline = Line,
)

@Composable
fun GulayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = GulayTypography,
        content = content,
    )
}
