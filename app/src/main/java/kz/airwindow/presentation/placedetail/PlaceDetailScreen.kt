package kz.airwindow.presentation.placedetail

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.PermissionRationaleDialog
import kz.airwindow.presentation.components.WindowStrip
import kz.airwindow.presentation.theme.AirTheme
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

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
    var hourlyExpanded by rememberSaveable { mutableStateOf(false) }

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
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = data?.place?.name ?: stringResource(R.string.detail_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(Sizes.touchTarget),
                    ) {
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
                        IconButton(
                            onClick = { onEvent(PlaceDetailEvent.AskDelete) },
                            modifier = Modifier.size(Sizes.touchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete_place_cd),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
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
                val unit = AirFormat.unitLabel(content.metric)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    // Metadata card
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.m),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            Text(
                                text = "${stringResource(R.string.detail_district_label)}: ${
                                    content.place.district ?: stringResource(R.string.detail_district_custom)
                                }",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${stringResource(R.string.detail_coords_label)}: ${
                                    stringResource(R.string.places_coords, content.place.lat, content.place.lon)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Notifications toggle + FN-12 fallback UI
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(Spacing.m)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.detail_notify_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(R.string.detail_notify_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(Spacing.s))
                                Switch(
                                    checked = content.place.notify,
                                    onCheckedChange = { checked ->
                                        onEvent(
                                            PlaceDetailEvent.ToggleNotify(
                                                requested = checked,
                                                hasSystemPermission = hasNotificationPermission(),
                                            ),
                                        )
                                    },
                                )
                            }
                            AnimatedVisibility(visible = state.notificationDeniedNotice) {
                                Column(modifier = Modifier.padding(top = Spacing.s)) {
                                    Text(
                                        text = stringResource(R.string.detail_notify_denied),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    TextButton(onClick = { openNotificationSettings() }) {
                                        Text(stringResource(R.string.action_open_settings))
                                    }
                                }
                            }
                        }
                    }

                    // Window strip
                    WindowStrip(
                        hours = content.windowsResult.slice,
                        windowsResult = content.windowsResult,
                        metric = content.metric,
                        limit = content.limit,
                        nowIndex = 0,
                        selectedIndex = null,
                        onHourTap = { _, _ -> },
                        height = Sizes.stripCompareHeight,
                    )

                    // Best windows list
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.m),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s),
                        ) {
                            Text(
                                text = stringResource(R.string.detail_windows_list_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (content.windowsResult.windows.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.detail_no_windows),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                content.windowsResult.windows.forEach { w ->
                                    Text(
                                        text = stringResource(
                                            R.string.today_window_detail,
                                            AirFormat.time(w.start),
                                            AirFormat.time(w.endExclusive),
                                            w.hours,
                                            AirFormat.metricValueInt(w.maxValue),
                                            unit,
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AirTheme.colors.open,
                                    )
                                }
                            }
                        }
                    }

                    // Expandable hourly breakdown (UI-9 AnimatedVisibility)
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { hourlyExpanded = !hourlyExpanded }
                                    .padding(Spacing.m),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        if (hourlyExpanded) R.string.action_hide_details
                                        else R.string.action_more_details,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Icon(
                                    imageVector = if (hourlyExpanded) {
                                        Icons.Outlined.ExpandLess
                                    } else {
                                        Icons.Outlined.ExpandMore
                                    },
                                    contentDescription = null,
                                )
                            }
                            AnimatedVisibility(visible = hourlyExpanded) {
                                Column(
                                    modifier = Modifier.padding(
                                        start = Spacing.m,
                                        end = Spacing.m,
                                        bottom = Spacing.m,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                                ) {
                                    content.windowsResult.slice.forEach { hour ->
                                        val value = hour.valueFor(content.metric)
                                        val statusLabel = when {
                                            value == null -> stringResource(R.string.detail_hour_missing)
                                            value <= content.limit -> stringResource(R.string.detail_hour_open)
                                            else -> stringResource(R.string.detail_hour_closed)
                                        }
                                        val statusColor = when {
                                            value == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                            value <= content.limit -> AirTheme.colors.open
                                            else -> AirTheme.colors.closed
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = AirFormat.time(hour.time),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            Text(
                                                text = value?.let {
                                                    "${AirFormat.metricValue(it, content.metric)} $unit"
                                                } ?: stringResource(R.string.today_dash),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = statusColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onEvent(PlaceDetailEvent.ShowOnToday) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Sizes.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Window,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(Spacing.s))
                        Text(stringResource(R.string.action_show_on_today))
                    }

                    OutlinedButton(
                        onClick = { onEdit(content.place.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Sizes.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.action_edit))
                    }
                }
            }
        }
    }

    if (state.showDeleteDialog && data != null) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_title, data.place.name),
            text = stringResource(R.string.dialog_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = { onEvent(PlaceDetailEvent.ConfirmDelete) },
            onDismiss = { onEvent(PlaceDetailEvent.DismissDelete) },
            destructive = true,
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
