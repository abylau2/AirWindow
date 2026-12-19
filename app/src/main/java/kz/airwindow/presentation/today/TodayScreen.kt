package kz.airwindow.presentation.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.Place
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.StatusBanner
import kz.airwindow.presentation.components.scene.DayRibbon
import kz.airwindow.presentation.components.scene.GlassPill
import kz.airwindow.presentation.components.scene.IconBubble
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.components.scene.airWordRes
import kz.airwindow.presentation.components.scene.ambientColor
import kz.airwindow.presentation.components.scene.pm25FromAqi
import kz.airwindow.presentation.components.scene.sceneSeedOf
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

private const val PARALLAX = 0.55f
private const val HAZE_PM25 = 80.0
private const val WHO_PM25_LIMIT = 15.0
private val SandDot = Color(0xFFE3B57E)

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

private fun hourOf(point: HourPoint): Float = point.time.hour + point.time.minute / 60f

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
    var selectedHourIdx by rememberSaveable { mutableStateOf(0) }

    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(TodayEvent.SnackbarShown)
        }
    }

    val data = state.content as? TodayContent.Data
    val selectedHour = data?.let { it.windowsResult.slice.getOrNull(selectedHourIdx) ?: it.currentHour }
    val selectedPm = selectedHour?.let { it.pm25 ?: pm25FromAqi(it.usAqi) }
    val ambient = when {
        selectedHour != null -> ambientColor(hourOf(selectedHour), selectedPm)
        else -> ambientColor(12f, HAZE_PM25)
    }
    val surface = MaterialTheme.colorScheme.surface
    val tint by animateColorAsState(lerp(surface, ambient, 0.12f), tween(600), label = "screenTint")
    val onHero = state.content is TodayContent.Data || state.content is TodayContent.Loading
    val barContent = if (onHero) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(tint, surface))),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        if (data != null) {
                            Column(
                                modifier = Modifier
                                    .heightIn(min = Sizes.touchTarget)
                                    .clickable(enabled = data.places.size > 1) { showPlacePicker = true },
                                verticalArrangement = Arrangement.Center,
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
                                    color = barContent.copy(alpha = 0.8f),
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                        titleContentColor = barContent,
                        actionIconContentColor = barContent,
                        navigationIconContentColor = barContent,
                    ),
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
                TodayContent.Loading -> LoadingHero()
                TodayContent.Empty -> EmptyState(
                    icon = Icons.Outlined.AddLocationAlt,
                    title = stringResource(R.string.today_empty_title),
                    text = stringResource(R.string.today_empty_text),
                    actionLabel = stringResource(R.string.action_add_place),
                    onAction = onAddPlace,
                    modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
                )
                is TodayContent.Error -> ErrorState(
                    message = content.message,
                    retryLabel = stringResource(R.string.action_retry),
                    onRetry = { onEvent(TodayEvent.Retry) },
                    modifier = Modifier.padding(padding).padding(bottom = Sizes.floatingBarClearance),
                )
                is TodayContent.Data -> PullToRefreshBox(
                    isRefreshing = content.isRefreshing,
                    onRefresh = { onEvent(TodayEvent.Refresh) },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    TodayData(
                        content = content,
                        selectedIdx = selectedHourIdx,
                        onSelect = { selectedHourIdx = it },
                        onEvent = onEvent,
                        onOpenCompare = onOpenCompare,
                    )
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
private fun LoadingHero() {
    Box(Modifier.fillMaxSize()) {
        WindowScene(
            hour = 12f,
            pm25 = HAZE_PM25,
            isOpen = false,
            seed = 1,
            frame = SceneFrame.Glass,
            modifier = Modifier.fillMaxSize(),
            contentDescription = stringResource(R.string.today_loading_sky),
        )
        TopScrim()
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Spacing.l)
                .padding(bottom = Sizes.floatingBarClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.today_loading_sky),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            LinearProgressIndicator(
                modifier = Modifier.width(160.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
private fun TopScrim() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent))),
    )
}

@Composable
private fun TodayData(
    content: TodayContent.Data,
    selectedIdx: Int,
    onSelect: (Int) -> Unit,
    onEvent: (TodayEvent) -> Unit,
    onOpenCompare: () -> Unit,
) {
    val selectedHour = content.windowsResult.slice.getOrNull(selectedIdx) ?: content.currentHour
    val selectedPm = selectedHour?.let { it.pm25 ?: pm25FromAqi(it.usAqi) }
    val ambient = ambientColor(selectedHour?.let { hourOf(it) } ?: content.now.hour.toFloat(), selectedPm)
    val sheetColor by animateColorAsState(
        lerp(MaterialTheme.colorScheme.surface, ambient, 0.10f),
        tween(600),
        label = "sheetTint",
    )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > Sizes.twoColumnBreakpoint) {
            Row(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Hero(
                        content = content,
                        hour = selectedHour,
                        isNow = selectedIdx == 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(sheetColor)
                        .verticalScroll(rememberScrollState())
                        .padding(top = Spacing.xl * 2, bottom = Sizes.floatingBarClearance)
                        .padding(horizontal = Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    SheetContent(content, selectedIdx, onSelect, onEvent, onOpenCompare)
                }
            }
        } else {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(Sizes.heroHeight - Sizes.sheetOverlap),
                    ) {
                        Hero(
                            content = content,
                            hour = selectedHour,
                            isNow = selectedIdx == 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .requiredHeight(Sizes.heroHeight)
                                .graphicsLayer {
                                    // читаем скролл в фазе отрисовки, без рекомпозиции на каждый кадр
                                    val offset = if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else 0
                                    translationY = offset * PARALLAX
                                },
                        )
                    }
                }
                item(key = "sheet") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, AirShape.sheet, clip = false)
                            .background(sheetColor, AirShape.sheet)
                            .padding(horizontal = Spacing.m)
                            .padding(top = Spacing.sm, bottom = Sizes.floatingBarClearance),
                        verticalArrangement = Arrangement.spacedBy(Spacing.m),
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .size(width = 32.dp, height = 4.dp)
                                .background(
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(percent = 50),
                                ),
                        )
                        SheetContent(content, selectedIdx, onSelect, onEvent, onOpenCompare)
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(
    content: TodayContent.Data,
    hour: HourPoint?,
    isNow: Boolean,
    modifier: Modifier = Modifier,
) {
    val value = hour?.valueFor(content.metric)
    val pm25 = hour?.let { it.pm25 ?: pm25FromAqi(it.usAqi) }
    val isOpen = value != null && value <= content.limit
    val wordRes = value?.let { airWordRes(it, content.metric) }
    val word = wordRes?.let { stringResource(it) }
    val timeLabel = hour?.let { AirFormat.time(it.time) } ?: stringResource(R.string.today_dash)
    val valueLabel = value?.let { AirFormat.metricValueInt(it) } ?: stringResource(R.string.today_dash)
    val sceneCd = stringResource(R.string.scene_cd, timeLabel, valueLabel, word ?: stringResource(R.string.today_dash))

    Box(modifier) {
        WindowScene(
            hour = hour?.let { hourOf(it) } ?: content.now.hour.toFloat(),
            pm25 = pm25,
            isOpen = isOpen,
            seed = sceneSeedOf(content.selectedPlace.id),
            frame = SceneFrame.Glass,
            modifier = Modifier.fillMaxSize(),
            contentDescription = sceneCd,
        )
        TopScrim()
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l + Sizes.sheetOverlap),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = if (isNow) {
                    stringResource(R.string.today_label_now, timeLabel)
                } else {
                    stringResource(R.string.today_label_hour, timeLabel)
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedContent(
                    targetState = valueLabel,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn()) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut())
                    },
                    label = "heroValue",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(Spacing.s))
                Text(
                    text = AirFormat.unitLabel(content.metric),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = Spacing.sm),
                )
            }
            if (word != null) {
                GlassPill(
                    text = if (isOpen) stringResource(R.string.today_pill_open, word) else word,
                    dotColor = if (isOpen) AirTheme.colors.glow else SandDot,
                )
            }
        }
    }
}

@Composable
private fun SheetContent(
    content: TodayContent.Data,
    selectedIdx: Int,
    onSelect: (Int) -> Unit,
    onEvent: (TodayEvent) -> Unit,
    onOpenCompare: () -> Unit,
) {
    TodayStatusBanners(content)
    AnswerBlock(content)
    RibbonCard(content, selectedIdx, onSelect, onEvent)
    Text(
        text = stringResource(
            R.string.today_summary_clean,
            pluralStringResource(R.plurals.hours_count, content.windowsResult.openHours, content.windowsResult.openHours),
        ),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.xs),
    )
    CompareRow(onOpenCompare)
    content.fetchedAt?.let { ts ->
        Text(
            text = stringResource(R.string.today_footer_updated, AirFormat.timeFromEpochMs(ts)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xs),
        )
    }
}

@Composable
private fun AnswerBlock(content: TodayContent.Data) {
    val result = content.windowsResult
    val next = result.next
    val unit = AirFormat.unitLabel(content.metric)
    val title = when {
        result.allMissing -> stringResource(R.string.today_window_all_null)
        next == null -> stringResource(R.string.today_answer_none)
        next.contains(content.now) -> stringResource(R.string.today_answer_now)
        else -> stringResource(R.string.today_answer_at, AirFormat.time(next.start))
    }
    val range = next?.takeIf { !result.allMissing }?.let {
        if (it.hours >= HOURS_IN_DAY) {
            stringResource(R.string.today_answer_all_day)
        } else {
            stringResource(R.string.today_answer_range, AirFormat.time(it.start), AirFormat.time(it.endExclusive))
        }
    }
    val cleanest = result.cleanestHour
    val cleanestVal = result.cleanestValue
    val sub = when {
        result.allMissing -> null
        next != null -> stringResource(
            R.string.today_answer_sub,
            next.hours,
            AirFormat.metricValueInt(next.maxValue),
            unit,
        )
        cleanest != null && cleanestVal != null -> stringResource(
            R.string.today_window_none_text,
            AirFormat.metricValueInt(content.limit),
            unit,
            AirFormat.time(cleanest.time),
            AirFormat.metricValueInt(cleanestVal),
        )
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(
                icon = Icons.Outlined.Window,
                rounded = true,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (range != null) {
            AnimatedContent(
                targetState = range,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn()) togetherWith
                        (slideOutVertically { -it / 2 } + fadeOut())
                },
                label = "answerRange",
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (sub != null) {
            Text(
                text = sub,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RibbonCard(
    content: TodayContent.Data,
    selectedIdx: Int,
    onSelect: (Int) -> Unit,
    onEvent: (TodayEvent) -> Unit,
) {
    val slice = content.windowsResult.slice
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AirShape.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            Text(
                text = stringResource(R.string.ribbon_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DayRibbon(
                values = slice.map { it.valueFor(content.metric) },
                hourLabels = slice.map { AirFormat.time(it.time) },
                limit = content.limit,
                unitLabel = AirFormat.unitLabel(content.metric),
                selectedIndex = selectedIdx,
                onSelect = onSelect,
                onLimitChange = { onEvent(TodayEvent.LimitChanged(it)) },
                whoLimit = if (content.metric == Metric.PM25) WHO_PM25_LIMIT else null,
            )
        }
    }
}

@Composable
private fun CompareRow(onOpenCompare: () -> Unit) {
    Surface(
        onClick = onOpenCompare,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.action_compare),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconBubble(icon = Icons.AutoMirrored.Outlined.ArrowForward)
        }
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

private const val HOURS_IN_DAY = 24
