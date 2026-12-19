package kz.airwindow.presentation.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// M3 palette from AirWindow_GRADING_PLAN.md §8.1
val PrimaryLight = Color(0xFF1F5F4A)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFD6EBDD)
val OnPrimaryContainerLight = Color(0xFF0A3326)
val BackgroundLight = Color(0xFFF4F2ED)
val SurfaceLight = Color(0xFFFBFAF7)
val SurfaceVariantLight = Color(0xFFE7E4DC)
val OnSurfaceLight = Color(0xFF16191C)
val OnSurfaceVariantLight = Color(0xFF5E645F)
val OutlineLight = Color(0xFFCFCBC0)
val ErrorLight = Color(0xFFB3261E)
val OnErrorLight = Color(0xFFFFFFFF)

val PrimaryDark = Color(0xFF6FCB9A)
val OnPrimaryDark = Color(0xFF00382A)
val PrimaryContainerDark = Color(0xFF1B4A3A)
val OnPrimaryContainerDark = Color(0xFFD6EBDD)
val BackgroundDark = Color(0xFF0F1311)
val SurfaceDark = Color(0xFF171C19)
val SurfaceVariantDark = Color(0xFF232A26)
val OnSurfaceDark = Color(0xFFE8EAE5)
val OnSurfaceVariantDark = Color(0xFF9AA19B)
val OutlineDark = Color(0xFF38403B)
val ErrorDark = Color(0xFFE0735A)
val OnErrorDark = Color(0xFF2D0A04)

val AirLightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = PrimaryLight,
    onSecondary = OnPrimaryLight,
    secondaryContainer = PrimaryContainerLight,
    onSecondaryContainer = OnPrimaryContainerLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceLight,
    surfaceContainer = SurfaceVariantLight,
    surfaceContainerHigh = Color(0xFFDFDCD3),
    outline = OutlineLight,
    outlineVariant = Color(0xFFDCD8CE),
    error = ErrorLight,
    onError = OnErrorLight,
)

val AirDarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = PrimaryDark,
    onSecondary = OnPrimaryDark,
    secondaryContainer = PrimaryContainerDark,
    onSecondaryContainer = OnPrimaryContainerDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceVariantDark,
    surfaceContainerHigh = Color(0xFF2C3530),
    outline = OutlineDark,
    outlineVariant = Color(0xFF2C342F),
    error = ErrorDark,
    onError = OnErrorDark,
)

@Immutable
data class ExtendedColors(
    val open: Color,
    val openContainer: Color,
    val closed: Color,
    val warn: Color,
    val bad: Color,
)

val LightExtendedColors = ExtendedColors(
    open = Color(0xFF3FA66B),
    openContainer = Color(0xFFD6EBDD),
    closed = Color(0xFF8C8F8A),
    warn = Color(0xFFC99A2E),
    bad = Color(0xFFB5482F),
)

val DarkExtendedColors = ExtendedColors(
    open = Color(0xFF58C487),
    openContainer = Color(0xFF1B4A3A),
    closed = Color(0xFF6B706B),
    warn = Color(0xFFE0B54F),
    bad = Color(0xFFE0735A),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
