package kz.airwindow.presentation.components.scene

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kotlin.random.Random

/** Слово статуса воздуха (DESIGN.md §2.2) — вместо светофора. */
@StringRes
fun airWordRes(value: Double, metric: Metric): Int = when (metric) {
    Metric.PM25 -> when {
        value <= 9.0 -> R.string.air_word_clean
        value <= 35.4 -> R.string.air_word_moderate
        value <= 55.4 -> R.string.air_word_hazy
        value <= 125.4 -> R.string.air_word_dirty
        else -> R.string.air_word_very_dirty
    }
    Metric.US_AQI -> when {
        value <= 50 -> R.string.air_word_clean
        value <= 100 -> R.string.air_word_moderate
        value <= 150 -> R.string.air_word_hazy
        value <= 200 -> R.string.air_word_dirty
        else -> R.string.air_word_very_dirty
    }
}

/** Грязнее «умеренно» — слово красим цветом смога. */
fun isSmoggy(value: Double, metric: Metric): Boolean = when (metric) {
    Metric.PM25 -> value > 35.4
    Metric.US_AQI -> value > 100
}

private fun noiseBitmap(): ImageBitmap {
    val size = 128
    val rnd = Random(42)
    val pixels = IntArray(size * size) {
        val g = rnd.nextInt(256)
        (0xFF shl 24) or (g shl 16) or (g shl 8) or g
    }
    return android.graphics.Bitmap.createBitmap(pixels, size, size, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Плёночное зерно поверх содержимого (DESIGN.md §5.2): убирает «стерильный пластик». */
fun Modifier.filmGrain(alpha: Float = 0.06f): Modifier = composed {
    val bitmap = remember { noiseBitmap() }
    this
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithCache {
            val brush = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
            onDrawWithContent {
                drawContent()
                drawRect(brush, alpha = alpha, blendMode = BlendMode.Overlay)
            }
        }
}

/** Кнопки «пружинят»: при нажатии сжимаются до 96%. */
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.6f), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** Стеклянная пилюля на картинке: «● Умеренно · можно открыть». */
@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
) {
    Row(
        modifier = modifier
            .background(Color.White.copy(alpha = 0.18f), AirShape.pill)
            .border(1.dp, Color.White.copy(alpha = 0.28f), AirShape.pill)
            .padding(start = if (dotColor != null) 8.dp else 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                Modifier
                    .size(8.dp)
                    .shadow(6.dp, CircleShape, ambientColor = dotColor, spotColor = dotColor)
                    .background(dotColor, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Иконка в залитом круге — у «Напомнить», «Сравнить», заголовков. */
@Composable
fun IconBubble(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
    rounded: Boolean = false,
) {
    Box(
        modifier
            .size(size)
            .background(container, if (rounded) MaterialTheme.shapes.small else CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(size * 0.55f))
    }
}

data class FloatingNavItem(val route: String, @StringRes val label: Int, val icon: ImageVector)

/**
 * Плавающее стеклянное меню (DESIGN.md §5.2): капсула над контентом, активная вкладка —
 * залитая пилюля, растягивается пружиной. Каждый пункт ≥ 48 dp.
 */
@Composable
fun FloatingNavBar(
    items: List<FloatingNavItem>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to scheme.surface.copy(alpha = 0.82f),
                    1f to scheme.surface,
                ),
            ),
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = Sizes.floatingBarInset, vertical = Sizes.floatingBarInset)
                .fillMaxWidth()
                .height(Sizes.floatingBarHeight)
                .shadow(18.dp, AirShape.pill, ambientColor = Color(0x590A1932), spotColor = Color(0x590A1932))
                .background(scheme.surfaceContainerLow.copy(alpha = 0.98f), AirShape.pill)
                .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), AirShape.pill)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                val pillW by animateDpAsState(if (selected) 60.dp else 48.dp, spring(dampingRatio = 0.55f), label = "navPill")
                val pillColor by animateColorAsState(if (selected) scheme.primary else Color.Transparent, label = "navPillColor")
                val iconColor by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, label = "navIcon")
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.touchTarget)
                        .pressScale(interaction)
                        .clickable(interactionSource = interaction, indication = null, role = Role.Tab) { onNavigate(item.route) }
                        .semantics { this.selected = selected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.width(pillW).height(30.dp).background(pillColor, AirShape.pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = androidx.compose.ui.res.stringResource(item.label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                        color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
