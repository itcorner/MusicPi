package com.example.musicpi

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The theme picked in the settings. The names are saved, so do not rename them. */
enum class ThemeChoice { System, Light, Dark }

/**
 * The app's colours: light or dark, as picked in the settings or following the phone. Every screen takes its colours from
 * MaterialTheme.colorScheme, so switching the scheme here switches all of them.
 *
 * Dark is the web UI's palette (web/static/styles.css on the Pi). The web UI has no light version; the light scheme
 * uses the same blues on a light background.
 */
@Composable
fun MusicPiTheme(choice: ThemeChoice = ThemeChoice.System, content: @Composable () -> Unit) {
    val darkTheme = when (choice) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
    }
    SystemBarsTheme(choice, darkTheme)
    CompositionLocalProvider(LocalGradients provides if (darkTheme) DarkGradients else LightGradients) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            // Cards use the medium shape: rounded like the web UI's panels.
            shapes = Shapes(medium = RoundedCornerShape(20.dp)),
            content = content,
        )
    }
}

/**
 * The web UI's gradients. Material's colour scheme has no place for gradients, so the theme hands them out
 * separately: read them with LocalGradients.current.
 */
class Gradients(
    val background: Brush,
    val card: Brush,
    val cardBorder: Color,
    /** The background's colour at the bottom of the screen, which content fades into behind the tabs. */
    val bottom: Color,
    /** The background's colour at the top, which content fades into behind the title bar. */
    val top: Color,
)

val LocalGradients = staticCompositionLocalOf { LightGradients }

// Like the web UI's linear-gradient(145deg, ...): from the top left to the bottom right.
private val DarkGradients = Gradients(
    background = Brush.linearGradient(listOf(Color(0xFF07131F), Color(0xFF0F2130))), // body
    card = Brush.linearGradient(listOf(Color(0xE607131F), Color(0xF2183653))), // .zone-card
    cardBorder = Color.White.copy(alpha = 0.08f),
    bottom = Color(0xFF0C1B2A),
    top = Color(0xFF09161F),
)

// Gentler than the dark ones: on a light screen the same strength looks heavy.
private val LightGradients = Gradients(
    background = Brush.linearGradient(listOf(Color(0xFFF3F7FF), Color(0xFFDFEAF7))),
    card = Brush.linearGradient(listOf(Color.White, Color(0xFFE4EEFB))),
    cardBorder = Color(0xFF07131F).copy(alpha = 0.08f),
    bottom = Color(0xFFE6EEF9),
    top = Color(0xFFF1F6FE),
)

// The web UI's names, from its :root block.
private val WebBackground = Color(0xFF07131F) // --bg
private val WebPanel = Color(0xFF10233A) // --panel
private val WebPanelAccent = Color(0xFF183653) // --panel-accent
private val WebText = Color(0xFFF3F7FF) // --text
private val WebMuted = Color(0xFF8CA0B8) // --muted
private val WebAccent = Color(0xFF5BB9FF) // --accent
private val WebAccentStrong = Color(0xFF2F77FF) // --accent-strong
private val WebDanger = Color(0xFFF15C7B) // --danger

private val DarkColors = darkColorScheme(
    // Buttons, switches, the volume slider and links.
    primary = WebAccent,
    onPrimary = WebBackground,
    primaryContainer = WebAccentStrong,
    onPrimaryContainer = WebText,
    // The empty part of the volume slider.
    secondaryContainer = WebPanelAccent,
    onSecondaryContainer = WebText,
    background = WebBackground,
    onBackground = WebText,
    surface = WebBackground,
    onSurface = WebText,
    surfaceVariant = WebPanelAccent,
    onSurfaceVariant = WebMuted,
    // Cards use the highest container, menus the plain one: a lighter shade, so a menu stands out from its card.
    surfaceContainerLowest = WebBackground,
    surfaceContainerLow = WebPanel,
    surfaceContainer = WebPanelAccent,
    surfaceContainerHigh = WebPanel,
    surfaceContainerHighest = WebPanel,
    outline = WebMuted,
    outlineVariant = WebPanelAccent,
    error = WebDanger,
    onError = WebBackground,
    errorContainer = Color(0xFF3D1724),
    onErrorContainer = Color(0xFFFFD3DC),
)

private val LightColors = lightColorScheme(
    // A darker shade of the accent: the web UI's blue is too light for text on white.
    primary = Color(0xFF1D5FD8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = WebBackground,
    // Darker than the cards' blue end, so the empty part of the slider stays visible.
    secondaryContainer = Color(0xFFCFDFF3),
    onSecondaryContainer = WebBackground,
    background = WebText,
    onBackground = WebBackground,
    surface = WebText,
    onSurface = WebBackground,
    surfaceVariant = Color(0xFFE3ECF8),
    onSurfaceVariant = Color(0xFF4A5D73),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFE3ECF8),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF6B7D93),
    outlineVariant = Color(0xFFC9D6E6),
    error = Color(0xFFC62845),
    onError = Color.White,
    errorContainer = Color(0xFFFDE3E8),
    onErrorContainer = Color(0xFF5C0B1D),
)
