package kz.airwindow.presentation.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kz.airwindow.domain.model.AuthState
import kz.airwindow.presentation.auth.AuthRoute
import kz.airwindow.presentation.compare.CompareRoute
import kz.airwindow.R
import kz.airwindow.presentation.components.scene.FloatingNavBar
import kz.airwindow.presentation.components.scene.FloatingNavItem
import kz.airwindow.presentation.components.scene.filmGrain
import kz.airwindow.presentation.placedetail.PlaceDetailRoute
import kz.airwindow.presentation.placeedit.PlaceEditRoute
import kz.airwindow.presentation.places.PlacesRoute
import kz.airwindow.presentation.settings.SettingsRoute
import kz.airwindow.presentation.today.TodayRoute

@Composable
fun AppNavHost(authState: AuthState) {
    if (authState is AuthState.Unknown) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val topLevelRoutes = setOf(
        Route.Today.path,
        Route.Places.path,
        Route.Compare.path,
        Route.Settings.path,
    )
    val startDestination = if (authState is AuthState.SignedIn) Route.Today.path else Route.Auth.path

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Плавающее меню лежит поверх контента (DESIGN.md §5.2): экраны-вкладки сами оставляют снизу
    // Sizes.floatingBarClearance, поэтому Scaffold со слотом bottomBar здесь не нужен.
    Box(modifier = Modifier.fillMaxSize().filmGrain()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            composable(Route.Auth.path) {
                AuthRoute(
                    onAuthenticated = {
                        navController.navigate(Route.Today.path) {
                            popUpTo(Route.Auth.path) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(Route.Today.path) {
                TodayRoute(
                    onAddPlace = { navController.navigate(Route.PlaceEdit.of(null)) },
                    onOpenCompare = { navigateTab(Route.Compare.path) },
                )
            }

            composable(Route.Places.path) {
                PlacesRoute(
                    onOpenPlace = { id -> navController.navigate(Route.PlaceDetail.of(id)) },
                    onAddPlace = { navController.navigate(Route.PlaceEdit.of(null)) },
                    onEditPlace = { id -> navController.navigate(Route.PlaceEdit.of(id)) },
                )
            }

            composable(Route.Compare.path) {
                CompareRoute(
                    onAddPlace = { navController.navigate(Route.PlaceEdit.of(null)) },
                )
            }

            composable(Route.Settings.path) {
                SettingsRoute(
                    onSignedOut = {
                        navController.navigate(Route.Auth.path) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }

            composable(
                route = Route.PlaceDetail.path,
                arguments = listOf(
                    navArgument(Route.PlaceDetail.ARG_PLACE_ID) { type = NavType.StringType },
                ),
                enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { slideOutHorizontally { it / 3 } + fadeOut() },
            ) {
                PlaceDetailRoute(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Route.PlaceEdit.of(id)) },
                    onShowOnToday = { navigateTab(Route.Today.path) },
                )
            }

            composable(
                route = Route.PlaceEdit.path,
                arguments = listOf(
                    navArgument(Route.PlaceEdit.ARG_PLACE_ID) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
                enterTransition = { slideInHorizontally { it / 3 } + fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { slideOutHorizontally { it / 3 } + fadeOut() },
            ) {
                PlaceEditRoute(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
        }
        if (currentRoute in topLevelRoutes) {
            FloatingNavBar(
                items = listOf(
                    FloatingNavItem(Route.Today.path, R.string.nav_today, Icons.Outlined.Landscape),
                    FloatingNavItem(Route.Places.path, R.string.nav_places, Icons.Outlined.Window),
                    FloatingNavItem(Route.Compare.path, R.string.nav_compare, Icons.AutoMirrored.Outlined.CompareArrows),
                    FloatingNavItem(Route.Settings.path, R.string.nav_settings, Icons.Outlined.Settings),
                ),
                currentRoute = currentRoute,
                onNavigate = ::navigateTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
