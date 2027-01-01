package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.ThemeMode

/** A full theme: accent plus tinted surfaces for both dark and light mode. */
data class PaletteTones(
    val accent: Color, val accentDim: Color,
    val bg: Color, val card: Color, val elevated: Color, val rim: Color
)

fun paletteTones(palette: AccentPalette, dark: Boolean): PaletteTones {
    val accent = when (palette) {
        AccentPalette.JADE -> if (dark) Color(0xFF57D9B3) else Color(0xFF087A5A)
        AccentPalette.CYAN -> if (dark) Color(0xFF77C8FF) else Color(0xFF1769AA)
        AccentPalette.SAFFRON -> if (dark) Color(0xFFFFC45C) else Color(0xFF8A5A00)
        AccentPalette.ROSE -> if (dark) Color(0xFFFF82A6) else Color(0xFFAD315B)
        AccentPalette.VIOLET -> if (dark) Color(0xFFB6A0FF) else Color(0xFF6245B5)
    }
    val accentDim = when (palette) {
        AccentPalette.JADE -> if (dark) Color(0xFF173B35) else Color(0xFFD8F3E9)
        AccentPalette.CYAN -> if (dark) Color(0xFF19364A) else Color(0xFFDDEFFA)
        AccentPalette.SAFFRON -> if (dark) Color(0xFF44351A) else Color(0xFFFFEFCB)
        AccentPalette.ROSE -> if (dark) Color(0xFF482332) else Color(0xFFF8DFE7)
        AccentPalette.VIOLET -> if (dark) Color(0xFF30294A) else Color(0xFFEAE4FA)
    }
    val surfaces = when (palette) {
        AccentPalette.JADE -> if (dark) listOf(0xFF0E1514L, 0xFF17211FL, 0xFF202C29L, 0xFF2B3A36L)
            else listOf(0xFFF1F7F3L, 0xFFFFFFFFL, 0xFFE7F0EAL, 0xFFD9E5DDL)
        AccentPalette.CYAN -> if (dark) listOf(0xFF0D1419L, 0xFF17222AL, 0xFF202E38L, 0xFF2C3B46L)
            else listOf(0xFFF0F5F9L, 0xFFFFFFFFL, 0xFFE5EEF5L, 0xFFD6E2ECL)
        AccentPalette.SAFFRON -> if (dark) listOf(0xFF17140EL, 0xFF242016L, 0xFF30291BL, 0xFF3D3422L)
            else listOf(0xFFF8F4EAL, 0xFFFFFFFFL, 0xFFF0E8D8L, 0xFFE4D9C3L)
        AccentPalette.ROSE -> if (dark) listOf(0xFF171116L, 0xFF241A21L, 0xFF30222BL, 0xFF3D2B36L)
            else listOf(0xFFF8F1F4L, 0xFFFFFFFFL, 0xFFF0E4E9L, 0xFFE5D6DEL)
        AccentPalette.VIOLET -> if (dark) listOf(0xFF13121AL, 0xFF1E1C29L, 0xFF292638L, 0xFF353148L)
            else listOf(0xFFF4F2F9L, 0xFFFFFFFFL, 0xFFECE8F5L, 0xFFDFD9EDL)
    }
    return PaletteTones(
        accent = accent,
        accentDim = accentDim,
        bg = Color(surfaces[0]),
        card = Color(surfaces[1]),
        elevated = Color(surfaces[2]),
        rim = Color(surfaces[3])
    )
}

@Immutable
data class KianaExtendedColors(
    val accent: Color = KianaJade,
    val accentDim: Color = KianaJadeDim,
    val gold: Color = KianaSaffron,
    val goldDim: Color = KianaSaffronDim,
    val cyan: Color = KianaCyan,
    val cyanDim: Color = KianaCyanDim,
    val danger: Color = KianaCoral,
    val dangerDim: Color = KianaCoralDim,
    val cardBase: Color = ObsidianCard,
    val cardElevated: Color = ObsidianElevated,
    val rim: Color = ObsidianRim,
    val rimBright: Color = ObsidianRimBright,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textMuted: Color = TextMuted
)

val LocalKianaColors = staticCompositionLocalOf { KianaExtendedColors() }

private val KianaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun KianaVpnTheme(
    accentPalette: AccentPalette = AccentPalette.JADE,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    luxury: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = luxury || when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val tones = paletteTones(accentPalette, darkTheme)
    val accent = tones.accent
    val accentDim = tones.accentDim

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = tones.bg,
            primaryContainer = accentDim,
            onPrimaryContainer = accent,
            secondary = if (luxury) accent else KianaSaffron,
            onSecondary = ObsidianVoid,
            secondaryContainer = if (luxury) accentDim else KianaSaffronDim,
            onSecondaryContainer = if (luxury) accent else KianaSaffron,
            tertiary = KianaCyan,
            onTertiary = ObsidianVoid,
            tertiaryContainer = KianaCyanDim,
            onTertiaryContainer = KianaCyan,
            background = tones.bg,
            onBackground = TextPrimary,
            surface = tones.card,
            onSurface = TextPrimary,
            surfaceVariant = tones.elevated,
            onSurfaceVariant = TextSecondary,
            surfaceContainerLowest = tones.bg,
            surfaceContainerLow = tones.card,
            surfaceContainer = tones.card,
            surfaceContainerHigh = tones.elevated,
            surfaceContainerHighest = tones.elevated,
            outline = tones.rim,
            outlineVariant = tones.rim,
            error = KianaCoral,
            onError = ObsidianVoid,
            errorContainer = KianaCoralDim,
            onErrorContainer = KianaCoral
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accentDim,
            onPrimaryContainer = accent,
            secondary = Color(0xFF8C5A00),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFF0CE),
            onSecondaryContainer = Color(0xFF593900),
            tertiary = Color(0xFF006B86),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFD9F4FA),
            onTertiaryContainer = Color(0xFF004D62),
            background = tones.bg,
            onBackground = InkPrimary,
            surface = tones.card,
            onSurface = InkPrimary,
            surfaceVariant = tones.elevated,
            onSurfaceVariant = InkSecondary,
            surfaceContainerLowest = tones.bg,
            surfaceContainerLow = tones.bg,
            surfaceContainer = tones.card,
            surfaceContainerHigh = tones.elevated,
            surfaceContainerHighest = tones.elevated,
            outline = tones.rim,
            outlineVariant = tones.rim,
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002)
        )
    }

    val extColors = KianaExtendedColors(
        accent = accent,
        accentDim = accentDim,
        gold = if (darkTheme) KianaSaffron else Color(0xFF8C5A00),
        goldDim = if (darkTheme) KianaSaffronDim else Color(0xFFFFF0CE),
        cyan = if (darkTheme) KianaCyan else Color(0xFF006B86),
        cyanDim = if (darkTheme) KianaCyanDim else Color(0xFFD9F4FA),
        danger = if (darkTheme) KianaCoral else Color(0xFFB3261E),
        dangerDim = if (darkTheme) KianaCoralDim else Color(0xFFFFDAD6),
        cardBase = tones.card,
        cardElevated = tones.elevated,
        rim = tones.rim,
        rimBright = accent.copy(alpha = 0.35f),
        textPrimary = if (darkTheme) TextPrimary else InkPrimary,
        textSecondary = if (darkTheme) TextSecondary else InkSecondary,
        textMuted = if (darkTheme) TextMuted else InkMuted
    )

    CompositionLocalProvider(
        LocalKianaColors provides extColors,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KianaTypography,
            shapes = KianaShapes,
            content = content
        )
    }
}

object KianaTheme {
    val colors: KianaExtendedColors
        @Composable get() = LocalKianaColors.current
}
