package kz.airwindow.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.domain.model.ActivityAdvice
import kz.airwindow.domain.model.ActivityKind
import kz.airwindow.domain.model.ActivityLevel
import kz.airwindow.domain.model.AirScaleStatus
import kz.airwindow.domain.model.AirSeverity
import kz.airwindow.domain.model.DayOutlook
import kz.airwindow.domain.model.Metric
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val ScaleGreen = Color(0xFF22A06B)
private val ScaleAmber = Color(0xFFD4A72C)
private val ScaleOrange = Color(0xFFD97706)
private val ScaleRed = Color(0xFFC9372C)

private val ScaleGreenDark = Color(0xFF4ADE9E)
private val ScaleAmberDark = Color(0xFFF0C75E)
private val ScaleOrangeDark = Color(0xFFF59E42)
private val ScaleRedDark = Color(0xFFF07167)

/**
 * Apple Weather / BreezoMeter-style horizontal air quality spectrum bar
 * with WHO multiplier pill so users instantly understand the scale.
 */
@Composable
fun AirSpectrumBar(
    scale: AirScaleStatus,
    modifier: Modifier = Modifier,
) {
    if (scale.severity == AirSeverity.UNKNOWN) return
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val green = if (isDark) ScaleGreenDark else ScaleGreen
    val amber = if (isDark) ScaleAmberDark else ScaleAmber
    val orange = if (isDark) ScaleOrangeDark else ScaleOrange
    val red = if (isDark) ScaleRedDark else ScaleRed

    val badgeColor = when (scale.severity) {
        AirSeverity.CLEAN -> green
        AirSeverity.MODERATE -> amber
        AirSeverity.SMOG -> orange
        AirSeverity.HAZARDOUS -> red
        AirSeverity.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val severityLabel = when (scale.severity) {
        AirSeverity.CLEAN -> stringResource(R.string.scale_clean)
        AirSeverity.MODERATE -> stringResource(R.string.scale_moderate)
        AirSeverity.SMOG -> stringResource(R.string.scale_smog)
        AirSeverity.HAZARDOUS -> stringResource(R.string.scale_hazardous)
        AirSeverity.UNKNOWN -> stringResource(R.string.scale_unknown)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = scale.progress.coerceIn(0.03f, 0.97f),
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "spectrumProgress",
    )
    val thumbStroke = MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AirShape.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(badgeColor),
                    )
                    Text(
                        text = severityLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                scale.whoRatio?.let { ratio ->
                    val whoText = if (ratio <= 1.05) {
                        stringResource(R.string.scale_who_ok)
                    } else {
                        stringResource(R.string.scale_who_ratio, String.format(Locale.US, "%.1f", ratio))
                    }
                    Surface(
                        shape = CircleShape,
                        color = badgeColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    ) {
                        Text(
                            text = whoText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
            ) {
                val barH = 7.dp.toPx()
                val topY = (size.height - barH) / 2f
                val radius = CornerRadius(barH / 2f, barH / 2f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to green,
                        0.33f to amber,
                        0.66f to orange,
                        1f to red,
                    ),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, barH),
                    cornerRadius = radius,
                )
                val cx = size.width * animatedProgress
                val cy = size.height / 2f
                drawCircle(
                    color = badgeColor.copy(alpha = 0.28f),
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = thumbStroke,
                    radius = 6.5.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = badgeColor,
                    radius = 4.2.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.scale_tick_who),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.scale_moderate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.scale_smog),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.scale_hazardous),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Plume Labs / IQAir-inspired 2x2 plain-language activity guidance grid:
 * translates raw PM2.5/AQI into instant everyday decisions.
 */
@Composable
fun ActivityGuidanceGrid(
    activities: List<ActivityAdvice>,
    modifier: Modifier = Modifier,
) {
    if (activities.isEmpty()) return
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.guidance_title),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        val rows = activities.chunked(2)
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { advice ->
                    ActivityTile(
                        advice = advice,
                        isDark = isDark,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActivityTile(
    advice: ActivityAdvice,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = when (advice.level) {
        ActivityLevel.GOOD -> if (isDark) ScaleGreenDark else ScaleGreen
        ActivityLevel.CAUTION -> if (isDark) ScaleAmberDark else ScaleAmber
        ActivityLevel.AVOID -> if (isDark) ScaleOrangeDark else ScaleRed
    }
    val icon: ImageVector = when (advice.kind) {
        ActivityKind.VENTILATE -> Icons.Rounded.Window
        ActivityKind.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
        ActivityKind.SPORT -> Icons.AutoMirrored.Rounded.DirectionsRun
        ActivityKind.MASK -> Icons.Rounded.HealthAndSafety
    }
    val title = when (advice.kind) {
        ActivityKind.VENTILATE -> stringResource(R.string.guidance_vent_title)
        ActivityKind.WALK -> stringResource(R.string.guidance_walk_title)
        ActivityKind.SPORT -> stringResource(R.string.guidance_sport_title)
        ActivityKind.MASK -> stringResource(R.string.guidance_mask_title)
    }
    val timeText = advice.bestHour?.let { AirFormat.time(it) }
    val verdict = when (advice.kind) {
        ActivityKind.VENTILATE -> when (advice.level) {
            ActivityLevel.GOOD -> stringResource(R.string.guidance_vent_good)
            ActivityLevel.CAUTION, ActivityLevel.AVOID ->
                if (timeText != null) stringResource(R.string.guidance_vent_at, timeText)
                else stringResource(R.string.guidance_vent_avoid)
        }
        ActivityKind.WALK -> when (advice.level) {
            ActivityLevel.GOOD -> stringResource(R.string.guidance_walk_good)
            ActivityLevel.CAUTION -> stringResource(R.string.guidance_walk_caution)
            ActivityLevel.AVOID ->
                if (timeText != null) stringResource(R.string.guidance_walk_at, timeText)
                else stringResource(R.string.guidance_walk_avoid)
        }
        ActivityKind.SPORT -> when (advice.level) {
            ActivityLevel.GOOD -> stringResource(R.string.guidance_sport_good)
            ActivityLevel.CAUTION, ActivityLevel.AVOID ->
                if (timeText != null) stringResource(R.string.guidance_sport_at, timeText)
                else stringResource(R.string.guidance_sport_avoid)
        }
        ActivityKind.MASK -> when (advice.level) {
            ActivityLevel.GOOD -> stringResource(R.string.guidance_mask_good)
            ActivityLevel.CAUTION -> stringResource(R.string.guidance_mask_caution)
            ActivityLevel.AVOID -> stringResource(R.string.guidance_mask_avoid)
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = verdict,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (advice.level == ActivityLevel.GOOD) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        accent
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private val DayFmt = DateTimeFormatter.ofPattern("d MMM", Locale("ru"))

/**
 * Breezy Weather / Mercury Weather-inspired 3-day outlook card with min-max range bars
 * and best ventilation windows.
 */
@Composable
fun DayOutlookCard(
    outlooks: List<DayOutlook>,
    metric: Metric,
    limit: Double,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    if (outlooks.isEmpty()) return
    val globalMax = maxOf(
        outlooks.maxOfOrNull { it.maxValue } ?: limit,
        limit * 1.25,
        1.0,
    )
    val openColor = AirTheme.colors.open
    val closedColor = AirTheme.colors.warn
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val unit = stringResource(if (metric == Metric.PM25) R.string.unit_pm25 else R.string.unit_aqi)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AirShape.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.outlook_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            outlooks.forEach { day ->
                val dayLabel = when (day.date) {
                    today -> stringResource(R.string.outlook_today)
                    today.plusDays(1) -> stringResource(R.string.outlook_tomorrow)
                    today.plusDays(2) -> stringResource(R.string.outlook_day_after)
                    else -> day.date.format(DayFmt)
                }
                val cleanSub = if (day.openHours > 0) {
                    val win = day.bestWindow
                    if (win != null && day.openHours < day.totalHours) {
                        stringResource(
                            R.string.outlook_window_short,
                            AirFormat.time(win.start),
                            AirFormat.time(win.endExclusive),
                        )
                    } else {
                        stringResource(R.string.outlook_clean_hours, day.openHours)
                    }
                } else {
                    stringResource(R.string.outlook_no_windows)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.width(108.dp)) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = cleanSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day.openHours > 0) openColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp),
                    ) {
                        val barH = 6.dp.toPx()
                        val y = (size.height - barH) / 2f
                        val r = CornerRadius(barH / 2f, barH / 2f)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(0f, y),
                            size = Size(size.width, barH),
                            cornerRadius = r,
                        )
                        val startFrac = (day.minValue / globalMax).toFloat().coerceIn(0f, 0.92f)
                        val endFrac = (day.maxValue / globalMax).toFloat().coerceIn(startFrac + 0.08f, 1f)
                        val leftColor = if (day.minValue <= limit) openColor else closedColor
                        val rightColor = if (day.maxValue <= limit) openColor else closedColor
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(leftColor, rightColor),
                                startX = size.width * startFrac,
                                endX = size.width * endFrac,
                            ),
                            topLeft = Offset(size.width * startFrac, y),
                            size = Size(size.width * (endFrac - startFrac), barH),
                            cornerRadius = r,
                        )
                        val limitX = (limit / globalMax).toFloat().coerceIn(0.05f, 0.95f) * size.width
                        drawLine(
                            color = openColor.copy(alpha = 0.65f),
                            start = Offset(limitX, 0f),
                            end = Offset(limitX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.outlook_range,
                            day.minValue.roundToInt().toString(),
                            day.maxValue.roundToInt().toString(),
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(48.dp),
                    )
                }
            }
        }
    }
}
