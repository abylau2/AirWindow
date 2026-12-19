package kz.airwindow.presentation.components.scene

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.airwindow.R
import kz.airwindow.presentation.theme.Onest
import kz.airwindow.presentation.theme.Sizes
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Часы с синим цветом (≤ порога) — те же «окна», что считает ComputeWindowsUseCase. */
private fun runsBelow(values: List<Double?>, limit: Double): List<IntRange> {
    val out = mutableListOf<IntRange>()
    var start = -1
    values.forEachIndexed { i, v ->
        val ok = v != null && v <= limit
        if (ok && start < 0) start = i
        if (!ok && start >= 0) { out += start until i; start = -1 }
    }
    if (start >= 0) out += start until values.size
    return out
}

/** Число без лишних знаков; рядом с порогом — десятые, чтобы «15» не путало. */
fun formatNearLimit(v: Double, limit: Double): String {
    val r = v.roundToInt()
    val ambiguous = (r <= limit && v > limit) || (r > limit && v <= limit)
    return if (ambiguous) String.format(java.util.Locale.forLanguageTag("ru"), "%.1f", v) else r.toString()
}

/**
 * «Воздух по часам» (DESIGN.md §4): 24 столбика, синие — ниже порога, цвета смога — выше.
 * Тянешь по столбикам — выбираешь час; тянешь ручку справа — меняешь порог.
 *
 * @param values 24 значения, индекс 0 = сейчас
 * @param hourLabels подписи часов («22:00») для каждого индекса
 * @param onLimitChange null — порог не перетаскивается
 */
@Composable
fun DayRibbon(
    values: List<Double?>,
    hourLabels: List<String>,
    limit: Double,
    unitLabel: String,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onLimitChange: ((Double) -> Unit)? = null,
    whoLimit: Double? = null,
    height: Dp = Sizes.stripHeight,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val title = stringResource(R.string.ribbon_title)
    val legendOpen = stringResource(R.string.ribbon_legend_open)
    val legendDirty = stringResource(R.string.ribbon_legend_dirty)
    val nowLabel = stringResource(R.string.ribbon_now)
    val whoLabel = stringResource(R.string.ribbon_who)
    val limitLabel = stringResource(R.string.ribbon_limit)
    val openHours = values.count { it != null && it <= limit }
    val summary = stringResource(R.string.ribbon_cd, hourLabels.getOrElse(selectedIndex) { "" }, openHours, limit.roundToInt())
    val actNext = stringResource(R.string.ribbon_action_next_window)
    val actPrev = stringResource(R.string.ribbon_action_prev_window)
    val actUp = stringResource(R.string.ribbon_action_limit_up)
    val actDown = stringResource(R.string.ribbon_action_limit_down)

    val maxV = ((values.filterNotNull().maxOrNull() ?: limit) * 1.1).coerceAtLeast(limit * 1.2)
    val currentMaxV by rememberUpdatedState(maxV)
    val currentSelect by rememberUpdatedState(onSelect)
    val currentLimitChange by rememberUpdatedState(onLimitChange)
    val currentLimit by rememberUpdatedState(limit)
    val currentValues by rememberUpdatedState(values)
    val currentSelected by rememberUpdatedState(selectedIndex)
    var dragging by remember { mutableStateOf(false) }

    val colors = values.map { v ->
        val ok = v != null && v <= limit
        animateFloatAsState(if (ok) 1f else 0f, tween(220), label = "bar").value
    }

    fun select(i: Int) {
        val idx = i.coerceIn(0, values.lastIndex)
        if (idx == currentSelected) return
        val v = currentValues.getOrNull(idx)
        val prev = currentValues.getOrNull(currentSelected)
        val entering = v != null && v <= currentLimit && !(prev != null && prev <= currentLimit)
        haptics.performHapticFeedback(if (entering) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        currentSelect(idx)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = summary
                customActions = buildList {
                    val runs = runsBelow(values, limit)
                    runs.firstOrNull { it.first > selectedIndex }?.let { r ->
                        add(CustomAccessibilityAction(actNext) { onSelect(r.first); true })
                    }
                    runs.lastOrNull { it.first < selectedIndex }?.let { r ->
                        add(CustomAccessibilityAction(actPrev) { onSelect(r.first); true })
                    }
                    onLimitChange?.let { cb ->
                        add(CustomAccessibilityAction(actUp) { cb(limit + 1); true })
                        add(CustomAccessibilityAction(actDown) { cb((limit - 1).coerceAtLeast(1.0)); true })
                    }
                }
            }
            .pointerInput(values.size) {
                detectTapGestures(
                    onDoubleTap = { select(0) },
                    onTap = { p -> select(indexAt(p.x, size.width.toFloat(), values.size, density)) },
                )
            }
            .pointerInput(values.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val g = RibbonGeometry(w, h, density)
                    val onHandle = currentLimitChange != null &&
                        down.position.x > g.x1 - 4 * density &&
                        abs(down.position.y - g.y(currentLimit, currentMaxV)) < 24 * density
                    if (onHandle) {
                        dragging = true
                        down.consume()
                        var lastHaptic = currentLimit.roundToInt()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            val v = (currentMaxV * (g.base - ch.position.y) / (g.base - g.top)).roundToInt()
                                .coerceIn(3, (maxV * 0.95).roundToInt())
                            if (v != currentLimit.roundToInt()) {
                                if (v == whoLimit?.roundToInt() || abs(v - lastHaptic) >= 1) {
                                    haptics.performHapticFeedback(
                                        if (v == whoLimit?.roundToInt()) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                                    )
                                    lastHaptic = v
                                }
                                currentLimitChange?.invoke(v.toDouble())
                            }
                        }
                        dragging = false
                    } else {
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag != null) {
                            select(indexAt(drag.position.x, w, values.size, density))
                            horizontalDrag(drag.id) { change ->
                                change.consume()
                                select(indexAt(change.position.x, w, values.size, density))
                            }
                        }
                    }
                }
            },
    ) {
        val g = RibbonGeometry(size.width, size.height, density)
        val titleStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = scheme.onSurface)
        val smallStyle = TextStyle(fontFamily = Onest, fontSize = 11.sp, color = scheme.onSurfaceVariant)
        val boldSmall = smallStyle.copy(fontWeight = FontWeight.SemiBold, color = scheme.onSurface)

        val titleLayout = measurer.measure(title, titleStyle)
        drawText(titleLayout, topLeft = Offset(g.x0, 0f))
        drawText(measurer, unitLabel, Offset(g.x0 + titleLayout.size.width + 6 * density, 1 * density), smallStyle)
        drawLegend(measurer, listOf(scheme.primary to legendOpen, scheme.tertiary.copy(alpha = 0.55f) to legendDirty), smallStyle)

        drawRect(scheme.outlineVariant, Offset(g.x0, g.base), Size(g.x1 - g.x0, 1 * density))
        val bw = (g.step * 0.66f).coerceAtLeast(4 * density)
        runsBelow(values, limit).forEach { r ->
            val a = g.cx(r.first)
            val b = g.cx(r.last)
            drawRoundRect(scheme.primary, Offset(a - bw / 2, g.base + 3 * density), Size(b - a + bw, 3 * density), CornerRadius(1.5f * density))
        }
        values.forEachIndexed { i, v ->
            val value = v ?: return@forEachIndexed
            val top = g.y(value, maxV)
            val on = i == selectedIndex
            val okT = colors[i]
            val okTop = scheme.primary.copy(alpha = if (on) 1f else 0.90f)
            val okBot = scheme.primary.copy(alpha = if (on) 0.72f else 0.45f)
            val badTop = scheme.tertiary.copy(alpha = if (on) 0.95f else 0.56f)
            val badBot = scheme.tertiary.copy(alpha = if (on) 0.52f else 0.20f)
            val cTop = androidx.compose.ui.graphics.lerp(badTop, okTop, okT)
            val cBot = androidx.compose.ui.graphics.lerp(badBot, okBot, okT)
            if (on) {
                drawRoundRect(
                    color = cTop.copy(alpha = 0.14f),
                    topLeft = Offset(g.cx(i) - g.step * 0.48f, g.top),
                    size = Size(g.step * 0.96f, g.base - g.top),
                    cornerRadius = CornerRadius(4 * density),
                )
            }
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(cTop, cBot), startY = top, endY = g.base),
                topLeft = Offset(g.cx(i) - bw / 2, top),
                size = Size(bw, (g.base - top - density).coerceAtLeast(3 * density)),
                cornerRadius = CornerRadius(minOf(bw / 2, 4 * density)),
            )
        }
        values.getOrNull(selectedIndex)?.let { v ->
            val pillText = formatNearLimit(v, limit)
            val layout = measurer.measure(pillText, boldSmall.copy(color = scheme.onPrimary, fontSize = 11.sp))
            val padH = 6 * density
            val padV = 2 * density
            val pw = layout.size.width + padH * 2
            val ph = layout.size.height + padV * 2
            val px = (g.cx(selectedIndex) - pw / 2).coerceIn(g.x0, g.x1 - pw)
            val py = (g.y(v, maxV) - ph - 4 * density).coerceAtLeast(g.top - ph)
            val pillColor = if (v <= limit) scheme.primary else scheme.tertiary
            drawRoundRect(pillColor, Offset(px, py), Size(pw, ph), CornerRadius(ph / 2))
            drawText(layout, topLeft = Offset(px + padH, py + padV))
        }

        // порог: пунктир и ручка
        val yt = g.y(limit, maxV)
        drawLine(
            scheme.primary,
            Offset(g.x0, yt),
            Offset(g.x1 + 8 * density, yt),
            strokeWidth = 1.5f * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4 * density, 4 * density)),
        )
        val hx = g.x1 + 10 * density
        val handleW = 36 * density
        val handleH = 24 * density
        val scale = if (dragging) 1.12f else 1f
        drawRoundRect(
            scheme.primary,
            Offset(hx - (handleW * (scale - 1)) / 2, yt - handleH * scale / 2),
            Size(handleW * scale, handleH * scale),
            CornerRadius(handleH * scale / 2),
        )
        val limText = measurer.measure(limit.roundToInt().toString(), boldSmall.copy(color = scheme.onPrimary, fontSize = 12.sp))
        drawText(limText, topLeft = Offset(hx + (handleW - limText.size.width) / 2, yt - limText.size.height / 2))
        if (onLimitChange != null || whoLimit != null) {
            val tag = if (whoLimit != null && limit.roundToInt() == whoLimit.roundToInt()) whoLabel else limitLabel
            val tagLayout = measurer.measure(tag, smallStyle.copy(color = scheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Medium))
            drawText(tagLayout, topLeft = Offset(hx + (handleW - tagLayout.size.width) / 2, yt - handleH / 2 - tagLayout.size.height - 1 * density))
        }

        drawAxis(g, measurer, hourLabels, nowLabel, selectedIndex, smallStyle, boldSmall, size.height - 14 * density)
    }
}

private fun indexAt(x: Float, width: Float, count: Int, density: Float): Int {
    val g = RibbonGeometry(width, 0f, density)
    return floor((x - g.x0) / g.step).toInt().coerceIn(0, count - 1)
}

private class RibbonGeometry(w: Float, h: Float, density: Float) {
    val x0 = 8 * density
    val x1 = w - 50 * density
    val step = (x1 - x0) / 24f
    val top = 40 * density
    val base = h - 24 * density
    fun cx(i: Int) = x0 + (i + 0.5f) * step
    fun y(v: Double, maxV: Double) = base - (base - top) * (minOf(v, maxV) / maxV).toFloat()
}

private fun DrawScope.drawLegend(measurer: TextMeasurer, items: List<Pair<Color, String>>, style: TextStyle) {
    var x = size.width - 8 * density
    items.asReversed().forEach { (color, text) ->
        val layout = measurer.measure(text, style)
        x -= layout.size.width
        drawText(layout, topLeft = Offset(x, 1 * density))
        x -= 13 * density
        drawRoundRect(color, Offset(x, 4 * density), Size(9 * density, 9 * density), CornerRadius(2.5f * density))
        x -= 12 * density
    }
}

private fun DrawScope.drawAxis(
    g: RibbonGeometry,
    measurer: TextMeasurer,
    labels: List<String>,
    nowLabel: String,
    selected: Int,
    style: TextStyle,
    bold: TextStyle,
    y: Float,
) {
    listOf(0, 6, 12, 18).forEach { i ->
        if (abs(i - selected) < 3) return@forEach
        val text = if (i == 0) nowLabel else labels.getOrElse(i) { "" }
        val layout = measurer.measure(text, style)
        val x = if (i == 0) g.x0 else g.cx(i) - layout.size.width / 2
        drawText(layout, topLeft = Offset(x, y))
    }
    val text = if (selected == 0) nowLabel else labels.getOrElse(selected) { "" }
    val layout = measurer.measure(text, bold)
    val x = (g.cx(selected) - layout.size.width / 2).coerceIn(g.x0, g.x1 - layout.size.width)
    drawText(layout, topLeft = Offset(x, y))
}

/**
 * Сравнение (DESIGN.md §4.1): две строки по 24 клетки. Синяя клетка — чистый час,
 * клетка смога тем темнее, чем грязнее. Справа — сколько чистых часов.
 */
@Composable
fun CompareStrip(
    rows: List<Pair<String, List<Double?>>>,
    hourLabels: List<String>,
    limit: Double,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val haptics = LocalHapticFeedback.current
    val title = stringResource(R.string.compare_strip_title)
    val legendOpen = stringResource(R.string.compare_strip_legend_open, limit.roundToInt())
    val legendDirty = stringResource(R.string.compare_strip_legend_dirty)
    val nowLabel = stringResource(R.string.ribbon_now)
    val hoursFmt = stringResource(R.string.compare_strip_hours)
    val cd = rows.joinToString(". ") { (name, vals) ->
        "$name: " + String.format(hoursFmt, vals.count { it != null && it <= limit })
    }
    val currentSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)
    val rowH = 26f
    val gap = 10f
    val totalH = (30 + rows.size * (rowH + gap) + 28).dp

    fun pick(x: Float, w: Float, density: Float) {
        val x0 = 64 * density
        val x1 = w - 40 * density
        val maxCount = (rows.maxOfOrNull { it.second.size } ?: 24).coerceIn(1, 24)
        val idx = floor((x - x0) / ((x1 - x0) / 24f)).toInt().coerceIn(0, maxCount - 1)
        if (idx != currentSelected) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentSelect(idx)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(totalH)
            .semantics { contentDescription = cd }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { pick(it.x, size.width.toFloat(), density) }, onDoubleTap = { currentSelect(0) })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (drag != null) {
                        pick(drag.position.x, size.width.toFloat(), density)
                        horizontalDrag(drag.id) { c -> c.consume(); pick(c.position.x, size.width.toFloat(), density) }
                    }
                }
            },
    ) {
        val x0 = 64 * density
        val x1 = size.width - 40 * density
        val step = (x1 - x0) / 24f
        val topY = 30 * density
        val titleStyle = TextStyle(fontFamily = Onest, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = scheme.onSurface)
        val small = TextStyle(fontFamily = Onest, fontSize = 11.sp, color = scheme.onSurfaceVariant)
        drawText(measurer, title, Offset(8 * density, 0f), titleStyle)
        drawLegend(measurer, listOf(scheme.primary to legendOpen, scheme.tertiary.copy(alpha = 0.55f) to legendDirty), small)
        rows.forEachIndexed { r, (name, vals) ->
            val y = topY + r * (rowH + gap) * density
            val nameLayout = measurer.measure(
                text = name,
                style = titleStyle.copy(fontSize = 13.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = (x0 - 12 * density).toInt().coerceAtLeast(1)),
            )
            drawText(nameLayout, topLeft = Offset(8 * density, y + 4 * density))
            vals.take(24).forEachIndexed { i, v ->
                val ok = v != null && v <= limit
                val topC = when {
                    v == null -> scheme.outlineVariant
                    ok -> scheme.primary.copy(alpha = 0.96f)
                    else -> scheme.tertiary.copy(alpha = 0.22f + 0.58f * ((v - limit) / 45.0).coerceIn(0.0, 1.0).toFloat())
                }
                val botC = when {
                    v == null -> scheme.outlineVariant.copy(alpha = 0.5f)
                    ok -> scheme.primary.copy(alpha = 0.62f)
                    else -> topC.copy(alpha = topC.alpha * 0.55f)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(topC, botC), startY = y, endY = y + rowH * density),
                    topLeft = Offset(x0 + i * step + density, y),
                    size = Size(step - 2 * density, rowH * density),
                    cornerRadius = CornerRadius(4 * density),
                )
            }
            val n = vals.count { it != null && it <= limit }
            val countLayout = measurer.measure(
                String.format(hoursFmt, n),
                titleStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (n > 0) scheme.primary else scheme.onSurfaceVariant),
            )
            drawText(countLayout, topLeft = Offset(size.width - 6 * density - countLayout.size.width, y + 4 * density))
        }
        drawRoundRect(
            scheme.onSurface,
            Offset(x0 + selectedIndex * step - density, topY - 4 * density),
            Size(step + 2 * density, (rows.size * (rowH + gap) - gap + 8) * density),
            CornerRadius(5 * density),
            style = Stroke(width = 1.8f * density),
        )
        hourLabels.getOrNull(selectedIndex)?.let { hLbl ->
            val pillStyle = titleStyle.copy(color = scheme.onPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            val lay = measurer.measure("$hLbl:00", pillStyle)
            val pw = lay.size.width + 10 * density
            val ph = lay.size.height + 4 * density
            val px = (x0 + (selectedIndex + 0.5f) * step - pw / 2).coerceIn(x0, x1 - pw)
            val py = topY - ph - 6 * density
            drawRoundRect(scheme.primary, Offset(px, py), Size(pw, ph), CornerRadius(ph / 2))
            drawText(lay, topLeft = Offset(px + 5 * density, py + 2 * density))
        }
        val axisY = topY + rows.size * (rowH + gap) * density + 2 * density
        listOf(0, 6, 12, 18).forEach { i ->
            if (abs(i - selectedIndex) < 3) return@forEach
            val text = if (i == 0) nowLabel else hourLabels.getOrElse(i) { "" }
            val layout = measurer.measure(text, small)
            drawText(layout, topLeft = Offset(x0 + (i + 0.5f) * step - layout.size.width / 2, axisY))
        }
        val selText = if (selectedIndex == 0) nowLabel else hourLabels.getOrElse(selectedIndex) { "" }
        val selLayout = measurer.measure(selText, small.copy(fontWeight = FontWeight.SemiBold, color = scheme.onSurface))
        drawText(selLayout, topLeft = Offset((x0 + (selectedIndex + 0.5f) * step - selLayout.size.width / 2).coerceIn(x0, x1 - selLayout.size.width), axisY))
    }
}
