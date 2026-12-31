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
    fun t(a: Long, d: Long, b: Long, c: Long, e: Long, r: Long) =
        PaletteTones(Color(a), Color(d), Color(b), Color(c), Color(e), Color(r))
    val (accent, dim) = if (dark) when (palette) {
        AccentPalette.JADE -> Color(0xFFFF6A3D) to Color(0xFF4A2117)
        AccentPalette.CYAN -> Color(0xFF4A90FF) to Color(0xFF142B52)
        AccentPalette.SAFFRON -> Color(0xFFE5AA2E) to Color(0xFF453408)
        AccentPalette.ROSE -> Color(0xFFFF5C8D) to Color(0xFF4D1730)
        AccentPalette.VIOLET -> Color(0xFF9C7DFF) to Color(0xFF2D2259)
    } else when (palette) {
        AccentPalette.JADE -> Color(0xFFD9461C) to Color(0xFFFFE3D8)
        AccentPalette.CYAN -> Color(0xFF2563C9) to Color(0xFFDDE9FF)
        AccentPalette.SAFFRON -> Color(0xFF9A6700) to Color(0xFFFFEDC2)
        AccentPalette.ROSE -> Color(0xFFC02860) to Color(0xFFFFDCE7)
        AccentPalette.VIOLET -> Color(0xFF6842D0) to Color(0xFFEAE2FF)
    }
    return if (dark) PaletteTones(accent, dim, Color(0xFF0F1014), Color(0xFF1B1D25), Color(0xFF252833), Color(0xFF2C303C))
    else PaletteTones(accent, dim, Color(0xFFF4EEE4), Color(0xFFFFFFFF), Color(0xFFECE4D8), Color(0xFFE4DCCD))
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
    val tones = if (luxury) PaletteTones(
        Color(0xFFD9B76A), Color(0xFF3A2E14), Color(0xFF070605), Color(0xFF13110D), Color(0xFF1D1A13), Color(0xFF4A3E22)
    ) else paletteTones(accentPalette, darkTheme)
    val accent = tones.accent
    val accentDim = tones.accentDim

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = tones.bg,
            primaryContainer = accentDim,
            onPrimaryContainer = accent,
            secondary = KianaSaffron,
            onSecondary = ObsidianVoid,
            secondaryContainer = KianaSaffronDim,
            onSecondaryContainer = KianaSaffron,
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
            surface = PearlSurface,
            onSurface = InkPrimary,
            surfaceVariant = tones.elevated,
            onSurfaceVariant = InkSecondary,
            surfaceContainerLowest = PearlSurface,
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
            shapes = if (luxury) androidx.compose.material3.Shapes(
            small = androidx.compose.foundation.shape.CutCornerShape(8.dp),
            medium = androidx.compose.foundation.shape.CutCornerShape(14.dp),
            large = androidx.compose.foundation.shape.CutCornerShape(18.dp)
        ) else KianaShapes,
            content = content
        )
    }
}

object KianaTheme {
    val colors: KianaExtendedColors
        @Composable get() = LocalKianaColors.current
}
