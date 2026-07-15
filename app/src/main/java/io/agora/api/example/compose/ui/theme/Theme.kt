package io.agora.api.example.compose.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF145DCC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF082F72),
    secondary = Color(0xFF006B5E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFBFEDE4),
    onSecondaryContainer = Color(0xFF003731),
    tertiary = Color(0xFF7C5800),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1A6),
    onTertiaryContainer = Color(0xFF3F2B00),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF171A20),
    surface = Color(0xFFF7F9FC),
    onSurface = Color(0xFF171A20),
    surfaceVariant = Color(0xFFE4E8F0),
    onSurfaceVariant = Color(0xFF444A55),
    outline = Color(0xFFB9C0CC),
    outlineVariant = Color(0xFFD7DDE7),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9DC2FF),
    onPrimary = Color(0xFF003267),
    primaryContainer = Color(0xFF0D4EAC),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFF78D8CA),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005047),
    onSecondaryContainer = Color(0xFFBFEDE4),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE4E8F0),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE4E8F0),
    surfaceVariant = Color(0xFF444A55),
    onSurfaceVariant = Color(0xFFC4CBD7),
)


@Composable
fun APIExampleComposeTheme(
    content: @Composable () -> Unit
) {
    val darkTheme = false
    val colorScheme = if (!darkTheme) LightColorScheme else DarkColorScheme
    val view = LocalView.current
    val context = LocalContext.current
    SideEffect {
        WindowCompat.getInsetsController(context.findActivity().window, view)
            .isAppearanceLightStatusBars = !darkTheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity =
    when (this) {
        is Activity -> this
        is ContextWrapper -> this.baseContext.findActivity()
        else -> throw IllegalArgumentException("Could not find activity!")
    }
