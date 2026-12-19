package kz.airwindow.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

@Composable
fun WindowStrip(
    hours: List<HourPoint>,
    windowsResult: WindowsResult?,
    metric: Metric,
    limit: Double,
    nowIndex: Int,
    selectedIndex: Int?,
    onHourTap: (Int, HourPoint) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Sizes.stripHeight,
    showLegend: Boolean = true,
) {
    val openColor = AirTheme.colors.open
    val closedColor = AirTheme.colors.closed
    val missingColor = MaterialTheme.colorScheme.outline
    val highlightColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface

    val barColors = List(24) { idx ->
        val value = hours.getOrNull(idx)?.valueFor(metric)
        val target = when {
            value == null -> missingColor
            value <= limit -> openColor
            else -> closedColor
        }
        animateColorAsState(
            targetValue = target,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "barColor$idx",
        ).value
    }

    val cd = if (windowsResult?.next != null) {
        stringResource(
            R.string.today_strip_cd,
            windowsResult.openHours,
            "${AirFormat.time(windowsResult.next.start)}–${AirFormat.time(windowsResult.next.endExclusive)}",
        )
    } else {
        stringResource(R.string.today_strip_cd_none)
    }

    val maxVal = (hours.mapNotNull { it.valueFor(metric) }.maxOrNull() ?: limit)
        .coerceAtLeast(limit * 1.25)
        .coerceAtLeast(10.0)

    Column(modifier = modifier.fillMaxWidth()) {
        // Brackets row above the bars for green open runs
        if (hours.isNotEmpty() && windowsResult != null && windowsResult.windows.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                windowsResult.windows.take(4).forEach { w ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AirTheme.colors.openContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${AirFormat.hour(w.start)}–${AirFormat.hour(w.endExclusive)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AirTheme.colors.open,
                        )
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = cd }
                .pointerInput(hours) {
                    detectTapGestures { offset ->
                        if (hours.isEmpty()) return@detectTapGestures
                        val slotWidth = size.width / 24f
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, (hours.size - 1).coerceAtLeast(0))
                        hours.getOrNull(idx)?.let { onHourTap(idx, it) }
                    }
                },
        ) {
            val count = 24
            val gap = 2.dp.toPx()
            val totalGap = gap * (count - 1)
            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)
            val topPadding = 12.dp.toPx()
            val usableHeight = (size.height - topPadding).coerceAtLeast(10f)
            val hatchStep = 6.dp.toPx()

            for (i in 0 until count) {
                val x = i * (barWidth + gap)
                val hour = hours.getOrNull(i)
                val value = hour?.valueFor(metric)
                val isSelected = selectedIndex == i

                if (value == null) {
                    val missingH = usableHeight * 0.25f
                    val topY = size.height - missingH
                    drawRoundRect(
                        color = missingColor.copy(alpha = 0.45f),
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, missingH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                } else {
                    val fraction = (value / maxVal).toFloat().coerceIn(0.10f, 1.0f)
                    val barH = usableHeight * fraction
                    val topY = size.height - barH
                    val color = barColors[i]
                    val isClosed = value > limit

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )

                    // Diagonal hatching for closed hours (accessibility beyond color)
                    if (isClosed) {
                        clipRect(left = x, top = topY, right = x + barWidth, bottom = size.height) {
                            var hy = topY - barWidth
                            while (hy < size.height + barWidth) {
                                drawLine(
                                    color = surfaceColor.copy(alpha = 0.35f),
                                    start = Offset(x, hy),
                                    end = Offset(x + barWidth, hy + barWidth),
                                    strokeWidth = 1.2.dp.toPx(),
                                )
                                hy += hatchStep
                            }
                        }
                    }

                    if (isSelected) {
                        drawRoundRect(
                            color = highlightColor,
                            topLeft = Offset(x, topY),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
            }

            // Limit dashed horizontal line
            val limitFraction = (limit / maxVal).toFloat().coerceIn(0.05f, 0.98f)
            val limitY = size.height - usableHeight * limitFraction
            drawLine(
                color = onSurface.copy(alpha = 0.72f),
                start = Offset(0f, limitY),
                end = Offset(size.width, limitY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            )

            // Current hour vertical marker
            if (nowIndex in 0 until count) {
                val nowX = nowIndex * (barWidth + gap) + barWidth / 2f
                drawLine(
                    color = highlightColor,
                    start = Offset(nowX, 0f),
                    end = Offset(nowX, size.height),
                    strokeWidth = 2.dp.toPx(),
                )
                drawCircle(
                    color = highlightColor,
                    radius = 4.dp.toPx(),
                    center = Offset(nowX, 4.dp.toPx()),
                )
            }
        }

        // Hour axis labels every 3 hours
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(0, 3, 6, 9, 12, 15, 18, 21).forEach { offset ->
                val label = hours.getOrNull(offset)?.let { AirFormat.hour(it.time) }
                    ?: if (offset == nowIndex) stringResource(R.string.today_strip_now) else ""
                Text(
                    text = if (offset == nowIndex && offset == 0) {
                        stringResource(R.string.today_strip_now)
                    } else {
                        label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (offset == nowIndex) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showLegend) {
            Spacer(Modifier.height(Spacing.s))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(
                    color = AirTheme.colors.open,
                    label = stringResource(R.string.today_strip_legend_open),
                )
                LegendDot(
                    color = AirTheme.colors.closed,
                    label = stringResource(R.string.today_strip_legend_closed),
                    hatched = true,
                )
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    hatched: Boolean = false,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp)),
        ) {
            drawRect(color = color)
            if (hatched) {
                drawLine(
                    color = surfaceColor.copy(alpha = 0.55f),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
        }
        Spacer(Modifier.width(Spacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
