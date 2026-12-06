package com.musica.app.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalAlbumTheme = staticCompositionLocalOf { DynamicAlbumColors.Default }

fun DynamicAlbumColors.screenBackgroundBrush(): Brush =
    Brush.verticalGradient(
        0.0f to gradientTop,
        0.48f to gradientMid,
        1.0f to gradientBottom
    )

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun MusicaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    albumColors: DynamicAlbumColors? = null,
    content: @Composable () -> Unit
) {
    val targetAlbum = albumColors ?: DynamicAlbumColors.Default
    val animSpec = tween<Color>(durationMillis = 550)

    val animatedAlbumColors = DynamicAlbumColors(
        seed = animateColorAsState(targetAlbum.seed, animSpec, label = "seed").value,
        gradientTop = animateColorAsState(targetAlbum.gradientTop, animSpec, label = "top").value,
        gradientMid = animateColorAsState(targetAlbum.gradientMid, animSpec, label = "mid").value,
        gradientBottom = animateColorAsState(targetAlbum.gradientBottom, animSpec, label = "bottom").value,
        surfaceContainer = animateColorAsState(targetAlbum.surfaceContainer, animSpec, label = "surface").value,
        surfaceElevated = animateColorAsState(targetAlbum.surfaceElevated, animSpec, label = "elevated").value,
        accent = animateColorAsState(targetAlbum.accent, animSpec, label = "accent").value,
        onAccent = animateColorAsState(targetAlbum.onAccent, animSpec, label = "onAccent").value
    )

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val themedColorScheme = if (albumColors != null) {
        baseScheme.copy(
            primary = animatedAlbumColors.accent,
            onPrimary = animatedAlbumColors.onAccent,
            secondary = animatedAlbumColors.accent,
            secondaryContainer = animatedAlbumColors.surfaceElevated,
            onSecondaryContainer = Color.White,
            background = animatedAlbumColors.gradientBottom,
            onBackground = Color.White,
            surface = animatedAlbumColors.gradientMid,
            onSurface = Color.White,
            surfaceVariant = animatedAlbumColors.surfaceContainer,
            onSurfaceVariant = Color(0xFFB8BDC7),
            surfaceContainer = animatedAlbumColors.surfaceContainer,
            surfaceContainerHigh = animatedAlbumColors.surfaceElevated,
            surfaceContainerLow = animatedAlbumColors.gradientBottom
        )
    } else {
        baseScheme
    }

    CompositionLocalProvider(LocalAlbumTheme provides animatedAlbumColors) {
        MaterialTheme(
            colorScheme = themedColorScheme,
            typography = Typography,
            content = content
        )
    }
}