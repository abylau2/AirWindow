package kz.airwindow.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AirShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Формы дизайн-системы «Вид из окна». */
object AirShape {
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val card = RoundedCornerShape(26.dp)
    val window = RoundedCornerShape(26.dp)
    val field = RoundedCornerShape(16.dp)
    val pill = RoundedCornerShape(percent = 50)
}
