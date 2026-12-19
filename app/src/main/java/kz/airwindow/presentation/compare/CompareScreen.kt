package kz.airwindow.presentation.compare

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.domain.model.WindowsResult
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.scene.CompareStrip
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.components.scene.pm25FromAqi
import kz.airwindow.presentation.components.scene.sceneSeedOf
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

@Composable
fun CompareRoute(
    onAddPlace: () -> Unit,
    viewModel: CompareViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CompareScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onAddPlace = onAddPlace,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(
    state: CompareUiState,
    onEvent: (CompareEvent) -> Unit,
    onAddPlace: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.compare_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
    ) { padding ->
        when (val content = state.content) {
            CompareContent.Loading -> LoadingState(Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance))
            CompareContent.NotEnoughPlaces -> EmptyState(
                icon = Icons.AutoMirrored.Outlined.CompareArrows,
                title = stringResource(R.string.compare_empty_title),
                text = stringResource(R.string.compare_empty_text),
                actionLabel = stringResource(R.string.action_add_place),
                onAction = onAddPlace,
                modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
            )
            is CompareContent.Error -> ErrorState(
                message = content.message,
                retryLabel = stringResource(R.string.action_retry),
                onRetry = { onEvent(CompareEvent.Retry) },
                modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
            )
            is CompareContent.Data -> CompareData(
                content = content,
                onEvent = onEvent,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun CompareData(
    content: CompareContent.Data,
    onEvent: (CompareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cmp = content.comparison
    var selectedHour by rememberSaveable { mutableIntStateOf(0) }
    val a = cmp.resultA
    val b = cmp.resultB
    val count = minOf(a.slice.size, b.slice.size)
    val index = if (count == 0) 0 else selectedHour.coerceIn(0, count - 1)
    val valuesA = a.slice.map { it.valueFor(content.metric) }
    val valuesB = b.slice.map { it.valueFor(content.metric) }
    val hourLabels = a.slice.map { stringResource(R.string.compare_hour_label, it.time.hour) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth > Sizes.twoColumnBreakpoint
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.m, end = Spacing.m, top = Spacing.s, bottom = Sizes.floatingBarClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlacePicker(
                    selected = cmp.placeA,
                    places = content.places,
                    onSelect = { onEvent(CompareEvent.SelectPlaceA(it)) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onEvent(CompareEvent.SwapPlaces) },
                    modifier = Modifier.size(Sizes.touchTarget),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                        contentDescription = stringResource(R.string.compare_swap_cd),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                PlacePicker(
                    selected = cmp.placeB,
                    places = content.places,
                    onSelect = { onEvent(CompareEvent.SelectPlaceB(it)) },
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = verdictText(
                    betterName = cmp.betterPlaceName,
                    hoursDiff = cmp.hoursDiff,
                    equalHours = a.openHours,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Selected hour comparison pill
            val hourPointA = a.slice.getOrNull(index)
            val hourPointB = b.slice.getOrNull(index)
            val hourText = hourPointA?.let { AirFormat.time(it.time) }
                ?: hourPointB?.let { AirFormat.time(it.time) }
                ?: stringResource(R.string.today_dash)
            val valAText = hourPointA?.valueFor(content.metric)?.let { AirFormat.metricValueInt(it) }
                ?: stringResource(R.string.today_dash)
            val valBText = hourPointB?.valueFor(content.metric)?.let { AirFormat.metricValueInt(it) }
                ?: stringResource(R.string.today_dash)
            Surface(
                shape = AirShape.pill,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Text(
                    text = stringResource(
                        R.string.compare_hour_pill,
                        hourText,
                        cmp.placeA.name,
                        valAText,
                        cmp.placeB.name,
                        valBText,
                        AirFormat.unitLabel(content.metric),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                )
            }

            val scenes: @Composable (Modifier) -> Unit = { m ->
                Row(modifier = m, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    CompareScene(
                        place = cmp.placeA,
                        result = a,
                        pointIndex = index,
                        metric = content.metric,
                        limit = content.limit,
                        modifier = Modifier.weight(1f),
                    )
                    CompareScene(
                        place = cmp.placeB,
                        result = b,
                        pointIndex = index,
                        metric = content.metric,
                        limit = content.limit,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val strip: @Composable (Modifier) -> Unit = { m ->
                Surface(
                    shape = AirShape.card,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = m,
                ) {
                    CompareStrip(
                        rows = listOf(cmp.placeA.name to valuesA, cmp.placeB.name to valuesB),
                        hourLabels = hourLabels,
                        limit = content.limit,
                        selectedIndex = index,
                        onSelect = { selectedHour = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.sm),
                    )
                }
            }

            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    scenes(Modifier.weight(1f))
                    strip(Modifier.weight(1f))
                }
            } else {
                scenes(Modifier.fillMaxWidth())
                strip(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun verdictText(betterName: String?, hoursDiff: Int, equalHours: Int): AnnotatedString {
    if (betterName == null) {
        return AnnotatedString(stringResource(R.string.compare_delta_equal, equalHours))
    }
    val amount = AirFormat.pluralHours(hoursDiff)
    val full = stringResource(R.string.compare_verdict_more, betterName, amount)
    val start = full.lastIndexOf(amount)
    val primary = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        if (start < 0) {
            append(full)
        } else {
            append(full.substring(0, start))
            withStyle(SpanStyle(color = primary)) { append(amount) }
            append(full.substring(start + amount.length))
        }
    }
}

@Composable
private fun CompareScene(
    place: Place,
    result: WindowsResult,
    pointIndex: Int,
    metric: Metric,
    limit: Double,
    modifier: Modifier = Modifier,
) {
    val point = result.slice.getOrNull(pointIndex)
    val value = point?.valueFor(metric)
    val cleanHours = AirFormat.pluralCleanHours(result.openHours)
    val caption = if (value != null) {
        stringResource(R.string.compare_caption, place.name, AirFormat.metricValueInt(value), cleanHours)
    } else {
        stringResource(R.string.compare_caption_no_value, place.name, cleanHours)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        WindowScene(
            hour = point?.time?.hour?.toFloat() ?: 12f,
            pm25 = point?.pm25 ?: pm25FromAqi(point?.usAqi),
            isOpen = value != null && value <= limit,
            seed = sceneSeedOf(place.id, place.name, place.district),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.8f)
                .clip(AirShape.window),
            frame = SceneFrame.Framed,
            contentDescription = stringResource(R.string.compare_scene_cd, place.name, caption),
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlacePicker(
    selected: Place,
    places: List<Place>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        TextField(
            value = selected.name,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.compare_pick_label)) },
            textStyle = MaterialTheme.typography.titleMedium,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = AirShape.field,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            places.forEach { candidate ->
                DropdownMenuItem(
                    text = { Text(candidate.name, style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        expanded = false
                        onSelect(candidate.id)
                    },
                )
            }
        }
    }
}
