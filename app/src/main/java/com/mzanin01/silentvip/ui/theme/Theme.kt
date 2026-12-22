package com.mzanin01.silentvip.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = AmberDiscreetDark,
    onPrimary = OnAmberDark,
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = OnAmberContainerDark,
    secondary = AmberDiscreetDark,
    onSecondary = OnAmberDark,
    secondaryContainer = RecessedDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = TextSecondaryDark,
    tertiaryContainer = RecessedDark,
    onTertiaryContainer = TextPrimaryDark,
    background = ObsidianBackground,
    onBackground = TextPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = RecessedDark,
    onSurfaceVariant = TextSecondaryDark,
    error = CrimsonDark,
    onError = Color(0xFF2B0807),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = OnCrimsonContainerDark,
    outline = BorderDark,
    outlineVariant = HairlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = SlatePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = AmberContainerLight,
    onPrimaryContainer = OnAmberContainerLight,
    secondary = AmberDiscreetLight,
    onSecondary = Color.White,
    secondaryContainer = RecessedLight,
    onSecondaryContainer = SlateInk,
    tertiary = SlateSecondary,
    tertiaryContainer = RecessedLight,
    onTertiaryContainer = SlateInk,
    background = PaperBackground,
    onBackground = SlateInk,
    surface = PureSurface,
    onSurface = SlateInk,
    surfaceVariant = RecessedLight,
    onSurfaceVariant = SlateSecondary,
    error = CrimsonLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight,
    outline = BorderLight,
    outlineVariant = HairlineLight
)

@Composable
fun SilentVIPTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
