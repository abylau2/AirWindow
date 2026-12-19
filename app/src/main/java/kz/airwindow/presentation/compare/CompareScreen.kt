package kz.airwindow.presentation.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import kz.airwindow.presentation.components.WindowStrip
import kz.airwindow.presentation.theme.AirTheme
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
            CompareContent.Loading -> LoadingState(Modifier.padding(padding))
            CompareContent.NotEnoughPlaces -> EmptyState(
                icon = Icons.AutoMirrored.Outlined.CompareArrows,
                title = stringResource(R.string.compare_empty_title),
                text = stringResource(R.string.compare_empty_text),
                actionLabel = stringResource(R.string.action_add_place),
                onAction = onAddPlace,
                modifier = Modifier.padding(padding),
            )
            is CompareContent.Error -> ErrorState(
                message = content.message,
                retryLabel = stringResource(R.string.action_retry),
                onRetry = { onEvent(CompareEvent.Retry) },
                modifier = Modifier.padding(padding),
            )
            is CompareContent.Data -> {
                val cmp = content.comparison
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    // Delta summary banner
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = AirTheme.colors.openContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val deltaText = if (cmp.betterPlaceName != null) {
                            stringResource(R.string.compare_delta_more, cmp.hoursDiff, cmp.betterPlaceName)
                        } else {
                            stringResource(R.string.compare_delta_equal, cmp.resultA.openHours)
                        }
                        Text(
                            text = deltaText,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(Spacing.m),
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= Sizes.twoColumnBreakpoint
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                            ) {
                                CompareCard(
                                    label = stringResource(R.string.compare_place_a),
                                    place = cmp.placeA,
                                    allPlaces = content.places,
                                    result = cmp.resultA,
                                    metric = content.metric,
                                    limit = content.limit,
                                    onSelect = { onEvent(CompareEvent.SelectPlaceA(it)) },
                                    modifier = Modifier.weight(1f),
                                )
                                CompareCard(
                                    label = stringResource(R.string.compare_place_b),
                                    place = cmp.placeB,
                                    allPlaces = content.places,
                                    result = cmp.resultB,
                                    metric = content.metric,
                                    limit = content.limit,
                                    onSelect = { onEvent(CompareEvent.SelectPlaceB(it)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                CompareCard(
                                    label = stringResource(R.string.compare_place_a),
                                    place = cmp.placeA,
                                    allPlaces = content.places,
                                    result = cmp.resultA,
                                    metric = content.metric,
                                    limit = content.limit,
                                    onSelect = { onEvent(CompareEvent.SelectPlaceA(it)) },
                                )
                                CompareCard(
                                    label = stringResource(R.string.compare_place_b),
                                    place = cmp.placeB,
                                    allPlaces = content.places,
                                    result = cmp.resultB,
                                    metric = content.metric,
                                    limit = content.limit,
                                    onSelect = { onEvent(CompareEvent.SelectPlaceB(it)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareCard(
    label: String,
    place: Place,
    allPlaces: List<Place>,
    result: WindowsResult,
    metric: Metric,
    limit: Double,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val unit = AirFormat.unitLabel(metric)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Sizes.touchTarget),
                ) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    allPlaces.forEach { candidate ->
                        DropdownMenuItem(
                            text = { Text(candidate.name) },
                            onClick = {
                                expanded = false
                                onSelect(candidate.id)
                            },
                        )
                    }
                }
            }

            val minVal = result.cleanestValue?.let { AirFormat.metricValueInt(it) }
                ?: stringResource(R.string.today_dash)
            Text(
                text = stringResource(
                    R.string.compare_summary,
                    result.openHours,
                    result.longest?.hours ?: 0,
                    minVal,
                    unit,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xs))
            WindowStrip(
                hours = result.slice,
                windowsResult = result,
                metric = metric,
                limit = limit,
                nowIndex = 0,
                selectedIndex = null,
                onHourTap = { _, _ -> },
                height = Sizes.stripCompareHeight,
                showLegend = false,
            )
        }
    }
}
