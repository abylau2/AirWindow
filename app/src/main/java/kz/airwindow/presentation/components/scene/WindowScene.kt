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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kz.airwindow.presentation.theme.AirTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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
    precipitation: ScenePrecipitation = ScenePrecipitation.None,
    contentDescription: String? = null,
) {
    val animationsOn = rememberAnimationsEnabled()
    val festive = AirTheme.isFestive
    val haptics = LocalHapticFeedback.current
    var prevOpen by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isOpen) {
        if (prevOpen == false && isOpen) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        prevOpen = isOpen
    }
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
    val moving = animationsOn && (festive || precipitation != ScenePrecipitation.None || smogLevel(pm25) > 0.03f || isOpen || blinds)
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
                    drawSky(geo, h, smogAnim.value, time.value, seed, festive)
                    when {
                        precipitation == ScenePrecipitation.Snow -> drawSnowfall(time.value, seed, flakes = 64)
                        precipitation == ScenePrecipitation.Rain -> drawRain(time.value, seed)
                        festive -> drawSnowfall(time.value, seed)
                    }
                    when (frame) {
                        SceneFrame.Glass -> drawGlass(openAnim.value, time.value)
                        SceneFrame.Framed -> drawFramed(openAnim.value, time.value, frameColor, handleColor, geo.style)
                        SceneFrame.None -> Unit
                    }
                    if (festive) drawFestiveGarland(time.value, frame == SceneFrame.Framed)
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

private class Building(
    val x: Float,
    val height: Float,
    val width: Float,
    val pitchedRoof: Boolean,
    val lit: List<Offset>,
)

private class TreeSpot(val x: Float, val baseY: Float, val h: Float, val r: Float, val isPine: Boolean)

private class SceneGeometry(
    val style: Int,
    val far: Path,
    val mid: Path,
    val snowLine: Float,
    val buildings: List<Building>,
    val trees: List<TreeSpot>,
    val lamps: List<Offset>,
    val towerX: Float?,
    val towerBaseY: Float,
    val litSize: Size,
) {
    companion object {
        fun build(seed: Int, size: Size, density: Float): SceneGeometry {
            val r = SceneRandom(seed)
            val style = abs(seed) % 5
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
            val (farBase, farAmp, midBase, midAmp) = when (style) {
                0 -> Quad(h * 0.50f, h * 0.34f, h * 0.70f, h * 0.16f) // Alpine Medeu
                1 -> Quad(h * 0.56f, h * 0.28f, h * 0.75f, h * 0.11f) // City + Kok-Tobe
                2 -> Quad(h * 0.60f, h * 0.22f, h * 0.76f, h * 0.12f) // Park district
                3 -> Quad(h * 0.57f, h * 0.25f, h * 0.74f, h * 0.12f) // Old Almaty
                else -> Quad(h * 0.68f, h * 0.15f, h * 0.80f, h * 0.08f) // Open steppe/Airport
            }
            val far = ridge(farBase, farAmp, if (style == 0) 11 else 8, if (style == 0) 1.55 else 1.25)
            val mid = ridge(midBase, midAmp, 7, 1.0)
            val dp = density
            val buildings = mutableListOf<Building>()
            val trees = mutableListOf<TreeSpot>()
            val lamps = mutableListOf<Offset>()

            when (style) {
                0 -> {
                    // Alpine pine silhouettes + cozy mountain cabins
                    var x = -2f * dp
                    while (x < w + 6f * dp) {
                        val th = h * (0.07f + r.next() * 0.11f)
                        val tw = (7f + r.next() * 7f) * dp
                        trees += TreeSpot(x, h, th, tw, isPine = true)
                        x += tw * 0.72f
                    }
                    repeat(3) { idx ->
                        val bx = w * (0.14f + idx * 0.31f + r.next() * 0.08f)
                        val bw = (18f + r.next() * 10f) * dp
                        val bh = h * (0.055f + r.next() * 0.03f)
                        buildings += Building(bx, bh, bw, pitchedRoof = true, lit = listOf(Offset(bx + bw * 0.35f, h - bh * 0.55f), Offset(bx + bw * 0.65f, h - bh * 0.55f)))
                    }
                }
                2 -> {
                    // Park canopies + warm streetlamps + low buildings
                    var x = -4f * dp
                    while (x < w) {
                        val bw = (16f + r.next() * 20f) * dp
                        val bh = h * (0.06f + r.next() * 0.07f)
                        val lr = SceneRandom((r.next() * 1_000_000f).toInt())
                        val lit = mutableListOf<Offset>()
                        var yy = h - bh + 5f * dp
                        while (yy < h - 5f * dp) {
                            var xx = x + 4f * dp
                            while (xx < x + bw - 4f * dp) {
                                if (lr.next() > 0.68f) lit += Offset(xx, yy)
                                xx += 6f * dp
                            }
                            yy += 6f * dp
                        }
                        buildings += Building(x, bh, bw, pitchedRoof = false, lit = lit)
                        x += bw + (6f + r.next() * 10f) * dp
                    }
                    var tx = 6f * dp
                    while (tx < w) {
                        val rad = (9f + r.next() * 9f) * dp
                        trees += TreeSpot(tx, h, rad * 1.4f, rad, isPine = false)
                        if (r.next() > 0.55f) lamps += Offset(tx + rad * 0.6f, h - rad * 1.15f)
                        tx += (22f + r.next() * 16f) * dp
                    }
                }
                4 -> {
                    // Open horizon with low airport terminal & runway edge lights
                    var x = 0f
                    while (x < w) {
                        val bw = (22f + r.next() * 26f) * dp
                        val bh = h * (0.035f + r.next() * 0.035f)
                        buildings += Building(x, bh, bw, pitchedRoof = false, lit = listOf(Offset(x + bw * 0.4f, h - bh * 0.5f)))
                        x += bw + (14f + r.next() * 18f) * dp
                    }
                    repeat(7) { idx ->
                        lamps += Offset(w * (0.08f + idx * 0.14f), h * 0.94f)
                    }
                }
                else -> {
                    // Style 1 (City towers) & Style 3 (Old Almaty pitched-roof townhouses)
                    val pitched = style == 3
                    var x = -4f * dp
                    while (x < w) {
                        val bw = (if (pitched) 14f + r.next() * 16f else 11f + r.next() * 22f) * dp
                        val bh = h * (if (pitched) 0.06f + r.next() * 0.08f else 0.07f + r.next() * 0.15f)
                        val lr = SceneRandom((r.next() * 1_000_000f).toInt())
                        val lit = mutableListOf<Offset>()
                        var yy = h - bh + 4f * dp
                        while (yy < h - 4f * dp) {
                            var xx = x + 3f * dp
                            while (xx < x + bw - 3f * dp) {
                                if (lr.next() > 0.70f) lit += Offset(xx, yy)
                                xx += 5f * dp
                            }
                            yy += 6f * dp
                        }
                        buildings += Building(x, bh, bw, pitchedRoof = pitched, lit = lit)
                        x += bw + (1f + r.next() * 3f) * dp
                    }
                }
            }
            val towerX = if (style == 1) w * 0.76f else null
            return SceneGeometry(
                style = style,
                far = far,
                mid = mid,
                snowLine = farBase - farAmp * 0.45f,
                buildings = buildings,
                trees = trees,
                lamps = lamps,
                towerX = towerX,
                towerBaseY = midBase - midAmp * 0.35f,
                litSize = Size(2f * dp, 3f * dp),
            )
        }
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)
}

private fun DrawScope.drawSky(geo: SceneGeometry, hour: Float, s: Float, time: Float, seed: Int, festive: Boolean) {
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

    // средний хребет + телебашня Кок-Тобе (в стиле «Центр») или канатка (в стиле «Медеу»)
    drawPath(geo.mid, lerp(Color(0xFF1E2945), Color(0xFF5D718D), day))
    geo.towerX?.let { tx ->
        val tb = geo.towerBaseY
        val th = h * 0.19f
        val towerCol = lerp(Color(0xFF283757), Color(0xFF4C5E78), day)
        drawLine(towerCol, Offset(tx, tb), Offset(tx, tb - th), strokeWidth = 2.4f * density)
        drawCircle(towerCol, radius = 3.8f * density, center = Offset(tx, tb - th * 0.48f))
        drawCircle(towerCol, radius = 2.6f * density, center = Offset(tx, tb - th * 0.68f))
        val pulse = 0.50f + 0.50f * (0.5f + 0.5f * sin(time * 2.4f))
        drawCircle(Color(0xFFFF6B5B).copy(alpha = pulse * 0.35f), radius = 5.5f * density, center = Offset(tx, tb - th))
        drawCircle(Color(0xFFFF6B5B).copy(alpha = pulse), radius = 2.4f * density, center = Offset(tx, tb - th))
    }
    if (geo.style == 0) {
        val wireStart = Offset(0f, h * 0.72f)
        val wireEnd = Offset(w, h * 0.46f)
        drawLine(
            Color.White.copy(alpha = 0.26f),
            wireStart,
            wireEnd,
            strokeWidth = 1f * density,
        )
        // маленькая кабинка канатной дороги Медеу—Шымбулак
        val cabT = 0.36f
        val cabX = wireStart.x + (wireEnd.x - wireStart.x) * cabT
        val cabY = wireStart.y + (wireEnd.y - wireStart.y) * cabT
        val cabCol = lerp(Color(0xFF1B2B42), Color(0xFF3A4C63), day)
        drawLine(Color.White.copy(alpha = 0.35f), Offset(cabX, cabY), Offset(cabX, cabY + 4f * density), strokeWidth = 1f * density)
        drawRoundRect(
            color = cabCol,
            topLeft = Offset(cabX - 4.5f * density, cabY + 4f * density),
            size = Size(9f * density, 6f * density),
            cornerRadius = CornerRadius(2f * density, 2f * density),
        )
        drawRect(
            color = Color(0xFFFFDE8A).copy(alpha = 0.75f * night + 0.25f * day),
            topLeft = Offset(cabX - 2.8f * density, cabY + 5.5f * density),
            size = Size(5.6f * density, 2.5f * density),
        )
    }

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

    // город, деревья, фонари — уникальный силуэт для каждого места
    val cityCol = lerp(Color(0xFF0B111D), Color(0xFF3A4656), day)
    val treeCol = lerp(Color(0xFF0D1D1E), Color(0xFF2A443E), day)
    val litCol = (if (festive) Color(0xFFFFDE8A) else Color(0xFFFFD58A)).copy(alpha = 0.92f * night)
    geo.buildings.forEach { b ->
        drawRect(cityCol, Offset(b.x, h - b.height), Size(b.width, b.height))
        if (b.pitchedRoof) {
            val roof = Path().apply {
                moveTo(b.x - 2f * density, h - b.height)
                lineTo(b.x + b.width / 2f, h - b.height - b.width * 0.34f)
                lineTo(b.x + b.width + 2f * density, h - b.height)
                close()
            }
            drawPath(roof, cityCol)
        }
        if (night > 0.3f) b.lit.forEach { drawRect(litCol, it, geo.litSize) }
    }
    geo.trees.forEach { tr ->
        if (tr.isPine) {
            val pine = Path().apply {
                moveTo(tr.x, tr.baseY - tr.h)
                lineTo(tr.x - tr.r * 0.65f, tr.baseY)
                lineTo(tr.x + tr.r * 0.65f, tr.baseY)
                close()
            }
            drawPath(pine, treeCol)
        } else {
            drawCircle(treeCol, radius = tr.r, center = Offset(tr.x, tr.baseY - tr.r * 0.7f))
        }
    }
    if (night > 0.25f) {
        geo.lamps.forEach { lp ->
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFFFD782).copy(alpha = 0.6f * night), Color.Transparent), center = lp, radius = 9f * density),
                radius = 9f * density,
                center = lp,
            )
            drawCircle(Color(0xFFFFEAB3).copy(alpha = 0.9f * night), radius = 1.8f * density, center = lp)
        }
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

/** Рама квартиры: две створки, у правой сверху форточка; пропорции зависят от стиля места. */
private fun DrawScope.drawFramed(open: Float, time: Float, frameColor: Color, handle: Color, style: Int) {
    val w = size.width
    val h = size.height
    val small = min(w, h) < 200f * density
    val bw = (if (small) 6f else 9f) * density
    val mul = (if (small) 4f else 6f) * density
    val cx = when (style) {
        0 -> w * 0.44f
        2 -> w * 0.56f
        4 -> w * 0.38f
        else -> w * 0.5f
    }
    val ty = when (style) {
        3 -> h * 0.34f
        else -> h * 0.30f
    }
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
    // Soft drifting breeze particles gliding inward when the sash is open
    for (k in 0 until 8) {
        val progress = ((time * (0.38f + (k % 3) * 0.09f) + k * 0.17f) % 1f)
        val px = x0 + pw * (0.18f + (k * 0.11f) % 0.72f) + sin(progress * 6.28f + k) * 8f * density
        val py = yStart + progress * 92f * density * scale
        val fade = sin(progress * PI).toFloat().coerceIn(0f, 1f)
        val radius = (1.3f + (k % 2) * 0.7f) * density
        drawCircle(
            color = Color.White.copy(alpha = 0.52f * open * fade),
            radius = radius,
            center = Offset(px, py),
        )
    }
}

/** Осадки за окном по прогнозу погоды Open-Meteo. */
enum class ScenePrecipitation { None, Snow, Rain }

/** Мягкий снегопад: в новогодней теме и когда по прогнозу идёт снег. */
private fun DrawScope.drawSnowfall(time: Float, seed: Int, flakes: Int = 28) {
    val w = size.width
    val h = size.height
    val r = SceneRandom(seed + 2026)
    repeat(flakes) { i ->
        val startX = r.next() * w
        val startY = r.next() * h
        val speedY = (14f + r.next() * 18f) * density
        val radius = (1.1f + r.next() * 1.6f) * density
        val drift = sin(time * (0.9f + (i % 4) * 0.25f) + i) * 10f * density
        val x = ((startX + drift) % w + w) % w
        val y = (startY + time * speedY) % h
        drawCircle(
            color = Color.White.copy(alpha = 0.65f),
            radius = radius,
            center = Offset(x, y),
        )
    }
}

/** Косые штрихи дождя. */
private fun DrawScope.drawRain(time: Float, seed: Int) {
    val w = size.width
    val h = size.height
    val r = SceneRandom(seed + 77)
    val len = 14f * density
    repeat(46) {
        val startX = r.next() * w
        val startY = r.next() * h
        val speed = (220f + r.next() * 120f) * density
        val y = (startY + time * speed) % h
        val x = ((startX - y * 0.18f) % w + w) % w
        drawLine(
            color = Color(0xFFDCE6F5).copy(alpha = 0.45f),
            start = Offset(x, y),
            end = Offset(x - len * 0.18f, y + len),
            strokeWidth = 1.2f * density,
        )
    }
}

/** Тёплая гирлянда вдоль верхнего края окна в новогодней теме. */
private fun DrawScope.drawFestiveGarland(time: Float, framed: Boolean) {
    val w = size.width
    val topY = if (framed) 9f * density else 18f * density
    val sag = if (framed) 12f * density else 18f * density
    val wire = Path().apply {
        moveTo(0f, topY)
        quadraticTo(w * 0.5f, topY + sag * 2f, w, topY)
    }
    drawPath(wire, Color.White.copy(alpha = 0.32f), style = Stroke(width = 1.2f * density))
    val bulbs = if (framed) 7 else 11
    val palette = listOf(Color(0xFFFFD875), Color(0xFFFFA95E), Color(0xFFFFF4D2), Color(0xFF9BE0E8))
    for (i in 1..bulbs) {
        val t = i.toFloat() / (bulbs + 1)
        val bx = w * t
        val by = topY + 4f * sag * t * (1f - t)
        val twinkle = 0.55f + 0.45f * (0.5f + 0.5f * cos(time * 2.2f + i * 1.3f))
        val col = palette[i % palette.size]
        drawCircle(
            Brush.radialGradient(listOf(col.copy(alpha = 0.55f * twinkle), Color.Transparent), center = Offset(bx, by), radius = 10f * density),
            radius = 10f * density,
            center = Offset(bx, by),
        )
        drawCircle(col.copy(alpha = 0.95f * twinkle), radius = 2.6f * density, center = Offset(bx, by))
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
