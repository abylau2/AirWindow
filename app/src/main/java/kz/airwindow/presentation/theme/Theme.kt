package kz.airwindow.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import kz.airwindow.domain.model.ThemeMode

@Composable
fun AirWindowTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val isFestive = themeMode == ThemeMode.NEW_YEAR
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> darkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.NEW_YEAR -> true
    }
    val colorScheme = when {
        isFestive -> AirNewYearColorScheme
        isDark -> AirDarkColorScheme
        else -> AirLightColorScheme
    }
    val extendedColors = when {
        isFestive -> NewYearExtendedColors
        isDark -> DarkExtendedColors
        else -> LightExtendedColors
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalFestiveTheme provides isFestive,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AirTypography,
            shapes = AirShapes,
            content = content,
        )
    }
}

object AirTheme {
    val colors: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current

    val isFestive: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalFestiveTheme.current
}
