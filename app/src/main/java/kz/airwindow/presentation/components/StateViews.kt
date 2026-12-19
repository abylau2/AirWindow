package kz.airwindow.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kz.airwindow.R
import kz.airwindow.presentation.components.scene.IconBubble
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import java.time.LocalTime

private const val LOADING_SEED = 7
private const val ERROR_SEED = 11
private const val SMOG_PM25 = 80.0
private const val NIGHT_HOUR = 23f
private const val PREVIEW_HOUR = 13f
private const val PREVIEW_PM25 = 9.0
private const val NOTIFICATION_SURFACE_ALPHA = 0.86f

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val hour = remember { LocalTime.now().let { it.hour + it.minute / 60f } }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WindowScene(
            hour = hour,
            pm25 = SMOG_PM25,
            isOpen = false,
            seed = LOADING_SEED,
            frame = SceneFrame.Framed,
            modifier = Modifier
                .width(160.dp)
                .height(200.dp)
                .clip(AirShape.window),
        )
        Spacer(Modifier.height(Spacing.l))
        LinearProgressIndicator(modifier = Modifier.width(160.dp))
        Spacer(Modifier.height(Spacing.sm))
        Text(
            text = stringResource(R.string.common_loading_sky),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val outline = MaterialTheme.colorScheme.outline
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(width = 140.dp, height = 180.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                val radius = 26.dp.toPx()
                val inset = stroke / 2f
                val rect = Size(size.width - stroke, size.height - stroke)
                val clip = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            inset, inset, inset + rect.width, inset + rect.height,
                            CornerRadius(radius),
                        ),
                    )
                }
                clipPath(clip) {
                    val step = 14.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        drawLine(
                            color = outline.copy(alpha = 0.14f),
                            start = Offset(x, size.height),
                            end = Offset(x + size.height, 0f),
                            strokeWidth = 1.dp.toPx(),
                        )
                        x += step
                    }
                }
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(inset, inset),
                    size = rect,
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx())),
                    ),
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.height(Spacing.l))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.s))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.l))
            Button(
                onClick = onAction,
                modifier = Modifier.height(Sizes.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun ErrorState(
    message: UiText,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            WindowScene(
                hour = NIGHT_HOUR,
                pm25 = null,
                isOpen = false,
                seed = ERROR_SEED,
                frame = SceneFrame.Framed,
                modifier = Modifier
                    .width(160.dp)
                    .height(200.dp)
                    .clip(AirShape.window),
            )
            IconBubble(
                icon = Icons.Outlined.CloudOff,
                size = 56.dp,
                container = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                content = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Spacing.l))
        Text(
            text = message.asString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.l))
        Button(
            onClick = onRetry,
            modifier = Modifier.height(Sizes.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(text = retryLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun StatusBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
    media: (@Composable () -> Unit)? = null,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Column {
                if (media != null) {
                    Box(Modifier.fillMaxWidth()) { media() }
                }
                Column(Modifier.padding(Spacing.l)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(Spacing.s))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.l))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(Sizes.touchTarget),
                        ) {
                            Text(text = dismissLabel, style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(Spacing.s))
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier.height(Sizes.touchTarget),
                            colors = if (destructive) {
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                )
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                        ) {
                            if (destructive) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(Spacing.xs))
                            }
                            Text(text = confirmLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionRationaleDialog(
    title: String,
    text: String,
    allowLabel: String,
    dismissLabel: String,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
    preview: Boolean = true,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = AirShape.sheet,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Spacing.l)
                .padding(bottom = Spacing.m),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (preview) {
                NotificationPreview()
                Spacer(Modifier.height(Spacing.l))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.s))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.l))
            Button(
                onClick = onAllow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(text = allowLabel, style = MaterialTheme.typography.labelMedium)
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Sizes.touchTarget),
            ) {
                Text(text = dismissLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun NotificationPreview() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(600),
        label = "notificationIn",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(22.dp)),
    ) {
        WindowScene(
            hour = PREVIEW_HOUR,
            pm25 = PREVIEW_PM25,
            isOpen = true,
            seed = LOADING_SEED,
            frame = SceneFrame.Framed,
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = NOTIFICATION_SURFACE_ALPHA),
            modifier = Modifier
                .padding(Spacing.sm)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = progress
                    translationY = -(1f - progress) * 120.dp.toPx()
                },
        ) {
            Column(Modifier.padding(Spacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(icon = Icons.Outlined.Air, size = 20.dp, rounded = true)
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = stringResource(R.string.common_perm_preview_app),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = stringResource(R.string.common_perm_preview_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.common_perm_preview_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(Spacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(
                        text = stringResource(R.string.common_perm_preview_open),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.common_perm_preview_remind),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
