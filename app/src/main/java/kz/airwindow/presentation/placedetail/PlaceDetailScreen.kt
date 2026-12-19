package kz.airwindow.presentation.placedetail

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.HourPoint
import kz.airwindow.domain.model.Metric
import kz.airwindow.presentation.components.ActivityGuidanceGrid
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.AirSpectrumBar
import kz.airwindow.presentation.components.DayOutlookCard
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.PermissionRationaleDialog
import kz.airwindow.presentation.components.scene.DayRibbon
import kz.airwindow.presentation.components.scene.IconBubble
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.TimelineHour
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.components.scene.airWordRes
import kz.airwindow.presentation.components.scene.ambientColor
import kz.airwindow.presentation.components.scene.hourTimelineItems
import kz.airwindow.presentation.components.scene.pm25FromAqi
import kz.airwindow.presentation.components.scene.sceneSeedOf
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import java.util.Locale

private const val WHO_PM25_LIMIT = 15.0
private const val PARALLAX = 0.45f
private const val RIBBON_HOURS = 24
private val ScrimHeight = 112.dp
private val TopBarHeight = 64.dp

@Composable
fun PlaceDetailRoute(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onShowOnToday: () -> Unit,
    viewModel: PlaceDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.deletedDone) {
        if (state.deletedDone) onBack()
    }
    LaunchedEffect(state.shownOnToday) {
        if (state.shownOnToday) {
            viewModel.onEvent(PlaceDetailEvent.NavigatedToToday)
            onShowOnToday()
        }
    }

    PlaceDetailScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onEdit = onEdit,
    )
}

private fun HourPoint.hourFloat(): Float = time.hour + time.minute / 60f

private fun HourPoint.pm25Value(): Double? = pm25 ?: pm25FromAqi(usAqi)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    state: PlaceDetailUiState,
    onEvent: (PlaceDetailEvent) -> Unit,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    var hourlyExpanded by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onEvent(PlaceDetailEvent.NotificationPermissionResult(granted))
    }

    fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
    }

    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(PlaceDetailEvent.SnackbarShown)
        }
    }

    val data = state.content as? PlaceDetailContent.Data
    val slice = data?.windowsResult?.slice.orEmpty()
    val selectedIndex = selected.coerceIn(0, (slice.size - 1).coerceAtLeast(0))
    val selectedHour = slice.getOrNull(selectedIndex)
    val scheme = MaterialTheme.colorScheme
    val tint = if (data != null && selectedHour != null) {
        lerp(scheme.background, ambientColor(selectedHour.hourFloat(), selectedHour.pm25Value()), 0.12f)
    } else {
        scheme.background
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > Sizes.twoColumnBreakpoint
        val density = LocalDensity.current
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val heroPx = with(density) { (Sizes.heroShortHeight + statusTop).toPx() }
        val barPx = with(density) { TopBarHeight.toPx() * 2 }
        val pastHero by remember(wide, heroPx, barPx) {
            derivedStateOf {
                !wide && (
                    listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > heroPx - barPx
                    )
            }
        }
        val onHero = data != null && !pastHero
        val barContent by animateColorAsState(
            targetValue = if (onHero) Color.White else scheme.onSurface,
            label = "barContent",
        )
        val barContainer by animateColorAsState(
            targetValue = if (data == null || pastHero) tint else Color.Transparent,
            label = "barContainer",
        )

        Scaffold(
            containerColor = tint,
            topBar = {
                var menuOpen by remember { mutableStateOf(false) }
                Box(if (wide) Modifier.fillMaxWidth(0.5f) else Modifier.fillMaxWidth()) {
                    if (onHero) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(ScrimHeight)
                                .background(
                                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent)),
                                ),
                        )
                    }
                    TopAppBar(
                        title = {
                            Text(
                                text = data?.place?.name ?: stringResource(R.string.detail_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack, modifier = Modifier.size(Sizes.touchTarget)) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }
                        },
                        actions = {
                            if (data != null) {
                                IconButton(
                                    onClick = { onEdit(data.place.id) },
                                    modifier = Modifier.size(Sizes.touchTarget),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.action_edit),
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuOpen = true },
                                        modifier = Modifier.size(Sizes.touchTarget),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.MoreVert,
                                            contentDescription = stringResource(R.string.pd_more_cd),
                                        )
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(R.string.action_delete),
                                                    color = scheme.error,
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                onEvent(PlaceDetailEvent.AskDelete)
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = barContainer,
                            scrolledContainerColor = barContainer,
                            titleContentColor = barContent,
                            navigationIconContentColor = barContent,
                            actionIconContentColor = barContent,
                        ),
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHost) },
        ) { padding ->
            when (val content = state.content) {
                PlaceDetailContent.Loading -> LoadingState(Modifier.padding(padding))
                PlaceDetailContent.Deleted -> EmptyState(
                    icon = Icons.Outlined.LocationOff,
                    title = stringResource(R.string.detail_deleted_title),
                    text = stringResource(R.string.detail_deleted_text),
                    actionLabel = stringResource(R.string.action_back_to_list),
                    onAction = onBack,
                    modifier = Modifier.padding(padding),
                )
                is PlaceDetailContent.Error -> ErrorState(
                    message = content.message,
                    retryLabel = stringResource(R.string.action_retry),
                    onRetry = { onEvent(PlaceDetailEvent.Retry) },
                    modifier = Modifier.padding(padding),
                )
                is PlaceDetailContent.Data -> {
                    val bottom = padding.calculateBottomPadding()
                    val list: LazyListScope.() -> Unit = {
                        detailItems(
                            data = content,
                            state = state,
                            selectedIndex = selectedIndex,
                            selectedHour = selectedHour,
                            tint = tint,
                            hourlyExpanded = hourlyExpanded,
                            showSheet = !wide,
                            onSelect = { selected = it },
                            onToggleHourly = { hourlyExpanded = !hourlyExpanded },
                            onNotifyChange = { checked ->
                                onEvent(
                                    PlaceDetailEvent.ToggleNotify(
                                        requested = checked,
                                        hasSystemPermission = hasNotificationPermission(),
                                    ),
                                )
                            },
                            onOpenSettings = ::openNotificationSettings,
                            onShowOnToday = { onEvent(PlaceDetailEvent.ShowOnToday) },
                        )
                    }
                    if (wide) {
                        Row(Modifier.fillMaxSize()) {
                            HeroScene(
                                data = content,
                                hour = selectedHour,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(
                                    top = statusTop + TopBarHeight,
                                    bottom = bottom + Spacing.l,
                                ),
                                verticalArrangement = Arrangement.spacedBy(Spacing.s),
                            ) {
                                item(key = "stat") {
                                    StatBlock(
                                        data = content,
                                        hour = selectedHour,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = Spacing.m),
                                    )
                                }
                                list()
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tint),
                            contentPadding = PaddingValues(bottom = bottom + Spacing.l),
                        ) {
                            item(key = "hero") {
                                val overlapPx = with(density) { Sizes.sheetOverlap.roundToPx() }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .layout { measurable, constraints ->
                                            val p = measurable.measure(constraints)
                                            layout(p.width, p.height - overlapPx) { p.place(0, 0) }
                                        }
                                        .clipToBounds(),
                                ) {
                                    HeroScene(
                                        data = content,
                                        hour = selectedHour,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(Sizes.heroShortHeight + statusTop)
                                            .parallax(listState),
                                    )
                                }
                            }
                            list()
                        }
                    }
                }
            }
        }
    }

    if (state.showDeleteDialog && data != null) {
        ConfirmDialog(
            title = stringResource(R.string.pd_delete_title, data.place.name),
            text = stringResource(R.string.pd_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.pd_keep),
            onConfirm = { onEvent(PlaceDetailEvent.ConfirmDelete) },
            onDismiss = { onEvent(PlaceDetailEvent.DismissDelete) },
            destructive = true,
            media = {
                val first = data.windowsResult.slice.firstOrNull()
                WindowScene(
                    hour = first?.hourFloat() ?: 12f,
                    pm25 = first?.pm25Value(),
                    isOpen = false,
                    seed = sceneSeedOf(data.place.id, data.place.name, data.place.district),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    frame = SceneFrame.Framed,
                    blinds = true,
                )
            },
        )
    }

    if (state.showNotificationRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.detail_rationale_title),
            text = stringResource(R.string.detail_rationale_text),
            allowLabel = stringResource(R.string.action_allow),
            dismissLabel = stringResource(R.string.action_not_now),
            onAllow = {
                onEvent(PlaceDetailEvent.ConfirmRationaleLaunch)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onEvent(PlaceDetailEvent.NotificationPermissionResult(true))
                }
            },
            onDismiss = { onEvent(PlaceDetailEvent.DismissRationale) },
        )
    }
}

private fun Modifier.parallax(listState: LazyListState): Modifier = graphicsLayer {
    translationY = if (listState.firstVisibleItemIndex == 0) {
        listState.firstVisibleItemScrollOffset * PARALLAX
    } else {
        0f
    }
}

@Composable
private fun HeroScene(
    data: PlaceDetailContent.Data,
    hour: HourPoint?,
    modifier: Modifier = Modifier,
) {
    val value = hour?.valueFor(data.metric)
    val isOpen = value != null && value <= data.limit
    val word = value?.let { stringResource(airWordRes(it, data.metric)) }.orEmpty()
    val valueText = value?.let { "${AirFormat.metricValue(it, data.metric)} ${AirFormat.unitLabel(data.metric)}" }
        ?: stringResource(R.string.today_dash)
    val cd = stringResource(R.string.scene_cd, data.place.name, word, valueText)
    WindowScene(
        hour = hour?.hourFloat() ?: 12f,
        pm25 = hour?.pm25Value(),
        isOpen = isOpen,
        seed = sceneSeedOf(data.place.id, data.place.name, data.place.district),
        modifier = modifier,
        frame = SceneFrame.Glass,
        contentDescription = cd,
    )
}

@Composable
private fun StatBlock(
    data: PlaceDetailContent.Data,
    hour: HourPoint?,
    modifier: Modifier = Modifier,
) {
    val metric = data.metric
    val value = hour?.valueFor(metric)
    val word = value?.let { stringResource(airWordRes(it, metric)) }.orEmpty()
    val pm = hour?.pm25Value()
    val aqi = hour?.usAqi
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value?.let { AirFormat.metricValue(it, metric) } ?: stringResource(R.string.today_dash),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Light),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(Spacing.s))
            Text(
                text = stringResource(
                    R.string.pd_stat_caption,
                    AirFormat.unitLabel(metric),
                    word,
                    hour?.let { AirFormat.time(it.time) }.orEmpty(),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.s),
            )
        }
        if (pm != null) {
            val ratio = pm / WHO_PM25_LIMIT
            val ratioText = String.format(Locale("ru"), "%.1f", ratio)
            val line = when {
                ratio > 1.0 && aqi != null -> stringResource(R.string.pd_who_above, ratioText, aqi)
                ratio > 1.0 -> stringResource(R.string.pd_who_above_no_aqi, ratioText)
                aqi != null -> stringResource(R.string.pd_who_within, aqi)
                else -> stringResource(R.string.pd_who_within_no_aqi)
            }
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = stringResource(
                R.string.pd_place_meta,
                data.place.district ?: stringResource(R.string.detail_district_custom),
                stringResource(R.string.places_coords, data.place.lat, data.place.lon),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun LazyListScope.detailItems(
    data: PlaceDetailContent.Data,
    state: PlaceDetailUiState,
    selectedIndex: Int,
    selectedHour: HourPoint?,
    tint: Color,
    hourlyExpanded: Boolean,
    showSheet: Boolean,
    onSelect: (Int) -> Unit,
    onToggleHourly: () -> Unit,
    onNotifyChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onShowOnToday: () -> Unit,
) {
    val slice = data.windowsResult.slice
    if (showSheet) {
        item(key = "sheet") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(tint, AirShape.sheet)
                    .padding(horizontal = Spacing.m)
                    .padding(top = Spacing.sm, bottom = Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)),
                )
                StatBlock(data = data, hour = selectedHour, modifier = Modifier.fillMaxWidth())
                AirSpectrumBar(scale = data.guidance.scale)
            }
        }
    }
    if (data.dayOutlooks.isNotEmpty()) {
        item(key = "outlook") {
            DayOutlookCard(
                outlooks = data.dayOutlooks,
                metric = data.metric,
                limit = data.limit,
                today = data.today,
                modifier = Modifier
                    .padding(horizontal = Spacing.m)
                    .padding(top = if (showSheet) 0.dp else Spacing.xs),
            )
        }
    }
    item(key = "ribbon") {
        val ribbon = slice.take(RIBBON_HOURS)
        Surface(
            shape = AirShape.card,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.m)
                .padding(top = Spacing.s),
        ) {
            DayRibbon(
                values = ribbon.map { it.valueFor(data.metric) },
                hourLabels = ribbon.map { AirFormat.time(it.time) },
                limit = data.limit,
                unitLabel = AirFormat.unitLabel(data.metric),
                selectedIndex = selectedIndex.coerceIn(0, (ribbon.size - 1).coerceAtLeast(0)),
                onSelect = onSelect,
                modifier = Modifier.padding(Spacing.sm),
                onLimitChange = null,
                whoLimit = if (data.metric == Metric.PM25) WHO_PM25_LIMIT else null,
            )
        }
    }
    if (data.guidance.activities.isNotEmpty()) {
        item(key = "guidance") {
            ActivityGuidanceGrid(
                activities = data.guidance.activities,
                modifier = Modifier
                    .padding(horizontal = Spacing.m)
                    .padding(top = Spacing.s),
            )
        }
    }
    item(key = "notify") {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.m)
                .padding(top = Spacing.s),
        ) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.pd_notify_row)) },
                trailingContent = {
                    Switch(checked = data.place.notify, onCheckedChange = onNotifyChange)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .heightIn(min = Sizes.touchTarget)
                    .clip(AirShape.card)
                    .clickable(role = Role.Switch) { onNotifyChange(!data.place.notify) },
            )
            AnimatedVisibility(visible = state.notificationDeniedNotice) {
                Column(modifier = Modifier.padding(horizontal = Spacing.m)) {
                    Text(
                        text = stringResource(R.string.detail_notify_denied),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.heightIn(min = Sizes.touchTarget),
                    ) {
                        Text(stringResource(R.string.action_open_settings))
                    }
                }
            }
        }
    }
    item(key = "today-link") {
        Surface(
            onClick = onShowOnToday,
            shape = AirShape.card,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.m)
                .padding(top = Spacing.s)
                .heightIn(min = Sizes.touchTarget),
        ) {
            Row(
                modifier = Modifier.padding(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBubble(icon = Icons.Outlined.Window)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    text = stringResource(R.string.action_show_on_today),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    item(key = "hours-header") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.touchTarget)
                .clickable(onClick = onToggleHourly)
                .padding(horizontal = Spacing.m, vertical = Spacing.s)
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.pd_hours_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Icon(
                imageVector = if (hourlyExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = stringResource(
                    if (hourlyExpanded) R.string.action_hide_details else R.string.action_more_details,
                ),
            )
        }
    }
    if (hourlyExpanded) {
        hourTimelineItems(
            hours = slice.map { TimelineHour(it.time, it.valueFor(data.metric)) },
            limit = data.limit,
            wordFor = { airWordRes(it, data.metric) },
        )
    }
}
