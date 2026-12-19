package kz.airwindow.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.Metric
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.presentation.components.AirFormat
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.scene.IconBubble
import kz.airwindow.presentation.theme.AirShape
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
                .padding(start = Spacing.m, end = Spacing.m, top = Spacing.s, bottom = Sizes.floatingBarClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            SettingsSection(title = stringResource(R.string.settings_section_air)) {
                SettingsRow(icon = Icons.Outlined.Air, title = stringResource(R.string.settings_row_metric)) {
                    val metrics = listOf(
                        Metric.PM25 to R.string.metric_pm25,
                        Metric.US_AQI to R.string.metric_us_aqi,
                    )
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        metrics.forEachIndexed { index, (metric, labelRes) ->
                            SegmentedButton(
                                selected = settings.metric == metric,
                                onClick = { onEvent(SettingsEvent.SelectMetric(isPm25 = metric == Metric.PM25)) },
                                shape = SegmentedButtonDefaults.itemShape(index, metrics.size),
                                modifier = Modifier.heightIn(min = Sizes.touchTarget),
                            ) {
                                Text(stringResource(labelRes), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(
                        R.string.settings_limit_pm25,
                        AirFormat.metricValueInt(settings.limitPm25),
                    ),
                ) {
                    Slider(
                        value = settings.limitPm25.toFloat().coerceIn(5f, 100f),
                        onValueChange = {
                            onEvent(SettingsEvent.LimitPm25Changed(kotlin.math.round(it).toDouble()))
                        },
                        valueRange = 5f..100f,
                    )
                }
                RowDivider()
                SettingsRow(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.settings_limit_aqi, settings.limitUsAqi),
                ) {
                    Slider(
                        value = settings.limitUsAqi.toFloat().coerceIn(20f, 200f),
                        onValueChange = {
                            val snapped = (kotlin.math.round(it / 5f) * 5f).toInt()
                            onEvent(SettingsEvent.LimitUsAqiChanged(snapped))
                        },
                        valueRange = 20f..200f,
                    )
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                SettingsRow(icon = Icons.Outlined.Palette, title = stringResource(R.string.settings_section_appearance)) {
                    val themes = listOf(
                        ThemeMode.SYSTEM to R.string.settings_theme_system,
                        ThemeMode.LIGHT to R.string.settings_theme_light,
                        ThemeMode.DARK to R.string.settings_theme_dark,
                    )
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        themes.forEachIndexed { index, (mode, labelRes) ->
                            SegmentedButton(
                                selected = settings.theme == mode,
                                onClick = { onEvent(SettingsEvent.SelectTheme(mode.name)) },
                                shape = SegmentedButtonDefaults.itemShape(index, themes.size),
                                modifier = Modifier.heightIn(min = Sizes.touchTarget),
                            ) {
                                Text(stringResource(labelRes), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            SettingsSection(title = stringResource(R.string.settings_section_quiet)) {
                QuietHourRow(
                    icon = Icons.Outlined.Bedtime,
                    label = stringResource(R.string.settings_quiet_from, settings.quietFrom.format(timeFmt)),
                    onMinus = { onEvent(SettingsEvent.ShiftQuietFrom(-1)) },
                    onPlus = { onEvent(SettingsEvent.ShiftQuietFrom(1)) },
                )
                RowDivider()
                QuietHourRow(
                    icon = Icons.Outlined.WbSunny,
                    label = stringResource(R.string.settings_quiet_to, settings.quietTo.format(timeFmt)),
                    onMinus = { onEvent(SettingsEvent.ShiftQuietTo(-1)) },
                    onPlus = { onEvent(SettingsEvent.ShiftQuietTo(1)) },
                )
            }

            SettingsSection(title = stringResource(R.string.settings_section_account)) {
                if (!state.userEmail.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget)
                            .padding(Spacing.m),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(
                            icon = Icons.Outlined.Person,
                            rounded = true,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.width(Spacing.sm))
                        Text(
                            text = stringResource(R.string.settings_account_signed_in, state.userEmail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RowDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget)
                        .clickable { onEvent(SettingsEvent.AskSignOut) }
                        .padding(Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBubble(
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        rounded = true,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Text(
                        text = stringResource(R.string.settings_sign_out),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.settings_footer_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_footer_font),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = Spacing.xs),
        )
        Surface(
            shape = AirShape.card,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = Spacing.m),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    control: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(
                icon = icon,
                rounded = true,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        control()
    }
}

@Composable
private fun QuietHourRow(
    icon: ImageVector,
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.m, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(
            icon = icon,
            rounded = true,
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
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
