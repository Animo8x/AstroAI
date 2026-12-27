package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentColorOption
import com.example.data.model.AppThemePreset
import com.example.data.model.ThemeMode

val AstroShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

fun resolveAccentColor(accent: AccentColorOption, isDark: Boolean): Color = when (accent) {
    AccentColorOption.MONOCHROME -> if (isDark) ChalkSurface else ObsidianBlack
    AccentColorOption.SILVER -> AccentSilver
    AccentColorOption.SLATE -> AccentSlate
    AccentColorOption.INDIGO -> AccentIndigo
    AccentColorOption.EMERALD -> AccentEmerald
    AccentColorOption.AMBER -> AccentAmber
}

fun buildAstroColorScheme(
    isDark: Boolean,
    accent: AccentColorOption,
    preset: AppThemePreset
): ColorScheme {
    val primary = resolveAccentColor(accent, isDark)
    val onPrimary = if (accent == AccentColorOption.MONOCHROME) {
        if (isDark) ObsidianBlack else ChalkSurface
    } else if (accent == AccentColorOption.AMBER || accent == AccentColorOption.SILVER) {
        ObsidianBlack
    } else {
        Color.White
    }

    return if (isDark) {
        val isGraphite = preset == AppThemePreset.GRAPHITE
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = if (isGraphite) Color(0xFF282C35) else ObsidianHigh,
            onPrimaryContainer = ChalkSurface,
            secondary = if (accent == AccentColorOption.MONOCHROME) Color(0xFFD4D4DC) else primary.copy(alpha = 0.85f),
            onSecondary = ObsidianBlack,
            secondaryContainer = if (isGraphite) GraphiteSurface else ObsidianElevated,
            onSecondaryContainer = ChalkSurface,
            background = if (isGraphite) GraphiteDark else ObsidianBlack,
            onBackground = ChalkSurface,
            surface = if (isGraphite) GraphiteSurface else ObsidianSurface,
            onSurface = ChalkSurface,
            surfaceVariant = if (isGraphite) Color(0xFF23262D) else ObsidianElevated,
            onSurfaceVariant = TextMutedDark,
            surfaceContainerLowest = ObsidianBlack,
            surfaceContainerLow = if (isGraphite) GraphiteDark else ObsidianSurface,
            surfaceContainer = if (isGraphite) GraphiteSurface else ObsidianElevated,
            surfaceContainerHigh = if (isGraphite) Color(0xFF24272F) else ObsidianHigh,
            surfaceContainerHighest = if (isGraphite) Color(0xFF2E323C) else Color(0xFF2A2A32),
            outline = if (isGraphite) GraphiteBorder else ObsidianBorder,
            outlineVariant = if (isGraphite) Color(0xFF252830) else Color(0xFF1E1E24),
            error = ErrorDark,
            onError = ObsidianBlack
        )
    } else {
        val isTitanium = preset == AppThemePreset.TITANIUM
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = if (isTitanium) Color(0xFFE4E6EC) else ChalkElevated,
            onPrimaryContainer = ObsidianBlack,
            secondary = if (accent == AccentColorOption.MONOCHROME) Color(0xFF3A3A44) else primary,
            onSecondary = ChalkSurface,
            secondaryContainer = if (isTitanium) TitaniumLight else ChalkSubtle,
            onSecondaryContainer = ObsidianBlack,
            background = if (isTitanium) TitaniumLight else ChalkWhite,
            onBackground = ObsidianBlack,
            surface = if (isTitanium) TitaniumSurface else ChalkSurface,
            onSurface = ObsidianBlack,
            surfaceVariant = if (isTitanium) Color(0xFFE5E7ED) else ChalkSubtle,
            onSurfaceVariant = TextMutedLight,
            surfaceContainerLowest = ChalkSurface,
            surfaceContainerLow = if (isTitanium) TitaniumSurface else ChalkWhite,
            surfaceContainer = if (isTitanium) TitaniumLight else ChalkSubtle,
            surfaceContainerHigh = if (isTitanium) Color(0xFFE5E7ED) else ChalkElevated,
            surfaceContainerHighest = if (isTitanium) Color(0xFFDADDE5) else Color(0xFFE2E2EA),
            outline = if (isTitanium) TitaniumBorder else ChalkBorder,
            outlineVariant = if (isTitanium) Color(0xFFE2E4EA) else Color(0xFFEBEBF0),
            error = ErrorLight,
            onError = Color.White
        )
    }
}

@Composable
fun AstroAITheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentColor: AccentColorOption = AccentColorOption.MONOCHROME,
    preset: AppThemePreset = AppThemePreset.OBSIDIAN,
    isRtl: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = buildAstroColorScheme(isDark, accentColor, preset)
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AstroTypography,
            shapes = AstroShapes,
            content = content
        )
    }
}
