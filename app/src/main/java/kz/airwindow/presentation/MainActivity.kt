package kz.airwindow.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kz.airwindow.domain.model.ThemeMode
import kz.airwindow.presentation.navigation.AppNavHost
import kz.airwindow.presentation.root.RootViewModel
import kz.airwindow.presentation.theme.AirWindowTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val rootViewModel: RootViewModel = hiltViewModel()
            val rootState by rootViewModel.state.collectAsStateWithLifecycle()
            val darkTheme = when (rootState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AirWindowTheme(darkTheme = darkTheme) {
                AppNavHost(authState = rootState.authState)
            }
        }
    }
}
