package kz.airwindow.presentation.components.scene

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Как оформлен вид: стекло поверх картинки во всю ширину, рама с форточкой или без рамы. */
enum class SceneFrame { Glass, Framed, None }

/**
 * Фирменный компонент «вид из окна» (DESIGN.md §3): небо по часу, хребты Алатау, город,
 * смог как слой инверсии; в чистый час открывается форточка. Рисуется одним Canvas, без картинок.
 *
 * @param hour час, который показываем (0..24, можно дробный)
 * @param pm25 PM2.5 в этот час, null — средняя дымка
 * @param isOpen воздух ниже порога — форточка открыта
 * @param seed силуэт города (у каждого места свой)
 */
@Composable
fun WindowScene(
    hour: Float,
    pm25: Double?,
    isOpen: Boolean,
    seed: Int,
    modifier: Modifier = Modifier,
    frame: SceneFrame = SceneFrame.Framed,
    blinds: Boolean = false,
    contentDescription: String? = null,
) {
    val animationsOn = rememberAnimationsEnabled()
    val unwrapper = remember { HourUnwrapper(hour) }
    val hourTarget = unwrapper.unwrap(hour)
    val hourAnim = animateFloatAsState(
        targetValue = hourTarget,
        animationSpec = if (animationsOn) tween(450) else tween(0),
        label = "sceneHour",
    )
    val smogAnim = animateFloatAsState(
        targetValue = smogLevel(pm25),
        animationSpec = if (animationsOn) tween(450) else tween(0),
        label = "sceneSmog",
    )
    val openAnim = animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = if (animationsOn) spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow) else tween(0),
        label = "sceneVent",
    )
    val moving = animationsOn && (smogLevel(pm25) > 0.03f || isOpen || blinds)
    val time: State<Float> = if (moving) {
        rememberInfiniteTransition(label = "sceneDrift").animateFloat(
            initialValue = 0f,
            targetValue = 600f,
            animationSpec = infiniteRepeatable(tween(600_000, easing = LinearEasing)),
            label = "sceneTime",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val frameColor = MaterialTheme.colorScheme.surface
    val handleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .then(semanticsModifier)
            .drawWithCache {
                val geo = SceneGeometry.build(seed, size, density)
                onDrawBehind {
                    val h = ((hourAnim.value % 24f) + 24f) % 24f
                    drawSky(geo, h, smogAnim.value, time.value, seed)
                    when (frame) {
                        SceneFrame.Glass -> drawGlass(openAnim.value, time.value)
                        SceneFrame.Framed -> drawFramed(openAnim.value, time.value, frameColor, handleColor)
                        SceneFrame.None -> Unit
                    }
                    if (blinds) drawBlinds(time.value, frameColor)
                }
            },
    )
}

@Composable
private fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/** Чтобы 23 → 0 анимировалось вперёд на час, а не назад на сутки. */
private class HourUnwrapper(initial: Float) {
    private var last = initial
    fun unwrap(hour: Float): Float {
        val cur = ((last % 24f) + 24f) % 24f
        val delta = ((hour - cur) % 24f + 36f) % 24f - 12f
        last += delta
        return last
    }
}

private class Building(val x: Float, val height: Float, val width: Float, val lit: List<Offset>)

private class SceneGeometry(
    val far: Path,
    val mid: Path,
    val snowLine: Float,
    val buildings: List<Building>,
    val litSize: Size,
) {
    companion object {
        fun build(seed: Int, size: Size, density: Float): SceneGeometry {
            val r = SceneRandom(seed)
            val w = size.width
            val h = size.height
            fun ridge(base: Float, amp: Float, n: Int, sharp: Double): Path = Path().apply {
                moveTo(0f, h)
                for (i in 0..n) {
                    val x = i.toFloat() / n * w
                    lineTo(x, base - amp * r.next().toDouble().pow(sharp).toFloat())
                }
                lineTo(w, h)
                close()
            }
            val far = ridge(h * 0.56f, h * 0.30f, 9, 1.4)
            val mid = ridge(h * 0.74f, h * 0.13f, 7, 1.0)
            val dp = density
            val buildings = mutableListOf<Building>()
            var x = -4f * dp
            while (x < w) {
                val bw = (10f + r.next() * 22f) * dp
                val bh = h * (0.05f + r.next() * 0.13f)
                val lr = SceneRandom((r.next() * 1_000_000f).toInt())
                val lit = mutableListOf<Offset>()
                var yy = h - bh + 4f * dp
                while (yy < h - 4f * dp) {
                    var xx = x + 3f * dp
                    while (xx < x + bw - 3f * dp) {
                        if (lr.next() > 0.72f) lit += Offset(xx, yy)
                        xx += 5f * dp
                    }
                    yy += 6f * dp
                }
                buildings += Building(x, bh, bw, lit)
                x += bw + (1f + r.next() * 3f) * dp
            }
            return SceneGeometry(far, mid, h * 0.56f - h * 0.30f * 0.45f, buildings, Size(2f * dp, 3f * dp))
        }
    }
}

private fun DrawScope.drawSky(geo: SceneGeometry, hour: Float, s: Float, time: Float, seed: Int) {
    val w = size.width
    val h = size.height
    val sky = skyAt(hour)
    val day = sky.day
    val night = 1f - min(1f, day * 2.2f)
    val smog = smogColor(day)

    drawRect(Brush.verticalGradient(listOf(sky.top, sky.bottom), endY = h * 0.85f))

    // звёзды — только ночью и только в чистый воздух
    val starA = night * max(0f, 1f - s * 2.2f)
    if (starA > 0.02f) {
        val r = SceneRandom(seed + 99)
        repeat(46) {
            val x = r.next() * w
            val y = r.next() * h * 0.42f
            val big = r.next() < 0.15f
            val d = (if (big) 1.3f else 0.7f) * density
            drawRect(Color.White.copy(alpha = 0.75f * starA), Offset(x, y), Size(d, d))
        }
    }

    // солнце или луна
    if (hour > 7.6f && hour < 17.2f) {
        val t = (hour - 7.6f) / 9.6f
        val c = Offset(w * (0.14f + 0.72f * t), h * (0.50f - 0.34f * sin(PI * t).toFloat()))
        val rad = max(7f * density, w * 0.04f)
        val col = lerp(Color(0xFFFFF6DA), Color(0xFFF2A65A), min(1f, s * 1.3f))
        drawCircle(
            Brush.radialGradient(listOf(col.copy(alpha = 0.6f - s * 0.3f), Color.Transparent), center = c, radius = rad * 4.5f),
            radius = rad * 4.5f,
            center = c,
        )
        drawCircle(col.copy(alpha = 1f - s * 0.5f), radius = rad, center = c)
    } else if (night > 0.5f) {
        val c = Offset(w * 0.78f, h * 0.17f)
        val mr = max(5f * density, w * 0.028f)
        drawCircle(Color(0xFFECF0FA).copy(alpha = 0.9f - s * 0.5f), radius = mr, center = c)
        drawCircle(sky.top, radius = mr * 0.9f, center = c + Offset(mr * 0.45f, -mr * 0.2f))
    }

    // дальний хребет со снегом
    drawPath(geo.far, lerp(Color(0xFF3A4A6C), Color(0xFF9FB2CB), day))
    clipPath(geo.far) {
        val snow = lerp(Color(0xFFC3CCE0), Color.White, day)
        drawRect(
            Brush.verticalGradient(
                listOf(snow.copy(alpha = 0.95f), snow.copy(alpha = 0f)),
                startY = h * 0.2f,
                endY = geo.snowLine + h * 0.07f,
            ),
        )
    }
    // вуаль: при сильном смоге дальние горы исчезают
    drawRect(lerp(sky.bottom, smog, 0.55f).copy(alpha = s.pow(1.3f) * 0.9f))

    // средний хребет
    drawPath(geo.mid, lerp(Color(0xFF1E2945), Color(0xFF5D718D), day))

    // слой инверсии: плотный у земли, верх поднимается вместе с загрязнением
    val top = h * (0.86f - 0.62f * s)
    drawRect(
        Brush.verticalGradient(
            0f to smog.copy(alpha = 0f),
            0.45f to smog.copy(alpha = 0.55f * s + 0.04f),
            1f to smog.copy(alpha = 0.85f * s + 0.06f),
            startY = top,
            endY = h,
        ),
        topLeft = Offset(0f, top),
        size = Size(w, h - top),
    )

    // город, ночью горят окна
    val cityCol = lerp(Color(0xFF0B111D), Color(0xFF3A4656), day)
    val litCol = Color(0xFFFFD58A).copy(alpha = 0.9f * night)
    geo.buildings.forEach { b ->
        drawRect(cityCol, Offset(b.x, h - b.height), Size(b.width, b.height))
        if (night > 0.3f) b.lit.forEach { drawRect(litCol, it, geo.litSize) }
    }
    drawRect(
        Brush.verticalGradient(listOf(smog.copy(alpha = 0f), smog.copy(alpha = 0.5f * s)), startY = h * 0.72f, endY = h),
        topLeft = Offset(0f, h * 0.72f),
        size = Size(w, h * 0.28f),
    )

    // дымка плывёт: четыре мягкие полосы, плотность = загрязнение
    if (s > 0.03f) {
        for (k in 0 until 4) {
            val speed = (6f + k * 4f) * density
            val span = w * 1.8f
            val x = ((time * speed + k * 173f * density + seed % 97 * 37f) % span) - w * 0.4f
            val y = h * (0.5f + k * 0.11f)
            val rad = w * (0.45f + k * 0.08f)
            withTransform({
                translate(x, y)
                scale(1f, 0.22f, pivot = Offset.Zero)
            }) {
                drawCircle(
                    Brush.radialGradient(listOf(smog.copy(alpha = 0.32f * s), Color.Transparent), center = Offset.Zero, radius = rad),
                    radius = rad,
                    center = Offset.Zero,
                )
            }
        }
    }
}

/** Экран = окно: тонкий полупрозрачный переплёт поверх картинки, форточка справа сверху. */
private fun DrawScope.drawGlass(open: Float, time: Float) {
    val w = size.width
    val h = size.height
    val cx = w * 0.64f
    val ty = h * 0.34f
    val lw = 3f * density
    val glint = Path().apply {
        moveTo(w * 0.55f, 0f); lineTo(w * 0.75f, 0f); lineTo(w * 0.35f, h); lineTo(w * 0.2f, h); close()
    }
    drawPath(glint, Color.White.copy(alpha = 0.07f))
    val bar = Color.White.copy(alpha = 0.62f)
    drawRect(Color.Black.copy(alpha = 0.10f), Offset(cx - lw / 2 + density, 0f), Size(lw, h))
    drawRect(bar, Offset(cx - lw / 2, 0f), Size(lw, h))
    drawRect(bar, Offset(cx, ty - lw / 2), Size(w - cx, lw))
    if (open > 0.02f) {
        val pw = w - cx
        val lift = ty * 0.42f * open
        val vent = Path().apply {
            moveTo(cx, ty)
            lineTo(cx - pw * 0.06f * open, lift)
            lineTo(w + 6f * density, lift)
            lineTo(w, ty)
            close()
        }
        drawPath(vent, Color(0xFFE6F0FF).copy(alpha = 0.16f * open))
        drawPath(vent, Color.White.copy(alpha = 0.75f * open), style = Stroke(width = lw, join = StrokeJoin.Round))
        drawAirflow(cx, pw, ty - ty * 0.3f, open, time, 1f)
    }
}

/** Рама квартиры: две створки, у правой сверху форточка. */
private fun DrawScope.drawFramed(open: Float, time: Float, frameColor: Color, handle: Color) {
    val w = size.width
    val h = size.height
    val small = min(w, h) < 200f * density
    val bw = (if (small) 6f else 9f) * density
    val mul = (if (small) 4f else 6f) * density
    val cx = w * 0.5f
    val ty = h * 0.3f
    val glare = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.09f), Color.Transparent, Color.White.copy(alpha = 0.05f)),
    )
    drawRect(glare, Offset(bw, bw), Size(w - 2 * bw, h - 2 * bw))
    drawRect(frameColor, Offset.Zero, Size(w, bw))
    drawRect(frameColor, Offset(0f, h - bw), Size(w, bw))
    drawRect(frameColor, Offset.Zero, Size(bw, h))
    drawRect(frameColor, Offset(w - bw, 0f), Size(bw, h))
    drawRect(frameColor, Offset(cx - mul / 2, 0f), Size(mul, h))
    drawRect(frameColor, Offset(cx, ty - mul / 2), Size(w - cx, mul))
    drawRect(handle, Offset(cx - mul / 2 - 3f * density, h * 0.62f), Size(2.5f * density, (if (small) 8f else 14f) * density))
    if (open > 0.02f) {
        val x0 = cx + mul / 2
        val x1 = w - bw
        val y0 = bw
        val y1 = ty - mul / 2
        val pw = x1 - x0
        val ph = y1 - y0
        val dx = pw * 0.14f * open
        val lift = ph * 0.55f * open
        val vent = Path().apply {
            moveTo(x0 - dx, y0 + lift); lineTo(x1 + dx, y0 + lift); lineTo(x1, y1); lineTo(x0, y1); close()
        }
        drawPath(vent, Color(0xFFD6E4FA).copy(alpha = 0.20f))
        drawPath(vent, frameColor, style = Stroke(width = mul, join = StrokeJoin.Round))
        drawAirflow(x0, pw, y0 + lift * 0.35f, open, time, ph / (h * 0.3f))
    }
}

private fun DrawScope.drawAirflow(x0: Float, pw: Float, yStart: Float, open: Float, time: Float, scale: Float) {
    val stroke = Stroke(width = 1.4f * density, cap = StrokeCap.Round)
    for (i in 0 until 3) {
        val wob = sin(time * 1.1f + i) * 6f * density
        val x = x0 + pw * (0.25f + i * 0.22f)
        val y = yStart + i * 10f * density * scale
        val len = 80f * density * scale
        val p = Path().apply {
            moveTo(x, y)
            quadraticTo(x + 14f * density + wob, y + len / 2, x - 4f * density, y + len)
        }
        drawPath(p, Color.White.copy(alpha = 0.6f * open), style = stroke)
    }
}

/** Жалюзи медленно опускаются и поднимаются — в диалоге удаления. */
private fun DrawScope.drawBlinds(time: Float, base: Color) {
    val w = size.width
    val h = size.height
    val p = 0.12f + 0.62f * (0.5f - 0.5f * kotlin.math.cos(time * 0.9f))
    val bottom = h * p
    val light = lerp(base, Color.White, 0.14f)
    val dark = lerp(base, Color.Black, 0.25f)
    var y = -2f * density
    while (y < bottom) {
        drawRect(light, Offset(0f, y), Size(w, 6f * density))
        drawRect(dark, Offset(0f, y + 6f * density), Size(w, density))
        y += 8f * density
    }
    drawRect(lerp(base, Color.White, 0.22f), Offset(0f, bottom - 2f * density), Size(w, 6f * density))
    val cord = lerp(base, Color.White, 0.3f)
    drawRect(cord, Offset(w * 0.82f, 0f), Size(1.5f * density, bottom + 18f * density))
    drawCircle(cord, radius = 3f * density, center = Offset(w * 0.82f + 0.75f * density, bottom + 20f * density))
}
