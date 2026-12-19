package kz.airwindow.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsRoute(
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.signedOutDone) {
        if (state.signedOutDone) onSignedOut()
    }
    SettingsScreen(state = state, onEvent = viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
) {
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    val settings = state.settings

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            // Air quality criteria section
            SettingsSection(title = stringResource(R.string.settings_section_air)) {
                Text(
                    text = stringResource(R.string.settings_metric_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    FilterChip(
                        selected = settings.metric == Metric.PM25,
                        onClick = { onEvent(SettingsEvent.SelectMetric(isPm25 = true)) },
                        label = { Text(stringResource(R.string.metric_pm25)) },
                        modifier = Modifier.heightIn(min = Sizes.touchTarget),
                    )
                    FilterChip(
                        selected = settings.metric == Metric.US_AQI,
                        onClick = { onEvent(SettingsEvent.SelectMetric(isPm25 = false)) },
                        label = { Text(stringResource(R.string.metric_us_aqi)) },
                        modifier = Modifier.heightIn(min = Sizes.touchTarget),
                    )
                }

                Spacer(Modifier.height(Spacing.s))
                Text(
                    text = stringResource(
                        R.string.settings_limit_pm25,
                        AirFormat.metricValueInt(settings.limitPm25),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = settings.limitPm25.toFloat().coerceIn(5f, 100f),
                    onValueChange = { onEvent(SettingsEvent.LimitPm25Changed(kotlin.math.round(it).toDouble())) },
                    valueRange = 5f..100f,
                )

                Text(
                    text = stringResource(R.string.settings_limit_aqi, settings.limitUsAqi),
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = settings.limitUsAqi.toFloat().coerceIn(20f, 200f),
                    onValueChange = {
                        val snapped = (kotlin.math.round(it / 5f) * 5f).toInt()
                        onEvent(SettingsEvent.LimitUsAqiChanged(snapped))
                    },
                    valueRange = 20f..200f,
                )
            }

            // Appearance section (DataStore theme)
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    listOf(
                        ThemeMode.SYSTEM to R.string.settings_theme_system,
                        ThemeMode.LIGHT to R.string.settings_theme_light,
                        ThemeMode.DARK to R.string.settings_theme_dark,
                    ).forEach { (mode, labelRes) ->
                        FilterChip(
                            selected = settings.theme == mode,
                            onClick = { onEvent(SettingsEvent.SelectTheme(mode.name)) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.heightIn(min = Sizes.touchTarget),
                        )
                    }
                }
            }

            // Quiet hours section
            SettingsSection(title = stringResource(R.string.settings_section_quiet)) {
                QuietHourRow(
                    label = stringResource(R.string.settings_quiet_from, settings.quietFrom.format(timeFmt)),
                    onMinus = { onEvent(SettingsEvent.ShiftQuietFrom(-1)) },
                    onPlus = { onEvent(SettingsEvent.ShiftQuietFrom(1)) },
                )
                QuietHourRow(
                    label = stringResource(R.string.settings_quiet_to, settings.quietTo.format(timeFmt)),
                    onMinus = { onEvent(SettingsEvent.ShiftQuietTo(-1)) },
                    onPlus = { onEvent(SettingsEvent.ShiftQuietTo(1)) },
                )
            }

            // Account section — Rule 2: Sign out asks for confirmation
            SettingsSection(title = stringResource(R.string.settings_section_account)) {
                if (!state.userEmail.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.settings_account_signed_in, state.userEmail),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { onEvent(SettingsEvent.AskSignOut) },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Sizes.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(stringResource(R.string.settings_sign_out))
                }
            }

            Text(
                text = stringResource(R.string.settings_data_source),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xs),
            )
        }
    }

    if (state.showSignOutDialog) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_sign_out_title),
            text = stringResource(R.string.dialog_sign_out_text),
            confirmLabel = stringResource(R.string.dialog_sign_out_confirm),
            dismissLabel = stringResource(R.string.dialog_sign_out_dismiss),
            onConfirm = { onEvent(SettingsEvent.ConfirmSignOut) },
            onDismiss = { onEvent(SettingsEvent.DismissSignOut) },
            destructive = true,
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun QuietHourRow(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onMinus,
                modifier = Modifier.size(Sizes.touchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = stringResource(R.string.settings_quiet_decrease),
                )
            }
            IconButton(
                onClick = onPlus,
                modifier = Modifier.size(Sizes.touchTarget),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.settings_quiet_increase),
                )
            }
        }
    }
}
