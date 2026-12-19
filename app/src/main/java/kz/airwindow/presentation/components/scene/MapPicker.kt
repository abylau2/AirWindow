package kz.airwindow.presentation.components.scene

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kz.airwindow.R
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay

private const val ALMATY_LAT = 43.2389
private const val ALMATY_LON = 76.8897

data class MapPlacePin(
    val name: String,
    val lat: Double,
    val lon: Double,
    val isClean: Boolean?,
    val subtitle: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPickerDialog(
    initialLat: Double?,
    initialLon: Double?,
    onPick: (lat: Double, lon: Double) -> Unit,
    onDismiss: () -> Unit,
    savedPins: List<MapPlacePin> = emptyList(),
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val context = LocalContext.current
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val hasPoint = initialLat != null && initialLon != null
        var center by remember {
            mutableStateOf(
                GeoPoint(initialLat ?: ALMATY_LAT, initialLon ?: ALMATY_LON),
            )
        }
        val mapView = remember {
            Configuration.getInstance().apply {
                userAgentValue = "AirWindow/1.0 (${context.packageName})"
                osmdroidBasePath = context.cacheDir.resolve("osmdroid")
                osmdroidTileCache = context.cacheDir.resolve("osmdroid/tiles")
            }
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                minZoomLevel = 10.0
                maxZoomLevel = 19.0
                controller.setZoom(if (hasPoint) 14.0 else 12.0)
                controller.setCenter(center)
                // Родительский диалог не должен перехватывать жесты карты.
                setOnTouchListener { v, ev ->
                    if (ev.action == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (ev.action == MotionEvent.ACTION_UP) v.performClick()
                    false
                }
                addMapListener(object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        (mapCenter as? GeoPoint)?.let { center = GeoPoint(it.latitude, it.longitude) }
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        (mapCenter as? GeoPoint)?.let { center = GeoPoint(it.latitude, it.longitude) }
                        return false
                    }
                })
            }
        }
        DisposableEffect(mapView) {
            mapView.onResume()
            onDispose {
                mapView.onPause()
                mapView.onDetach()
            }
        }

        val cleanColor = MaterialTheme.colorScheme.primary.toArgb()
        val smogColor = MaterialTheme.colorScheme.tertiary.toArgb()
        val unknownColor = MaterialTheme.colorScheme.outline.toArgb()
        val ringColor = MaterialTheme.colorScheme.surface.toArgb()
        val pinCleanLabel = stringResource(R.string.map_pin_clean)
        val pinSmogLabel = stringResource(R.string.map_pin_smog)

        Surface(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.map_title)) },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.map_close_cd))
                            }
                        },
                    )
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { mapView },
                        update = { view ->
                            view.overlayManager.tilesOverlay.setColorFilter(
                                if (dark) TilesOverlay.INVERT_COLORS else null,
                            )
                            view.overlays.removeAll { it is Marker }
                            savedPins.forEach { pin ->
                                val dotColor = when (pin.isClean) {
                                    true -> cleanColor
                                    false -> smogColor
                                    null -> unknownColor
                                }
                                val status = when (pin.isClean) {
                                    true -> pinCleanLabel
                                    false -> pinSmogLabel
                                    null -> null
                                }
                                val marker = Marker(view).apply {
                                    position = GeoPoint(pin.lat, pin.lon)
                                    title = pin.name
                                    subDescription = listOfNotNull(pin.subtitle, status).joinToString(" · ")
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    icon = createPinDrawable(context, dotColor, ringColor)
                                }
                                view.overlays.add(marker)
                            }
                            view.invalidate()
                        },
                    )
                    if (savedPins.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    RoundedCornerShape(12.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                Text(pinCleanLabel, style = MaterialTheme.typography.labelSmall)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                                Text(pinSmogLabel, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Box(Modifier.align(Alignment.Center)) {
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .size(width = 12.dp, height = 5.dp)
                                .alpha(0.35f)
                                .background(MaterialTheme.colorScheme.onSurface, CircleShape),
                        )
                        Icon(
                            Icons.Default.Place,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp).offset(y = (-24).dp),
                        )
                    }
                    Text(
                        stringResource(R.string.map_attribution),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .padding(horizontal = 4.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(16.dp)
                            .fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                stringResource(
                                    R.string.map_coords,
                                    "%.5f".format(java.util.Locale.US, center.latitude),
                                    "%.5f".format(java.util.Locale.US, center.longitude),
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                            Button(
                                onClick = { onPick(center.latitude, center.longitude) },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                            ) { Text(stringResource(R.string.map_pick)) }
                        }
                    }
                }
            }
        }
    }
}

private fun createPinDrawable(
    context: android.content.Context,
    fillArgb: Int,
    ringArgb: Int,
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (18f * density).toInt().coerceAtLeast(18)
    val bmp = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val r = sizePx / 2f
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringArgb }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillArgb }
    canvas.drawCircle(r, r, r, ringPaint)
    canvas.drawCircle(r, r, r - 2.5f * density, fillPaint)
    return BitmapDrawable(context.resources, bmp)
}
