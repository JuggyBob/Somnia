package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.SunriseAlarmReceiver
import com.example.data.AppLocaleManager
import com.example.ui.navigation.SomniaAppShell
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.SomniaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TRIGGER_SUNRISE = "extra_trigger_sunrise"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SomniaApplication
        handleSunriseIntentIfPresent(intent, app)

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSunriseIntentIfPresent(intent, application as SomniaApplication)
    }

    private fun handleSunriseIntentIfPresent(intent: Intent?, app: SomniaApplication) {
        if (intent?.getBooleanExtra(EXTRA_TRIGGER_SUNRISE, false) == true) {
            intent.removeExtra(EXTRA_TRIGGER_SUNRISE)
            (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(SunriseAlarmReceiver.NOTIFICATION_ID)
            lifecycleScope.launch {
                val s = app.settingsRepository.settingsFlow.first()
                app.audioEngine.startSunriseFadeInSuspended(
                    fadeInSeconds = s.sunriseFadeInSeconds,
                    presetId = s.sunrisePresetId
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
