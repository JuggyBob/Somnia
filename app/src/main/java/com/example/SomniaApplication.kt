package com.example

import android.app.Application
import androidx.room.Room
import com.example.audio.BedtimeScheduler
import com.example.audio.SomniaAudioEngine
import com.example.data.AppUpdateRepository
import com.example.data.BinauralPresetRepository
import com.example.data.LocalAudioBrowserRepository
import com.example.data.PresetRepository
import com.example.data.SettingsRepository
import com.example.data.SomniaDatabase
import com.example.system.SomniaMixWidgetProvider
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

    lateinit var localAudioBrowserRepository: LocalAudioBrowserRepository
        private set

    lateinit var audioEngine: SomniaAudioEngine
        private set

    override fun onCreate() {
        super.onCreate()
        SomniaMixWidgetProvider.register()
        settingsRepository = SettingsRepository(this)
        appUpdateRepository = AppUpdateRepository()
        val database = Room.databaseBuilder(
            this,
            SomniaDatabase::class.java,
            "somnia.db"
        )
            .addMigrations(SomniaDatabase.MIGRATION_1_2, SomniaDatabase.MIGRATION_2_3)
            .build()
        presetRepository = PresetRepository(database.presetDao())
        binauralPresetRepository = BinauralPresetRepository(database.binauralPresetDao())
        localAudioBrowserRepository = LocalAudioBrowserRepository(this)
        audioEngine = SomniaAudioEngine(
            context = this,
            settingsRepository = settingsRepository,
            presetRepository = presetRepository,
            localAudioBrowserRepository = localAudioBrowserRepository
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
    }
}
