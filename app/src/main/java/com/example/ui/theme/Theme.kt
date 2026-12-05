package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemePreference

@Immutable
data class TamiraSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color
)

val LocalTamiraColors = staticCompositionLocalOf {
    TamiraSemanticColors(
        success = SuccessGreenLight,
        onSuccess = Color.White,
        successContainer = SuccessContainerLight,
        warning = WarningOrangeLight,
        onWarning = Color.White,
        warningContainer = WarningContainerLight,
        danger = DangerRedLight,
        onDanger = Color.White,
        dangerContainer = DangerContainerLight
    )
}

private val TamiraLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = OnNavyPrimary,
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = OnNavyPrimaryContainer,
    secondary = CobaltSecondary,
    onSecondary = OnCobaltSecondary,
    secondaryContainer = CobaltSecondaryContainer,
    onSecondaryContainer = OnCobaltSecondaryContainer,
    tertiary = TealTertiary,
    onTertiary = OnTealTertiary,
    tertiaryContainer = TealTertiaryContainer,
    onTertiaryContainer = OnTealTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = DangerRedLight,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerRedLight
)

private val TamiraDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DangerRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerRedDark
)

val TamiraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun TamiraTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (darkTheme) TamiraDarkColorScheme else TamiraLightColorScheme
    val semanticColors = if (darkTheme) {
        TamiraSemanticColors(
            success = SuccessGreenDark,
            onSuccess = Color(0xFF052E16),
            successContainer = SuccessContainerDark,
            warning = WarningOrangeDark,
            onWarning = Color(0xFF451A03),
            warningContainer = WarningContainerDark,
            danger = DangerRedDark,
            onDanger = Color(0xFF450A0A),
            dangerContainer = DangerContainerDark
        )
    } else {
        TamiraSemanticColors(
            success = SuccessGreenLight,
            onSuccess = Color.White,
            successContainer = SuccessContainerLight,
            warning = WarningOrangeLight,
            onWarning = Color.White,
            warningContainer = WarningContainerLight,
            danger = DangerRedLight,
            onDanger = Color.White,
            dangerContainer = DangerContainerLight
        )
    }

    CompositionLocalProvider(LocalTamiraColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TamiraTypography,
            shapes = TamiraShapes,
            content = content
        )
    }
}
