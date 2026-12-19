package kz.airwindow.presentation.places

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.presentation.components.ConfirmDialog
import kz.airwindow.presentation.components.EmptyState
import kz.airwindow.presentation.components.ErrorState
import kz.airwindow.presentation.components.LoadingState
import kz.airwindow.presentation.components.PlaceRow
import kz.airwindow.presentation.theme.Spacing

@Composable
fun PlacesRoute(
    onOpenPlace: (String) -> Unit,
    onAddPlace: () -> Unit,
    viewModel: PlacesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlacesScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenPlace = onOpenPlace,
        onAddPlace = onAddPlace,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesScreen(
    state: PlacesUiState,
    onEvent: (PlacesEvent) -> Unit,
    onOpenPlace: (String) -> Unit,
    onAddPlace: () -> Unit,
) {
    val snackbarHost = remember { SnackbarHostState() }
    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHost.showSnackbar(text)
            onEvent(PlacesEvent.SnackbarShown)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.places_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddPlace) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.action_add_place),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        when (val content = state.content) {
            PlacesContent.Loading -> LoadingState(Modifier.padding(padding))
            PlacesContent.Empty -> EmptyState(
                icon = Icons.Outlined.AddLocationAlt,
                title = stringResource(R.string.places_empty_title),
                text = stringResource(R.string.places_empty_text),
                actionLabel = stringResource(R.string.action_add_place),
                onAction = onAddPlace,
                modifier = Modifier.padding(padding),
            )
            is PlacesContent.Error -> ErrorState(
                message = content.message,
                retryLabel = stringResource(R.string.action_retry),
                onRetry = { onEvent(PlacesEvent.Retry) },
                modifier = Modifier.padding(padding),
            )
            is PlacesContent.Data -> LazyColumn(
                contentPadding = PaddingValues(
                    start = Spacing.m,
                    end = Spacing.m,
                    top = padding.calculateTopPadding() + Spacing.s,
                    bottom = padding.calculateBottomPadding() + Spacing.xl * 2,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                items(items = content.places, key = { it.id }) { place ->
                    PlaceRow(
                        place = place,
                        onClick = { onOpenPlace(place.id) },
                        onDeleteClick = { onEvent(PlacesEvent.AskDelete(place)) },
                    )
                }
            }
        }
    }

    state.placeToDelete?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.dialog_delete_title, target.name),
            text = stringResource(R.string.dialog_delete_text),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            onConfirm = { onEvent(PlacesEvent.ConfirmDelete) },
            onDismiss = { onEvent(PlacesEvent.DismissDelete) },
            destructive = true,
        )
    }
}
