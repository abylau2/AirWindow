package kz.airwindow.presentation.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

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
            // Human-first air sensitivity profiles
            SettingsSection(title = stringResource(R.string.settings_profile_title)) {
                val profiles = listOf(
                    Triple(15.0, 50, R.string.settings_profile_who_title to R.string.settings_profile_who_desc),
                    Triple(25.0, 75, R.string.settings_profile_comfort_title to R.string.settings_profile_comfort_desc),
                    Triple(35.0, 100, R.string.settings_profile_mild_title to R.string.settings_profile_mild_desc),
                )
                profiles.forEachIndexed { idx, (pmLimit, aqiLimit, labels) ->
                    val selected = if (settings.metric == Metric.PM25) {
                        kotlin.math.abs(settings.limitPm25 - pmLimit) < 1.0
                    } else {
                        kotlin.math.abs(settings.limitUsAqi - aqiLimit) <= 3
                    }
                    ProfileOptionRow(
                        title = stringResource(labels.first),
                        subtitle = stringResource(labels.second),
                        selected = selected,
                        onClick = {
                            onEvent(SettingsEvent.LimitPm25Changed(pmLimit))
                            onEvent(SettingsEvent.LimitUsAqiChanged(aqiLimit))
                        },
                    )
                    if (idx < profiles.lastIndex) RowDivider()
                }
                RowDivider()
                // Collapsible advanced numeric controls (only ONE active slider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget)
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBubble(
                        icon = Icons.Outlined.Tune,
                        rounded = true,
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.width(Spacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_advanced_toggle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_advanced_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = if (advancedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(visible = advancedExpanded) {
                    Column {
                        RowDivider()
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
                        if (settings.metric == Metric.PM25) {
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
                        } else {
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
                    }
                }
            }

            // 2x2 Theme Grid: System, Light, Dark, New Year
            SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                Column(
                    modifier = Modifier.padding(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        ThemeTile(
                            icon = Icons.Outlined.BrightnessAuto,
                            label = stringResource(R.string.settings_theme_system),
                            selected = settings.theme == ThemeMode.SYSTEM,
                            onClick = { onEvent(SettingsEvent.SelectTheme(ThemeMode.SYSTEM.name)) },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeTile(
                            icon = Icons.Outlined.LightMode,
                            label = stringResource(R.string.settings_theme_light),
                            selected = settings.theme == ThemeMode.LIGHT,
                            onClick = { onEvent(SettingsEvent.SelectTheme(ThemeMode.LIGHT.name)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        ThemeTile(
                            icon = Icons.Outlined.DarkMode,
                            label = stringResource(R.string.settings_theme_dark),
                            selected = settings.theme == ThemeMode.DARK,
                            onClick = { onEvent(SettingsEvent.SelectTheme(ThemeMode.DARK.name)) },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeTile(
                            icon = Icons.Outlined.AcUnit,
                            label = stringResource(R.string.settings_theme_new_year),
                            selected = settings.theme == ThemeMode.NEW_YEAR,
                            onClick = { onEvent(SettingsEvent.SelectTheme(ThemeMode.NEW_YEAR.name)) },
                            modifier = Modifier.weight(1f),
                        )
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
private fun ProfileOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.m, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(Spacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemeTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.primaryContainer else scheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) scheme.primary else scheme.outlineVariant,
        ),
        modifier = modifier.heightIn(min = 54.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
            )
        }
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
