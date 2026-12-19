package kz.airwindow.presentation.auth

import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kz.airwindow.R
import kz.airwindow.presentation.components.scene.AirTextField
import kz.airwindow.presentation.components.scene.GlassPill
import kz.airwindow.presentation.components.scene.SceneFrame
import kz.airwindow.presentation.components.scene.WindowScene
import kz.airwindow.presentation.theme.AirShape
import kz.airwindow.presentation.theme.Sizes
import kz.airwindow.presentation.theme.Spacing
import kotlin.math.floor

private const val DAY_MILLIS = 24_000
private const val OPEN_LIMIT = 15.0
private const val HAZE_LIMIT = 35.0
private const val DECOR_SEED = 4242
private const val NOON = 12

private val CardShape = RoundedCornerShape(30.dp)

/** Декоративная кривая PM2.5 типичного зимнего дня в Алматы — не реальные данные. */
private val DecorPm25 = listOf(
    62.0, 66.0, 70.0, 72.0, 68.0, 60.0, 48.0, 36.0, 26.0, 18.0, 12.0, 9.0,
    8.0, 9.0, 11.0, 14.0, 20.0, 30.0, 44.0, 58.0, 68.0, 72.0, 70.0, 65.0,
)

@Composable
fun AuthRoute(
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }
    AuthScreen(state = state, onEvent = viewModel::onEvent)
}

@Composable
private fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

private fun decorPm25At(hour: Float): Double {
    val i = floor(hour).toInt().coerceIn(0, 23)
    val next = (i + 1) % 24
    val t = (hour - i).coerceIn(0f, 1f)
    return DecorPm25[i] + (DecorPm25[next] - DecorPm25[i]) * t
}

@Composable
private fun rememberDayHour(motion: Boolean): Float {
    if (!motion) return NOON.toFloat()
    val transition = rememberInfiniteTransition(label = "authDay")
    val animated by transition.animateFloat(
        initialValue = 0f,
        targetValue = 24f,
        animationSpec = infiniteRepeatable(tween(DAY_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "authHour",
    )
    return animated
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    state: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    state.snackbar?.let { msg ->
        val text = msg.asString()
        LaunchedEffect(msg) {
            snackbarHostState.showSnackbar(text)
            onEvent(AuthEvent.SnackbarShown)
        }
    }

    val motion = rememberMotionEnabled()
    val hour = rememberDayHour(motion)
    val pm25 = decorPm25At(hour)
    val isOpen = pm25 <= OPEN_LIMIT

    val tickerWord = stringResource(
        when {
            pm25 <= OPEN_LIMIT -> R.string.auth_ticker_open
            pm25 <= HAZE_LIMIT -> R.string.auth_ticker_hazy
            else -> R.string.auth_ticker_hidden
        },
    )
    val tickerText = stringResource(R.string.auth_ticker_format, floor(hour).toInt().coerceIn(0, 23), tickerWord)
    val dot = if (isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(Modifier.fillMaxSize()) {
        WindowScene(
            hour = hour,
            pm25 = pm25,
            isOpen = isOpen,
            seed = DECOR_SEED,
            modifier = Modifier.fillMaxSize(),
            frame = SceneFrame.Glass,
            contentDescription = stringResource(R.string.auth_scene_cd),
        )
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Window,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(Spacing.s))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            if (landscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(Spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AuthHeading(tickerText = tickerText, dot = dot)
                    }
                    AuthCard(
                        state = state,
                        onEvent = onEvent,
                        scrollable = true,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .imePadding(),
                    )
                }
            } else {
                // С клавиатурой заголовок уступает место: карточка прокручивается и кнопка не уходит под клавиатуру.
                val imeVisible = WindowInsets.isImeVisible
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding)
                        .padding(horizontal = 10.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (!imeVisible) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.s)
                                .padding(bottom = Spacing.l),
                        ) {
                            AuthHeading(tickerText = tickerText, dot = dot)
                        }
                    }
                    AuthCard(
                        state = state,
                        onEvent = onEvent,
                        scrollable = true,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(bottom = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthHeading(tickerText: String, dot: Color) {
    GlassPill(text = tickerText, dotColor = dot)
    Spacer(Modifier.height(Spacing.m))
    Text(
        text = stringResource(R.string.auth_heading),
        style = MaterialTheme.typography.headlineLarge,
        color = Color.White,
    )
    Spacer(Modifier.height(Spacing.s))
    Text(
        text = stringResource(R.string.auth_subheading),
        style = MaterialTheme.typography.bodyLarge,
        color = Color.White.copy(alpha = 0.85f),
    )
}

@Composable
private fun AuthCard(
    state: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
    scrollable: Boolean,
    modifier: Modifier = Modifier,
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val base = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, CardShape)
    val sized = if (scrollable) base.verticalScroll(rememberScrollState()) else base
    Column(
        modifier = sized.padding(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AuthModeSwitch(isSignUp = state.isSignUp, onToggle = { onEvent(AuthEvent.ToggleMode) })

        AirTextField(
            value = state.email,
            onValueChange = { onEvent(AuthEvent.EmailChanged(it)) },
            label = stringResource(R.string.auth_email),
            error = state.emailError?.asString(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        AirTextField(
            value = state.password,
            onValueChange = { onEvent(AuthEvent.PasswordChanged(it)) },
            label = stringResource(R.string.auth_password),
            error = state.passwordError?.asString(),
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Outlined.VisibilityOff
                        } else {
                            Icons.Outlined.Visibility
                        },
                        contentDescription = stringResource(
                            if (passwordVisible) R.string.action_hide_password
                            else R.string.action_show_password,
                        ),
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onEvent(AuthEvent.Submit) }),
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = { onEvent(AuthEvent.Submit) },
            enabled = !state.isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(Sizes.buttonHeight),
            shape = AirShape.pill,
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(
                    text = stringResource(
                        if (state.isSignUp) R.string.auth_submit_sign_up
                        else R.string.auth_submit_sign_in,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AuthModeSwitch(isSignUp: Boolean, onToggle: () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(Sizes.touchTarget)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, AirShape.pill)
            .padding(4.dp),
    ) {
        val half = maxWidth / 2
        val thumbOffset by animateDpAsState(
            targetValue = if (isSignUp) half else 0.dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
            label = "authThumb",
        )
        Box(
            Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .width(half)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary, AirShape.pill),
        )
        Row(Modifier.fillMaxSize()) {
            ModeTab(
                text = stringResource(R.string.auth_tab_sign_in),
                selected = !isSignUp,
                onClick = { if (isSignUp) onToggle() },
                modifier = Modifier.weight(1f),
            )
            ModeTab(
                text = stringResource(R.string.auth_tab_sign_up),
                selected = isSignUp,
                onClick = { if (!isSignUp) onToggle() },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ModeTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
