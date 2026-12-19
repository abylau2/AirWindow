package kz.airwindow.presentation.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// «Небо и смог» (DESIGN.md §2): синее небо = чисто/можно, охра смога = грязно. Красный только для удаления и ошибок.
private val SkyLight = Color(0xFF2F6FDB)
private val SkyDark = Color(0xFF8DB4FF)
private val SmogLight = Color(0xFF8C6B45)
private val SmogDark = Color(0xFFC9A77F)
private val FestiveGold = Color(0xFFE9B949)
private val FestiveGoldSoft = Color(0xFFFFDE8A)
private val FestiveSmog = Color(0xFFC99D6F)

val AirLightColorScheme = lightColorScheme(
    primary = SkyLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF0A2A63),
    secondary = Color(0xFF4A5F85),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE3F2),
    onSecondaryContainer = Color(0xFF14203A),
    tertiary = SmogLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1E4D3),
    onTertiaryContainer = Color(0xFF3A2A16),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF141A22),
    surface = Color(0xFFF7F8FA),
    onSurface = Color(0xFF141A22),
    surfaceVariant = Color(0xFFE1E5EA),
    onSurfaceVariant = Color(0xFF5A6472),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2F5),
    surfaceContainer = Color(0xFFE9ECF0),
    surfaceContainerHigh = Color(0xFFE1E5EA),
    surfaceContainerHighest = Color(0xFFD9DEE4),
    outline = Color(0xFF7B8592),
    outlineVariant = Color(0xFFD3D8E0),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

val AirDarkColorScheme = darkColorScheme(
    primary = SkyDark,
    onPrimary = Color(0xFF0A2A63),
    primaryContainer = Color(0xFF1C3F86),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = Color(0xFFB4C4E4),
    onSecondary = Color(0xFF1E2E4B),
    secondaryContainer = Color(0xFF34466A),
    onSecondaryContainer = Color(0xFFDCE3F2),
    tertiary = SmogDark,
    onTertiary = Color(0xFF3A2A16),
    tertiaryContainer = Color(0xFF3D3022),
    onTertiaryContainer = Color(0xFFF1E4D3),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFE3E7EE),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFE3E7EE),
    surfaceVariant = Color(0xFF252B34),
    onSurfaceVariant = Color(0xFF9AA4B2),
    surfaceContainerLowest = Color(0xFF090B0F),
    surfaceContainerLow = Color(0xFF161A20),
    surfaceContainer = Color(0xFF1C2129),
    surfaceContainerHigh = Color(0xFF252B34),
    surfaceContainerHighest = Color(0xFF2E3540),
    outline = Color(0xFF5E6878),
    outlineVariant = Color(0xFF2A313B),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

val AirNewYearColorScheme = darkColorScheme(
    primary = FestiveGold,
    onPrimary = Color(0xFF241A02),
    primaryContainer = Color(0xFF3E3112),
    onPrimaryContainer = Color(0xFFFFEAB3),
    secondary = Color(0xFF8CC4C9),
    onSecondary = Color(0xFF0A2428),
    secondaryContainer = Color(0xFF1A3A40),
    onSecondaryContainer = Color(0xFFD6F1F4),
    tertiary = FestiveSmog,
    onTertiary = Color(0xFF33210E),
    tertiaryContainer = Color(0xFF362719),
    onTertiaryContainer = Color(0xFFF3E2CE),
    background = Color(0xFF0B161A),
    onBackground = Color(0xFFEFF4F6),
    surface = Color(0xFF0B161A),
    onSurface = Color(0xFFEFF4F6),
    surfaceVariant = Color(0xFF1D2E34),
    onSurfaceVariant = Color(0xFF9FB2B8),
    surfaceContainerLowest = Color(0xFF070F12),
    surfaceContainerLow = Color(0xFF122228),
    surfaceContainer = Color(0xFF182A31),
    surfaceContainerHigh = Color(0xFF21363E),
    surfaceContainerHighest = Color(0xFF2A424B),
    outline = Color(0xFF566D75),
    outlineVariant = Color(0xFF24373E),
    error = Color(0xFFF08A8A),
    onError = Color(0xFF561212),
    errorContainer = Color(0xFF7B1F22),
    onErrorContainer = Color(0xFFFFDADA),
)

/**
 * Смысловые цвета воздуха. Имена open/closed/warn/bad сохранены, чтобы не ломать вызовы:
 * open — можно открыть (небо), closed/warn/bad — оттенки смога.
 */
@Immutable
data class ExtendedColors(
    val open: Color,
    val openContainer: Color,
    val closed: Color,
    val warn: Color,
    val bad: Color,
    val smogSoft: Color,
    val glow: Color,
)

val LightExtendedColors = ExtendedColors(
    open = SkyLight,
    openContainer = Color(0xFFDCE7FF),
    closed = SmogLight.copy(alpha = 0.42f),
    warn = SmogLight,
    bad = Color(0xFF6E4F2E),
    smogSoft = Color(0xFFF1E4D3),
    glow = Color(0xFF9CC2FF),
)

val DarkExtendedColors = ExtendedColors(
    open = SkyDark,
    openContainer = Color(0xFF1C3F86),
    closed = SmogDark.copy(alpha = 0.42f),
    warn = SmogDark,
    bad = Color(0xFFE0C09A),
    smogSoft = Color(0xFF3D3022),
    glow = Color(0xFF9CC2FF),
)

val NewYearExtendedColors = ExtendedColors(
    open = FestiveGold,
    openContainer = Color(0xFF3E3112),
    closed = FestiveSmog.copy(alpha = 0.44f),
    warn = FestiveSmog,
    bad = Color(0xFFE2B98B),
    smogSoft = Color(0xFF362719),
    glow = FestiveGoldSoft,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
val LocalFestiveTheme = staticCompositionLocalOf { false }
