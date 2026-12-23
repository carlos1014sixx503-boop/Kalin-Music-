package com.unshoo.pixelmusic.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.unshoo.pixelmusic.presentation.viewmodel.ColorSchemePair

val LocalPixelPlayerDarkTheme = staticCompositionLocalOf { true }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
fun PixelPlayerStatusBarStyle(
    color: Color,
    useDarkIcons: Boolean = ColorUtils.calculateLuminance(color.toArgb()) > 0.55,
    navigationColor: Color? = null,
    useDarkNavigationIcons: Boolean = navigationColor
        ?.let { ColorUtils.calculateLuminance(it.toArgb()) > 0.55 }
        ?: useDarkIcons
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val updateNavigationBar = navigationColor != null
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
        }

        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = useDarkIcons

            if (updateNavigationBar) {
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                isAppearanceLightNavigationBars = useDarkNavigationIcons
            }
        }
    }
}

val DarkColorScheme = darkColorScheme(
    primary = PixelPlayerPurplePrimary,
    onPrimary = KalinOnPrimary,
    primaryContainer = KalinPrimaryContainer,
    onPrimaryContainer = KalinOnPrimaryContainer,
    secondary = PixelPlayerPink,
    onSecondary = KalinOnSecondary,
    secondaryContainer = KalinSecondaryContainer,
    onSecondaryContainer = KalinOnSecondaryContainer,
    tertiary = PixelPlayerOrange,
    onTertiary = KalinOnTertiary,
    tertiaryContainer = KalinTertiaryContainer,
    onTertiaryContainer = KalinOnTertiaryContainer,
    background = PixelPlayerPurpleDark,
    onBackground = PixelPlayerLightPurple,
    surface = PixelPlayerSurface,
    onSurface = PixelPlayerLightPurple,
    surfaceVariant = KalinSurfaceHigh,
    onSurfaceVariant = KalinOnSurfaceVariant,
    surfaceTint = PixelPlayerPurplePrimary,
    inverseSurface = PixelPlayerLightPurple,
    inverseOnSurface = PixelPlayerPurpleDark,
    inversePrimary = LightPrimary,
    outline = KalinOutline,
    outlineVariant = KalinOutlineVariant,
    surfaceDim = PixelPlayerPurpleDark,
    surfaceBright = KalinSurfaceBright,
    surfaceContainerLowest = KalinSurfaceLowest,
    surfaceContainerLow = KalinSurfaceLow,
    surfaceContainer = KalinSurfaceContainer,
    surfaceContainerHigh = KalinSurfaceHigh,
    surfaceContainerHighest = KalinSurfaceHighest,
    error = KalinErrorDark,
    onError = KalinOnErrorDark,
    errorContainer = KalinErrorContainerDark,
    onErrorContainer = KalinOnErrorContainerDark,
    scrim = Color(0xFF000000)
)

val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = PixelPlayerWhite,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = PixelPlayerWhite,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = PixelPlayerWhite,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceTint = LightPrimary,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    error = Color(0xFFB3261E),
    onError = PixelPlayerWhite
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorSchemePairOverride: ColorSchemePair? = null,
    content: @Composable () -> Unit
) {
    val finalColorScheme = when {
        colorSchemePairOverride != null -> {
            if (darkTheme) colorSchemePairOverride.dark else colorSchemePairOverride.light
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    PixelPlayerStatusBarStyle(
        color = finalColorScheme.background,
        navigationColor = finalColorScheme.background
    )

    CompositionLocalProvider(LocalPixelPlayerDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = finalColorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}
