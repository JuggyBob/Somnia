package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppLocaleManager
import com.example.ui.navigation.SomniaAppShell
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.SomniaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SomniaApplication

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    repository = app.settingsRepository,
                    updateRepository = app.appUpdateRepository
                )
            )
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            SomniaTheme(settings = settings) {
                SomniaAppShell(
                    app = app,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as SomniaApplication
        lifecycleScope.launch {
            val persisted = AppLocaleManager.getPersistedLanguage(this@MainActivity)
            val current = app.settingsRepository.settingsFlow.first().appLanguage
            if (persisted != current) {
                app.settingsRepository.setAppLanguage(persisted)
            }
        }
    }
}
