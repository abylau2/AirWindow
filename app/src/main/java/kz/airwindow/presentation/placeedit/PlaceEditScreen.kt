package kz.airwindow.presentation.placeedit

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import kz.airwindow.presentation.components.scene.MapPickerDialog
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.domain.model.AlmatyPresets
import kz.airwindow.domain.model.DistrictPreset
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.PermissionRationaleDialog
import kz.airwindow.presentation.components.scene.AirTextField
import kz.airwindow.presentation.components.scene.GlassPill
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.components.scene.sceneSeedOf
import kz.airwindow.presentation.theme.AirShape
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

@OptIn(ExperimentalMaterial3Api::class)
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
                title = {},
                navigationIcon = {
                    IconButton(
                        onClick = { onEvent(PlaceEditEvent.RequestBack) },
                        modifier = Modifier
                            .padding(start = Spacing.xs)
                            .size(Sizes.touchTarget)
                            .background(Color.Black.copy(alpha = 0.22f), CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.placeedit_v3_close),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    SavePill(
                        enabled = state.canSave,
                        saving = state.isSaving,
                        onClick = { onEvent(PlaceEditEvent.Save) },
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > Sizes.twoColumnBreakpoint
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    Hero(
                        state = state,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(top = padding.calculateTopPadding()),
                    ) {
                        FormContent(
                            state = state,
                            onEvent = onEvent,
                            onDetect = {
                                onEvent(PlaceEditEvent.RequestLocation(hasLocationPermission(context)))
                            },
                        )
                    }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Hero(
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Sizes.heroShortHeight),
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = AirShape.sheet,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pullUp(Sizes.sheetOverlap),
                    ) {
                        FormContent(
                            state = state,
                            onEvent = onEvent,
                            onDetect = {
                                onEvent(PlaceEditEvent.RequestLocation(hasLocationPermission(context)))
                            },
                        )
                    }
                }
            }
        }
    }

    if (state.showDiscardDialog) {
        ConfirmDialog(
            title = stringResource(R.string.placeedit_v3_discard_title),
            text = stringResource(R.string.placeedit_v3_discard_text),
            confirmLabel = stringResource(R.string.placeedit_v3_discard_confirm),
            dismissLabel = stringResource(R.string.placeedit_v3_discard_dismiss),
            onConfirm = { onEvent(PlaceEditEvent.ConfirmDiscard) },
            onDismiss = { onEvent(PlaceEditEvent.DismissDiscard) },
            destructive = false,
        )
    }

    if (state.showMap) {
        MapPickerDialog(
            initialLat = state.form.lat.trim().replace(',', '.').toDoubleOrNull(),
            initialLon = state.form.lon.trim().replace(',', '.').toDoubleOrNull(),
            onPick = { lat, lon -> onEvent(PlaceEditEvent.MapPicked(lat, lon)) },
            onDismiss = { onEvent(PlaceEditEvent.CloseMap) },
            savedPins = state.savedPins,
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
            preview = false,
        )
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

/** Сдвигает блок вверх на [overlap], не оставляя пустоты внизу прокрутки. */
private fun Modifier.pullUp(overlap: Dp): Modifier = layout { measurable, constraints ->
    val px = overlap.roundToPx()
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) {
        placeable.place(0, -px)
    }
}

@Composable
private fun SavePill(enabled: Boolean, saving: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = AirShape.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = Color.White.copy(alpha = 0.28f),
            disabledContentColor = Color.White.copy(alpha = 0.7f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .padding(end = Spacing.sm)
            .height(40.dp),
    ) {
        if (saving) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Text(
                text = stringResource(R.string.placeedit_v3_save),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun Hero(state: PlaceEditUiState, modifier: Modifier = Modifier) {
    val form = state.form
    val seedKey = form.district?.takeIf { it.isNotBlank() } ?: "${form.lat}|${form.lon}"
    Box(modifier) {
        WindowScene(
            hour = state.hour,
            pm25 = null,
            isOpen = false,
            seed = sceneSeedOf(seedKey, form.name, form.district),
            frame = SceneFrame.Glass,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(heroScrim()))
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = Spacing.l, end = Spacing.l, bottom = Sizes.sheetOverlap + Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = stringResource(
                    if (state.isEditing) R.string.placeedit_v3_label_edit else R.string.placeedit_v3_label_new,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.75f),
            )
            val named = form.name.isNotBlank()
            Text(
                text = if (named) form.name else stringResource(R.string.placeedit_v3_no_name),
                style = MaterialTheme.typography.displaySmall,
                color = Color.White.copy(alpha = if (named) 1f else 0.45f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (form.lat.isNotBlank() && form.lon.isNotBlank()) {
                val coords = stringResource(R.string.placeedit_v3_coords_pill, form.lat, form.lon)
                GlassPill(
                    text = form.district?.let { stringResource(R.string.placeedit_v3_district_pill, it, coords) }
                        ?: coords,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        }
    }
}

private fun heroScrim(): Brush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.25f),
    0.4f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.45f),
)

@Composable
private fun FormContent(
    state: PlaceEditUiState,
    onEvent: (PlaceEditEvent) -> Unit,
    onDetect: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l, vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Text(
            text = stringResource(R.string.placeedit_v3_where),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        PresetCarousel(
            selected = state.form.district,
            hour = state.hour,
            onSelect = { onEvent(PlaceEditEvent.SelectPreset(it)) },
        )

        AirTextField(
            value = state.form.name,
            onValueChange = { onEvent(PlaceEditEvent.NameChanged(it)) },
            label = stringResource(R.string.edit_field_name),
            error = state.nameError?.asString(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.placeedit_v3_coords_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            FilledTonalButton(
                onClick = { onEvent(PlaceEditEvent.OpenMap) },
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(Sizes.touchTarget),
            ) {
                Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.placeedit_on_map), maxLines = 1, softWrap = false)
            }
            FilledTonalButton(
                onClick = onDetect,
                enabled = !state.isLocating,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(Sizes.touchTarget),
            ) {
                if (state.isLocating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.placeedit_v3_detect), maxLines = 1, softWrap = false)
            }
        }

        AirTextField(
            value = state.linkText,
            onValueChange = { onEvent(PlaceEditEvent.LinkChanged(it)) },
            label = stringResource(R.string.placeedit_link_label),
            error = state.linkError?.asString(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onEvent(PlaceEditEvent.ApplyLink) }),
            leadingIcon = {
                Icon(Icons.Outlined.Link, contentDescription = null)
            },
            trailingIcon = {
                if (state.isResolvingLink) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (state.linkText.isNotBlank()) {
                    IconButton(
                        onClick = { onEvent(PlaceEditEvent.ApplyLink) },
                        modifier = Modifier.size(Sizes.touchTarget),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = stringResource(R.string.placeedit_link_apply_cd),
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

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
            AirTextField(
                value = state.form.lat,
                onValueChange = { onEvent(PlaceEditEvent.LatChanged(it)) },
                label = stringResource(R.string.edit_field_lat),
                error = state.latError?.asString(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.weight(1f),
            )
            AirTextField(
                value = state.form.lon,
                onValueChange = { onEvent(PlaceEditEvent.LonChanged(it)) },
                label = stringResource(R.string.edit_field_lon),
                error = state.lonError?.asString(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(
            Modifier
                .navigationBarsPadding()
                .imePadding()
                .height(Spacing.l),
        )
    }
}

@Composable
private fun PresetCarousel(
    selected: String?,
    hour: Float,
    onSelect: (DistrictPreset) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(vertical = Spacing.xs),
    ) {
        items(items = AlmatyPresets.all, key = { it.name }) { preset ->
            PresetCard(
                preset = preset,
                selected = preset.name == selected,
                hour = hour,
                onClick = { onSelect(preset) },
            )
        }
    }
}

@Composable
private fun PresetCard(
    preset: DistrictPreset,
    selected: Boolean,
    hour: Float,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "presetScale",
    )
    val outline = if (selected) {
        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(0.dp, Color.Transparent)
    }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .size(width = 104.dp, height = 116.dp)
            .scale(scale)
            .clip(shape)
            .border(outline, shape)
            .semantics {
                contentDescription = preset.name
                this.selected = selected
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        WindowScene(
            hour = hour,
            pm25 = null,
            isOpen = false,
            seed = sceneSeedOf(preset.name),
            frame = SceneFrame.Framed,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))),
                )
                .padding(horizontal = Spacing.s, vertical = Spacing.s),
        ) {
            Text(
                text = preset.name,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
