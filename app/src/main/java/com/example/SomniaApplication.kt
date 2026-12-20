package com.example

import android.app.Application
import androidx.room.Room
import com.example.audio.BedtimeScheduler
import com.example.audio.SomniaAudioEngine
import com.example.audio.SunriseScheduler
import com.example.data.AppUpdateRepository
import com.example.data.BinauralPresetRepository
import com.example.data.LocalAudioBrowserRepository
import com.example.data.PresetRepository
import com.example.data.SessionHistoryRepository
import com.example.data.SettingsRepository
import com.example.data.SomniaDatabase
import com.example.system.SomniaMixWidgetProvider
import com.example.system.SomniaPresetsWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

class SomniaApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var appUpdateRepository: AppUpdateRepository
        private set

    lateinit var presetRepository: PresetRepository
        private set

    lateinit var binauralPresetRepository: BinauralPresetRepository
        private set

    lateinit var sessionHistoryRepository: SessionHistoryRepository
        private set

    lateinit var localAudioBrowserRepository: LocalAudioBrowserRepository
        private set

    lateinit var audioEngine: SomniaAudioEngine
        private set

    override fun onCreate() {
        super.onCreate()
        SomniaMixWidgetProvider.register()
        SomniaPresetsWidgetProvider.register()
        settingsRepository = SettingsRepository(this)
        appUpdateRepository = AppUpdateRepository()
        val database = Room.databaseBuilder(
            this,
            SomniaDatabase::class.java,
            "somnia.db"
        )
            .addMigrations(
                SomniaDatabase.MIGRATION_1_2,
                SomniaDatabase.MIGRATION_2_3,
                SomniaDatabase.MIGRATION_3_4
            )
            .build()
        presetRepository = PresetRepository(database.presetDao())
        binauralPresetRepository = BinauralPresetRepository(database.binauralPresetDao())
        sessionHistoryRepository = SessionHistoryRepository(database.sessionHistoryDao())
        localAudioBrowserRepository = LocalAudioBrowserRepository(this)
        audioEngine = SomniaAudioEngine(
            context = this,
            settingsRepository = settingsRepository,
            presetRepository = presetRepository,
            localAudioBrowserRepository = localAudioBrowserRepository,
            sessionHistoryRepository = sessionHistoryRepository
        )

        appScope.launch {
            settingsRepository.settingsFlow
                .distinctUntilChangedBy { Triple(it.bedtimeReminderEnabled, it.bedtimeHour, it.bedtimeMinute) }
                .collect { s ->
                    BedtimeScheduler.syncSchedule(
                        context = this@SomniaApplication,
                        enabled = s.bedtimeReminderEnabled,
                        hour = s.bedtimeHour,
                        minute = s.bedtimeMinute
                    )
                }
        }

        appScope.launch {
            settingsRepository.settingsFlow
                .distinctUntilChangedBy { Triple(it.sunriseAlarmEnabled, it.sunriseHour, it.sunriseMinute) }
                .collect { s ->
                    SunriseScheduler.syncSchedule(
                        context = this@SomniaApplication,
                        enabled = s.sunriseAlarmEnabled,
                        hour = s.sunriseHour,
                        minute = s.sunriseMinute
                    )
                }
        }
    }
}
