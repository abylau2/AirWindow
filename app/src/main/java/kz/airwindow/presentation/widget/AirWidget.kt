package kz.airwindow.presentation.widget

import androidx.glance.ImageProvider
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kz.airwindow.R
import kz.airwindow.domain.model.AirSeverity
import kz.airwindow.domain.model.Metric
import kz.airwindow.presentation.MainActivity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val Blue = Color(0xFF2F6FDE)
private val Beige = Color(0xFFBFA88A)
private val TextDark = Color(0xFF1B1F2A)
private val TextLight = Color(0xFFF1F3F8)
private val Muted = Color(0xFF7A8294)

private val SmallSize = DpSize(110.dp, 110.dp)
private val WideSize = DpSize(250.dp, 110.dp)
private val TallSize = DpSize(110.dp, 160.dp)
private val TimeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

data class WidgetState(
    val placeName: String?,
    val valueText: String,
    val unit: String,
    val severity: AirSeverity,
    val windowText: String,
    val bars: List<Pair<Double, Boolean>>, // value, overLimit
)

class AirWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SmallSize, TallSize, WideSize))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent { Content(state) }
    }

    private suspend fun loadState(context: Context): WidgetState {
        val ep = EntryPointAccessors.fromApplication(
            context.applicationContext,
            AirWidgetEntryPoint::class.java,
        )
        val settings = ep.settingsRepository().settings.first()
        val places = ep.placeRepository().observeAll().first()
        val place = places.firstOrNull { it.id == settings.selectedPlaceId } ?: places.firstOrNull()
        val unit = context.getString(
            if (settings.metric == Metric.PM25) R.string.widget_unit_pm25 else R.string.widget_unit_aqi,
        )
        if (place == null) {
            return WidgetState(
                null, context.getString(R.string.widget_empty_value), unit,
                AirSeverity.UNKNOWN, context.getString(R.string.widget_no_place), emptyList(),
            )
        }
        val hours = ep.airRepository().observeForecast(place.id).first()
        val now = LocalDateTime.now(ep.clock())
        val limit = settings.activeLimit
        val windows = ep.computeWindows()(hours, settings.metric, limit, now)
        val current = windows.slice.firstOrNull()
        val guidance = ep.evaluateGuidance()(current, windows, settings.metric, limit)
        val value = current?.valueFor(settings.metric)
        val valueText = value?.let {
            it.toInt().toString()
        } ?: context.getString(R.string.widget_empty_value)

        val next = windows.next
        val windowText = when {
            next == null -> context.getString(R.string.widget_no_windows)
            next.contains(now) -> context.getString(R.string.widget_open_now, next.endExclusive.format(TimeFmt))
            else -> context.getString(
                R.string.widget_window_range,
                next.start.format(TimeFmt),
                next.endExclusive.format(TimeFmt),
            )
        }
        val bars = windows.slice.take(12).mapNotNull { h ->
            h.valueFor(settings.metric)?.let { it to (it > limit) }
        }
        return WidgetState(place.name, valueText, unit, guidance.scale.severity, windowText, bars)
    }

    @Composable
    private fun Content(state: WidgetState) {
        val context = LocalContext.current
        val wide = LocalSize.current.width >= 200.dp
        val text = ColorProvider(day = TextDark, night = TextLight)
        val muted = ColorProvider(day = Muted, night = Muted)
        val statusColor = when (state.severity) {
            AirSeverity.CLEAN -> Blue
            AirSeverity.MODERATE -> Color(0xFF8A7355)
            AirSeverity.SMOG -> Color(0xFFC4622D)
            AirSeverity.HAZARDOUS -> Color(0xFFC0392B)
            AirSeverity.UNKNOWN -> Muted
        }
        val statusText = context.getString(
            when (state.severity) {
                AirSeverity.CLEAN -> R.string.widget_status_clean
                AirSeverity.MODERATE -> R.string.widget_status_moderate
                AirSeverity.SMOG -> R.string.widget_status_smog
                AirSeverity.HAZARDOUS -> R.string.widget_status_hazardous
                AirSeverity.UNKNOWN -> R.string.widget_status_unknown
            },
        )

        val dirty = state.severity != AirSeverity.CLEAN && state.severity != AirSeverity.UNKNOWN
        val chipText = ColorProvider(day = Color.White, night = TextDark)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(if (dirty) R.drawable.widget_bg_smog else R.drawable.widget_bg_clean))
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
        ) {
            Text(
                state.placeName ?: context.getString(R.string.widget_name_short),
                maxLines = 1,
                style = TextStyle(color = muted, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(state.valueText, style = TextStyle(color = text, fontSize = if (wide) 36.sp else 32.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.width(4.dp))
                Column {
                    Text(state.unit, style = TextStyle(color = muted, fontSize = 10.sp))
                    Text(statusText, style = TextStyle(color = ColorProvider(statusColor, statusColor), fontSize = 13.sp, fontWeight = FontWeight.Medium))
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            // Столбики ближайших часов: синие — можно открыть, бежевые — грязно.
            if (wide || LocalSize.current.height >= 130.dp) {
                if (wide) BarsRow(state.bars, barWidth = 10.dp, maxHeight = 18.dp)
                else BarsRow(state.bars.take(6), barWidth = 7.dp, maxHeight = 30.dp)
                Spacer(GlanceModifier.height(8.dp))
            }
            // Главный ответ виджета — когда открыть окно — в синей плашке.
            Box(
                modifier = GlanceModifier
                    .background(ImageProvider(R.drawable.widget_chip))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    state.windowText,
                    maxLines = if (wide) 1 else 2,
                    style = TextStyle(color = chipText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                )
            }
        }
    }

    @Composable
    private fun BarsRow(bars: List<Pair<Double, Boolean>>, barWidth: Dp, maxHeight: Dp) {
        if (bars.isEmpty()) return
        val maxV = bars.maxOf { it.first }.coerceAtLeast(1.0)
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(maxHeight),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { (v, over) ->
                val h = 4.dp + (maxHeight - 4.dp) * (v / maxV).toFloat()
                val c = if (over) Beige else Blue
                Box(
                    modifier = GlanceModifier
                        .width(barWidth)
                        .height(h)
                        .background(ColorProvider(c, c))
                        .cornerRadius(3.dp),
                ) {}
                Spacer(GlanceModifier.width(3.dp))
            }
        }
    }
}
