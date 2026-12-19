package kz.airwindow.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kz.airwindow.R

// Onest (SIL OFL 1.1, licenses/Onest-OFL.txt) — гротеск, нарисованный под кириллицу. Лежит в APK, работает офлайн.
val Onest = FontFamily(
    Font(R.font.onest_light, FontWeight.Light),
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
)

/** Цифры столбиком (список «По часам»): моноширинные цифры. */
const val TabularNums = "tnum"

val AirTypography = Typography(
    // Число PM2.5 на картинке
    displayLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Light, fontSize = 84.sp, lineHeight = 84.sp, letterSpacing = (-0.045).em),
    // «12:00–13:00»
    displayMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Light, fontSize = 52.sp, lineHeight = 58.sp, letterSpacing = (-0.04).em),
    // Заголовок входа, название нового места
    displaySmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Light, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.04).em),
    headlineLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Light, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.03).em),
    headlineMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.02).em),
    headlineSmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.015).em),
    titleLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.015).em),
    titleMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.005).em),
    titleSmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    // «СЕЙЧАС · 22:00» над числом — единственное место с капсом
    labelMedium = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.02.em),
    labelSmall = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)
