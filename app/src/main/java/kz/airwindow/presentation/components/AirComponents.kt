package kz.airwindow.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.presentation.navigation.Route
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import java.time.LocalDateTime

@Composable
fun NextWindowCard(
    result: WindowsResult,
    metric: Metric,
    limit: Double,
    now: LocalDateTime,
    modifier: Modifier = Modifier,
) {
    val next = result.next
    val unit = AirFormat.unitLabel(metric)
    val containerColor = if (next != null) {
        AirTheme.colors.openContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val accentColor = if (next != null) {
        AirTheme.colors.open
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (next != null) Icons.Outlined.Air else Icons.Outlined.Window,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                when {
                    result.allMissing -> {
                        Text(
                            text = stringResource(R.string.today_window_all_null),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    next != null -> {
                        val title = if (next.contains(now)) {
                            stringResource(R.string.today_window_active_title, AirFormat.time(next.endExclusive))
                        } else {
                            stringResource(R.string.today_window_upcoming_title)
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.today_window_detail,
                                AirFormat.time(next.start),
                                AirFormat.time(next.endExclusive),
                                next.hours,
                                AirFormat.metricValueInt(next.maxValue),
                                unit,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        Text(
                            text = stringResource(R.string.today_window_none_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        val cleanest = result.cleanestHour
                        val cleanestVal = result.cleanestValue
                        if (cleanest != null && cleanestVal != null) {
                            Text(
                                text = stringResource(
                                    R.string.today_window_none_text,
                                    AirFormat.metricValueInt(limit),
                                    unit,
                                    AirFormat.time(cleanest.time),
                                    AirFormat.metricValueInt(cleanestVal),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LimitSlider(
    metric: Metric,
    limit: Double,
    onLimitChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = AirFormat.unitLabel(metric)
    val valueRange = if (metric == Metric.PM25) 5f..100f else 20f..200f
    val presets = if (metric == Metric.PM25) listOf(10, 15, 25, 35) else listOf(25, 50, 75, 100)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.today_slider_label, AirFormat.metricValueInt(limit), unit),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Slider(
            value = limit.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { raw ->
                val snapped = if (metric == Metric.PM25) {
                    kotlin.math.round(raw).toDouble()
                } else {
                    (kotlin.math.round(raw / 5f) * 5f).toDouble()
                }
                onLimitChange(snapped)
            },
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            presets.forEach { preset ->
                FilterChip(
                    selected = kotlin.math.abs(limit - preset.toDouble()) < 0.5,
                    onClick = { onLimitChange(preset.toDouble()) },
                    label = {
                        Text(
                            text = preset.toString(),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    modifier = Modifier.heightIn(min = Sizes.touchTarget),
                )
            }
        }
    }
}

@Composable
fun PlaceRow(
    place: Place,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(horizontal = Spacing.m, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = buildString {
                    if (!place.district.isNullOrBlank()) {
                        append(place.district)
                        append(" · ")
                    }
                    append(stringResource(R.string.places_coords, place.lat, place.lon))
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (place.notify) {
                    Icons.Outlined.NotificationsActive
                } else {
                    Icons.Outlined.NotificationsOff
                },
                contentDescription = stringResource(
                    if (place.notify) R.string.places_notify_on else R.string.places_notify_off,
                ),
                tint = if (place.notify) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(Sizes.touchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete_place_cd),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun AirBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
) {
    NavigationBar {
        val items = listOf(
            Triple(Route.Today.path, R.string.nav_today, Icons.Outlined.Window),
            Triple(Route.Places.path, R.string.nav_places, Icons.Outlined.LocationOn),
            Triple(Route.Compare.path, R.string.nav_compare, Icons.AutoMirrored.Outlined.CompareArrows),
            Triple(Route.Settings.path, R.string.nav_settings, Icons.Outlined.Settings),
        )
        items.forEach { (route, labelRes, icon) ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(route) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(labelRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
            )
        }
    }
}
