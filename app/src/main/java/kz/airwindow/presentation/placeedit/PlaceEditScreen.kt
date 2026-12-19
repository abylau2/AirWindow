package kz.airwindow.presentation.placeedit

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.AlmatyPresets
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.PermissionRationaleDialog
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing

@Composable
fun PlaceEditRoute(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: PlaceEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedDone) {
        if (state.savedDone) onSaved()
    }
    LaunchedEffect(state.discardConfirmed) {
        if (state.discardConfirmed) onBack()
    }

    PlaceEditScreen(state = state, onEvent = viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaceEditScreen(
    state: PlaceEditUiState,
    onEvent: (PlaceEditEvent) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onEvent(PlaceEditEvent.LocationPermissionResult(granted))
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    // Rule 2: Intercept system back if unsaved changes exist
    BackHandler(enabled = state.isDirty) {
        onEvent(PlaceEditEvent.RequestBack)
    }

    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(PlaceEditEvent.SnackbarShown)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            if (state.isEditing) R.string.edit_title_edit
                            else R.string.edit_title_add,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onEvent(PlaceEditEvent.RequestBack) },
                        modifier = Modifier.size(Sizes.touchTarget),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            OutlinedTextField(
                value = state.form.name,
                onValueChange = { onEvent(PlaceEditEvent.NameChanged(it)) },
                label = { Text(stringResource(R.string.edit_field_name)) },
                placeholder = { Text(stringResource(R.string.edit_field_name_hint)) },
                singleLine = true,
                isError = state.nameError != null,
                supportingText = state.nameError?.let { err -> { Text(err.asString()) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.edit_presets_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                AlmatyPresets.all.forEach { preset ->
                    FilterChip(
                        selected = state.form.district == preset.name,
                        onClick = { onEvent(PlaceEditEvent.SelectPreset(preset)) },
                        label = {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        modifier = Modifier.heightIn(min = Sizes.touchTarget),
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    onEvent(PlaceEditEvent.RequestLocation(hasLocationPermission()))
                },
                enabled = !state.isLocating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (state.isLocating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(R.string.edit_my_location))
            }

            if (state.locationDeniedNotice) {
                Text(
                    text = stringResource(R.string.edit_location_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                OutlinedTextField(
                    value = state.form.lat,
                    onValueChange = { onEvent(PlaceEditEvent.LatChanged(it)) },
                    label = { Text(stringResource(R.string.edit_field_lat)) },
                    singleLine = true,
                    isError = state.latError != null,
                    supportingText = state.latError?.let { err -> { Text(err.asString()) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.form.lon,
                    onValueChange = { onEvent(PlaceEditEvent.LonChanged(it)) },
                    label = { Text(stringResource(R.string.edit_field_lon)) },
                    singleLine = true,
                    isError = state.lonError != null,
                    supportingText = state.lonError?.let { err -> { Text(err.asString()) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(Spacing.s))

            Button(
                onClick = { onEvent(PlaceEditEvent.Save) },
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_discard_title),
            text = stringResource(R.string.dialog_discard_text),
            confirmLabel = stringResource(R.string.dialog_discard_confirm),
            dismissLabel = stringResource(R.string.dialog_discard_dismiss),
            onConfirm = { onEvent(PlaceEditEvent.ConfirmDiscard) },
            onDismiss = { onEvent(PlaceEditEvent.DismissDiscard) },
            destructive = true,
        )
    }

    if (state.showLocationRationale) {
        PermissionRationaleDialog(
            title = stringResource(R.string.edit_location_rationale_title),
            text = stringResource(R.string.edit_location_rationale_text),
            allowLabel = stringResource(R.string.action_allow),
            dismissLabel = stringResource(R.string.action_not_now),
            onAllow = {
                onEvent(PlaceEditEvent.ConfirmLocationRationale)
                locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            onDismiss = { onEvent(PlaceEditEvent.DismissLocationRationale) },
        )
    }
}
