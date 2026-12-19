package kz.airwindow.presentation.components.scene

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.presentation.theme.TabularNums
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

/** Один час для ленты дня. */
data class TimelineHour(val time: LocalDateTime, val value: Double?)

private sealed interface TimelineItem {
    val key: String
    data class Day(val time: LocalDateTime) : TimelineItem { override val key = "day-$time" }
    data class Sun(val time: LocalDateTime, val label: String, val sunrise: Boolean) : TimelineItem { override val key = "sun-$time-$sunrise" }
    data class WindowHead(val start: LocalDateTime, val end: LocalDateTime, val hours: Int) : TimelineItem { override val key = "win-$start" }
    data class Hour(val hour: TimelineHour, val ok: Boolean, val first: Boolean, val last: Boolean, val isNow: Boolean) : TimelineItem {
        override val key = "h-${hour.time}"
    }
}

private val HourFmt = DateTimeFormatter.ofPattern("HH:mm")

private fun build(hours: List<TimelineHour>, limit: Double): List<TimelineItem> {
    val out = mutableListOf<TimelineItem>()
    hours.forEachIndexed { i, h ->
        val ok = h.value != null && h.value <= limit
        val prevOk = i > 0 && hours[i - 1].value?.let { it <= limit } == true
        val nextOk = i < hours.lastIndex && hours[i + 1].value?.let { it <= limit } == true
        if (i > 0 && h.time.hour == 0) out += TimelineItem.Day(h.time)
        val date = h.time.toLocalDate()
        val rise = AlmatySun.sunriseHour(date)
        val set = AlmatySun.sunsetHour(date)
        if (h.time.hour == floor(rise).toInt() && i > 0) {
            out += TimelineItem.Sun(h.time, timeOf(rise), sunrise = true)
        }
        if (h.time.hour == floor(set).toInt() && i > 0) {
            out += TimelineItem.Sun(h.time, timeOf(set), sunrise = false)
        }
        if (ok && !prevOk) {
            var e = i
            while (e < hours.lastIndex && hours[e + 1].value?.let { it <= limit } == true) e++
            out += TimelineItem.WindowHead(h.time, hours[e].time.plusHours(1), e - i + 1)
        }
        out += TimelineItem.Hour(h, ok, first = ok && !prevOk, last = ok && !nextOk, isNow = i == 0)
    }
    return out
}

private fun timeOf(hours: Double): String {
    val total = (hours * 60).toInt()
    return "%02d:%02d".format(total / 60, total % 60)
}

/**
 * «По часам» как лента дня (DESIGN.md §7.3): нить неба слева, полоски по PM2.5,
 * окна собраны в блок с заголовком, рассвет/закат и смена дня — вставками.
 */
fun LazyListScope.hourTimelineItems(
    hours: List<TimelineHour>,
    limit: Double,
    wordFor: (Double) -> Int,
) {
    val items = build(hours, limit)
    val maxV = hours.mapNotNull { it.value }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    items(items.size, key = { items[it].key }, contentType = { items[it]::class }) { idx ->
        when (val item = items[idx]) {
            is TimelineItem.Day -> TimelineEvent(item.time.hour.toFloat()) {
                val day = item.time.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("ru"))
                val month = item.time.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("ru"))
                Text(
                    text = "$day, ${item.time.dayOfMonth} $month".uppercase(Locale.forLanguageTag("ru")),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            is TimelineItem.Sun -> TimelineEvent(item.time.hour.toFloat()) {
                Icon(Icons.Outlined.WbTwilight, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(if (item.sunrise) R.string.timeline_sunrise else R.string.timeline_sunset, item.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is TimelineItem.WindowHead -> WindowHeader(item)
            is TimelineItem.Hour -> HourRow(item, maxV, limit, wordFor)
        }
    }
}

@Composable
private fun SkyThread(hour: Float, modifier: Modifier = Modifier) {
    val a = skyAt(hour)
    val b = skyAt(hour + 1f)
    Box(
        modifier
            .width(6.dp)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(lerp(a.top, a.bottom, 0.35f), lerp(b.top, b.bottom, 0.35f)))),
    )
}

@Composable
private fun TimelineEvent(hour: Float, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(10.dp).fillMaxHeight(), contentAlignment = Alignment.Center) { SkyThread(hour) }
        Spacer(Modifier.width(12.dp))
        content()
    }
}

@Composable
private fun WindowHeader(item: TimelineItem.WindowHead) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 40.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).background(scheme.primary, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Window, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.timeline_window, item.start.format(HourFmt), item.end.format(HourFmt)),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = pluralStringResource(R.plurals.hours_count, item.hours, item.hours),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HourRow(item: TimelineItem.Hour, maxV: Double, limit: Double, wordFor: (Double) -> Int) {
    val scheme = MaterialTheme.colorScheme
    val v = item.hour.value
    val fraction by animateFloatAsState(
        targetValue = ((v ?: 0.0) / maxV).toFloat().coerceIn(0.08f, 1f),
        animationSpec = spring(dampingRatio = 0.8f),
        label = "hourBar",
    )
    val shape = RoundedCornerShape(
        topStart = if (item.first) 14.dp else 0.dp,
        topEnd = if (item.first) 14.dp else 0.dp,
        bottomStart = if (item.last) 14.dp else 0.dp,
        bottomEnd = if (item.last) 14.dp else 0.dp,
    )
    val label = if (item.isNow) stringResource(R.string.ribbon_now) else item.hour.time.format(HourFmt)
    val word = when {
        v == null -> stringResource(R.string.timeline_no_data)
        item.ok -> stringResource(R.string.timeline_can_open)
        else -> stringResource(wordFor(v))
    }
    val valueText = v?.let { formatNearLimit(it, limit) } ?: stringResource(R.string.today_dash)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 16.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label, $valueText, $word" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(10.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            SkyThread(item.hour.time.hour.toFloat())
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(if (item.ok) scheme.primary.copy(alpha = 0.08f) else Color.Transparent, shape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = label,
                modifier = Modifier.width(52.dp),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = TabularNums,
                    fontWeight = if (item.isNow) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = if (item.isNow) scheme.onSurface else scheme.onSurfaceVariant,
            )
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction * 0.78f)
                        .height(22.dp)
                        .background(
                            if (item.ok) scheme.primary else scheme.tertiary.copy(alpha = 0.34f),
                            RoundedCornerShape(7.dp),
                        ),
                )
                Spacer(Modifier.width(8.dp))
                Text(valueText, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = TabularNums))
            }
            Text(
                text = word,
                modifier = Modifier.width(84.dp),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (item.ok) FontWeight.SemiBold else FontWeight.Normal),
                color = if (item.ok) scheme.primary else scheme.onSurfaceVariant,
            )
        }
    }
}
