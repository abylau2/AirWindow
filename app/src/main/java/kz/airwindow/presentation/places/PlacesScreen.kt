package kz.airwindow.presentation.places

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.components.scene.sceneSeedOf
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun PlacesRoute(
    onOpenPlace: (String) -> Unit,
    onAddPlace: () -> Unit,
    onEditPlace: (String) -> Unit = onOpenPlace,
    viewModel: PlacesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlacesScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenPlace = onOpenPlace,
        onAddPlace = onAddPlace,
        onEditPlace = onEditPlace,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    state: PlacesUiState,
    onEvent: (PlacesEvent) -> Unit,
    onOpenPlace: (String) -> Unit,
    onAddPlace: () -> Unit,
    onEditPlace: (String) -> Unit = onOpenPlace,
) {
    val snackbarHost = remember { SnackbarHostState() }
    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(PlacesEvent.SnackbarShown)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.places_v3_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier.padding(bottom = Sizes.floatingBarClearance),
            )
        },
    ) { padding ->
        when (val content = state.content) {
            PlacesContent.Loading -> LoadingState(Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance))
            PlacesContent.Empty -> EmptyState(
                icon = Icons.Outlined.AddLocationAlt,
                title = stringResource(R.string.places_v3_empty_title),
                text = stringResource(R.string.places_empty_text),
                actionLabel = stringResource(R.string.action_add_place),
                onAction = onAddPlace,
                modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
            )
            is PlacesContent.Error -> ErrorState(
                message = content.message,
                retryLabel = stringResource(R.string.action_retry),
                onRetry = { onEvent(PlacesEvent.Retry) },
                modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
            )
            is PlacesContent.Data -> LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Spacing.m,
                    end = Spacing.m,
                    top = padding.calculateTopPadding() + Spacing.s,
                    bottom = padding.calculateBottomPadding() + Sizes.floatingBarClearance,
                ),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                content.cleanest?.let { best ->
                    item(key = "cleanest", span = { GridItemSpan(maxLineSpan) }) {
                        CleanestLine(best)
                    }
                }
                items(items = content.tiles, key = { it.place.id }) { tile ->
                    PlaceTileItem(
                        tile = tile,
                        hour = content.hour,
                        onClick = { onOpenPlace(tile.place.id) },
                        onEdit = { onEditPlace(tile.place.id) },
                        onDelete = { onEvent(PlacesEvent.AskDelete(tile.place)) },
                    )
                }
                item(key = "add") {
                    AddWindowTile(onClick = onAddPlace)
                }
            }
        }
    }

    state.placeToDelete?.let { target ->
        val hour = (state.content as? PlacesContent.Data)?.hour ?: 12f
        ConfirmDialog(
            title = stringResource(R.string.places_v3_delete_title, target.name),
            text = stringResource(R.string.places_v3_delete_text),
            confirmLabel = stringResource(R.string.places_v3_delete_confirm),
            dismissLabel = stringResource(R.string.places_v3_delete_dismiss),
            onConfirm = { onEvent(PlacesEvent.ConfirmDelete) },
            onDismiss = { onEvent(PlacesEvent.DismissDelete) },
            destructive = true,
            media = {
                WindowScene(
                    hour = hour,
                    pm25 = null,
                    isOpen = false,
                    seed = sceneSeedOf(target.id, target.name, target.district),
                    frame = SceneFrame.Framed,
                    blinds = true,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(18.dp)),
                )
            },
        )
    }
}

@Composable
private fun CleanestLine(best: PlaceTile) {
    val value = tileValueText(best)
    val nameColor = MaterialTheme.colorScheme.onSurface
    Text(
        text = buildAnnotatedString {
            append(stringResource(R.string.places_v3_cleanest_prefix))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = nameColor)) {
                append(best.place.name)
            }
            if (value != null) append(", $value")
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun tileValueText(tile: PlaceTile): String? {
    val v = tile.value ?: return null
    val rounded = v.roundToInt().toString()
    return when (tile.metric) {
        Metric.PM25 -> stringResource(R.string.places_v3_value_pm25, rounded)
        Metric.US_AQI -> stringResource(R.string.places_v3_value_aqi, rounded)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaceTileItem(
    tile: PlaceTile,
    hour: Float,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tilt by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tilt",
    )
    var menuOpen by remember { mutableStateOf(false) }
    val tileDescription = stringResource(R.string.places_v3_tile_cd, tile.place.name)

    Column(
        modifier = Modifier
            .graphicsLayer {
                rotationX = 5f * tilt
                rotationY = -4f * tilt
                scaleX = 1f - 0.03f * tilt
                scaleY = 1f - 0.03f * tilt
                cameraDistance = 12f * density
            }
            .semantics { contentDescription = tileDescription }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = { menuOpen = true },
            ),
    ) {
        WindowScene(
            hour = hour,
            pm25 = tile.pm25,
            isOpen = tile.isOpen,
            seed = sceneSeedOf(tile.place.id, tile.place.name, tile.place.district),
            frame = SceneFrame.Framed,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .shadow(10.dp, AirShape.window)
                .clip(AirShape.window),
        )
        Spacer(Modifier.height(Spacing.s))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tile.place.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            tileValueText(tile)?.let { value ->
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = Spacing.xs),
                )
            }
        }
        tileSubText(tile.status)?.let { sub ->
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = if (tile.isOpen) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.places_v3_menu_edit)) },
                onClick = {
                    menuOpen = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.places_v3_menu_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun tileSubText(status: TileStatus): String? = when (status) {
    TileStatus.Unknown -> null
    is TileStatus.OpenUntil -> stringResource(R.string.places_v3_open_until, formatTime(status.time))
    is TileStatus.OpensAt -> stringResource(R.string.places_v3_opens_at, formatTime(status.time))
    TileStatus.ClosedToday -> stringResource(R.string.places_v3_closed_today)
}

private fun formatTime(time: LocalTime): String = time.format(timeFormatter)

@Composable
private fun AddWindowTile(onClick: () -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    val hatch = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val label = stringResource(R.string.places_v3_add_window)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(AirShape.window)
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val step = 14.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(hatch, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 1.dp.toPx())
                x += step
            }
            val sw = 1.5.dp.toPx()
            drawRoundRect(
                color = line,
                topLeft = Offset(sw / 2, sw / 2),
                size = Size(size.width - sw, size.height - sw),
                cornerRadius = CornerRadius(26.dp.toPx()),
                style = Stroke(width = sw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
