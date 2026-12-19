package kz.airwindow.presentation.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LimitSlider
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.NextWindowCard
import kz.airwindow.presentation.components.StatusBanner
import kz.airwindow.presentation.components.WindowStrip
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

@Composable
fun TodayRoute(
    onAddPlace: () -> Unit,
    onOpenCompare: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TodayScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onAddPlace = onAddPlace,
        onOpenCompare = onOpenCompare,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    onEvent: (TodayEvent) -> Unit,
    onAddPlace: () -> Unit,
    onOpenCompare: () -> Unit,
) {
    val snackbarHost = remember { SnackbarHostState() }
    var showPlacePicker by rememberSaveable { mutableStateOf(false) }
    var selectedHourIdx by rememberSaveable { mutableStateOf<Int?>(null) }

    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(TodayEvent.SnackbarShown)
        }
    }

    val data = state.content as? TodayContent.Data

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (data != null) {
                        Column(
                            modifier = Modifier.clickable(enabled = data.places.size > 1) {
                                showPlacePicker = true
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = data.selectedPlace.name,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                if (data.places.size > 1) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDropDown,
                                        contentDescription = stringResource(R.string.action_switch_place_cd),
                                    )
                                }
                            }
                            Text(
                                text = AirFormat.shortDate(data.now),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.nav_today),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                },
                actions = {
                    if (data != null) {
                        IconButton(
                            onClick = { onEvent(TodayEvent.Refresh) },
                            modifier = Modifier.size(Sizes.touchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.action_refresh),
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        when (val content = state.content) {
            TodayContent.Loading -> LoadingState(Modifier.padding(padding))
            TodayContent.Empty -> EmptyState(
                icon = Icons.Outlined.AddLocationAlt,
                title = stringResource(R.string.today_empty_title),
                text = stringResource(R.string.today_empty_text),
                actionLabel = stringResource(R.string.action_add_place),
                onAction = onAddPlace,
                modifier = Modifier.padding(padding),
            )
            is TodayContent.Error -> ErrorState(
                message = content.message,
                retryLabel = stringResource(R.string.action_retry),
                onRetry = { onEvent(TodayEvent.Retry) },
                modifier = Modifier.padding(padding),
            )
            is TodayContent.Data -> {
                PullToRefreshBox(
                    isRefreshing = content.isRefreshing,
                    onRefresh = { onEvent(TodayEvent.Refresh) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Spacing.m, vertical = Spacing.s),
                    ) {
                        val isWide = maxWidth >= Sizes.twoColumnBreakpoint
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                                ) {
                                    TodayStatusBanners(content)
                                    CurrentReadingBlock(content)
                                    NextWindowCard(
                                        result = content.windowsResult,
                                        metric = content.metric,
                                        limit = content.limit,
                                        now = content.now,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                                ) {
                                    TodayStripSection(
                                        content = content,
                                        selectedHourIdx = selectedHourIdx,
                                        onHourTap = { idx ->
                                            selectedHourIdx = if (selectedHourIdx == idx) null else idx
                                        },
                                    )
                                    LimitSlider(
                                        metric = content.metric,
                                        limit = content.limit,
                                        onLimitChange = { onEvent(TodayEvent.LimitChanged(it)) },
                                    )
                                    TodayFactsRow(content)
                                    TodayFooterActions(content, onOpenCompare)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(Spacing.m),
                            ) {
                                TodayStatusBanners(content)
                                CurrentReadingBlock(content)
                                NextWindowCard(
                                    result = content.windowsResult,
                                    metric = content.metric,
                                    limit = content.limit,
                                    now = content.now,
                                )
                                TodayStripSection(
                                    content = content,
                                    selectedHourIdx = selectedHourIdx,
                                    onHourTap = { idx ->
                                        selectedHourIdx = if (selectedHourIdx == idx) null else idx
                                    },
                                )
                                LimitSlider(
                                    metric = content.metric,
                                    limit = content.limit,
                                    onLimitChange = { onEvent(TodayEvent.LimitChanged(it)) },
                                )
                                TodayFactsRow(content)
                                TodayFooterActions(content, onOpenCompare)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlacePicker && data != null) {
        PlacePickerDialog(
            places = data.places,
            selectedId = data.selectedPlace.id,
            onSelect = { id ->
                onEvent(TodayEvent.SelectPlace(id))
                showPlacePicker = false
            },
            onDismiss = { showPlacePicker = false },
        )
    }
}

@Composable
private fun TodayStatusBanners(content: TodayContent.Data) {
    val fetchedLabel = content.fetchedAt?.let { AirFormat.timeFromEpochMs(it) } ?: stringResource(R.string.today_dash)
    AnimatedVisibility(
        visible = content.isOfflineBanner,
        enter = slideInVertically() + fadeIn(),
        exit = slideOutVertically() + fadeOut(),
    ) {
        StatusBanner(text = stringResource(R.string.today_status_offline_cache, fetchedLabel))
    }
    AnimatedVisibility(
        visible = !content.isOfflineBanner && content.isStale,
        enter = slideInVertically() + fadeIn(),
        exit = slideOutVertically() + fadeOut(),
    ) {
        StatusBanner(text = stringResource(R.string.today_status_stale, fetchedLabel))
    }
}

@Composable
private fun CurrentReadingBlock(content: TodayContent.Data) {
    val currentVal = content.currentHour?.valueFor(content.metric)
    val unit = AirFormat.unitLabel(content.metric)
    val valueColor = when {
        currentVal == null -> MaterialTheme.colorScheme.onSurfaceVariant
        currentVal <= content.limit -> AirTheme.colors.open
        currentVal <= content.limit * 1.5 -> AirTheme.colors.warn
        else -> AirTheme.colors.bad
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = currentVal?.let { AirFormat.metricValueInt(it) } ?: stringResource(R.string.today_dash),
                style = MaterialTheme.typography.displayLarge,
                color = valueColor,
            )
            Column(modifier = Modifier.padding(bottom = 10.dp)) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val secondary = when (content.metric) {
                    Metric.PM25 -> content.currentHour?.usAqi?.let {
                        stringResource(R.string.today_secondary_aqi, it)
                    }
                    Metric.US_AQI -> content.currentHour?.pm25?.let {
                        stringResource(R.string.today_secondary_pm25, AirFormat.metricValue(it, Metric.PM25))
                    }
                }
                if (secondary != null) {
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        val subtitle = when {
            currentVal == null -> stringResource(R.string.today_now_no_data)
            currentVal <= content.limit -> stringResource(
                R.string.today_now_below,
                AirFormat.metricValueInt(currentVal),
                unit,
                AirFormat.metricValueInt(content.limit),
            )
            else -> stringResource(
                R.string.today_now_above,
                AirFormat.metricValueInt(currentVal),
                unit,
                AirFormat.metricValueInt(content.limit),
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodayStripSection(
    content: TodayContent.Data,
    selectedHourIdx: Int?,
    onHourTap: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        WindowStrip(
            hours = content.windowsResult.slice,
            windowsResult = content.windowsResult,
            metric = content.metric,
            limit = content.limit,
            nowIndex = 0,
            selectedIndex = selectedHourIdx,
            onHourTap = { idx, _ -> onHourTap(idx) },
        )
        val tappedHour = selectedHourIdx?.let { content.windowsResult.slice.getOrNull(it) }
        AnimatedVisibility(visible = tappedHour != null) {
            if (tappedHour != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val pmText = tappedHour.pm25?.let { AirFormat.metricValue(it, Metric.PM25) }
                        ?: stringResource(R.string.today_dash)
                    val aqiText = tappedHour.usAqi?.toString()
                        ?: stringResource(R.string.today_dash)
                    Text(
                        text = stringResource(
                            R.string.today_selected_hour,
                            AirFormat.time(tappedHour.time),
                            pmText,
                            aqiText,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayFactsRow(content: TodayContent.Data) {
    val result = content.windowsResult
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            FactCard(
                label = stringResource(R.string.today_fact_open),
                value = stringResource(R.string.today_hour_value, result.openHours),
                modifier = Modifier.weight(1f),
            )
            FactCard(
                label = stringResource(R.string.today_fact_longest),
                value = result.longest?.let { stringResource(R.string.today_hour_value, it.hours) }
                    ?: stringResource(R.string.today_dash),
                modifier = Modifier.weight(1f),
            )
            FactCard(
                label = stringResource(R.string.today_fact_cleanest),
                value = result.cleanestHour?.let { AirFormat.time(it.time) }
                    ?: stringResource(R.string.today_dash),
                modifier = Modifier.weight(1f),
            )
        }
        if (result.gaps > 0) {
            Text(
                text = stringResource(R.string.today_fact_gaps, result.gaps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FactCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(Spacing.m)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TodayFooterActions(
    content: TodayContent.Data,
    onOpenCompare: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OutlinedButton(
            onClick = onOpenCompare,
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(Spacing.s))
            Text(
                text = stringResource(R.string.action_compare),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        content.fetchedAt?.let { ts ->
            Text(
                text = stringResource(R.string.today_updated_at, AirFormat.timeFromEpochMs(ts)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlacePickerDialog(
    places: List<Place>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.today_place_picker_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column {
                places.forEach { place ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(place.id) }
                            .padding(vertical = Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = place.id == selectedId,
                            onClick = { onSelect(place.id) },
                        )
                        Spacer(Modifier.width(Spacing.s))
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
