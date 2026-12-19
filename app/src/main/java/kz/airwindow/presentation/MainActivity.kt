package kz.airwindow.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kz.airwindow.presentation.widget.AirWidget
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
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
            AirWindowTheme(themeMode = rootState.themeMode) {
                AppNavHost(authState = rootState.authState)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Уходим с экрана — обновляем виджет на рабочем столе свежими данными из кэша Room.
        lifecycleScope.launch { runCatching { AirWidget().updateAll(applicationContext) } }
    }
}
