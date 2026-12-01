package com.example

import android.app.Application
import androidx.room.Room
import com.example.audio.SomniaAudioEngine
import com.example.data.AppUpdateRepository
import com.example.data.BinauralPresetRepository
import com.example.data.LocalAudioBrowserRepository
import com.example.data.PresetRepository
import com.example.data.SettingsRepository
import com.example.data.SomniaDatabase

class SomniaApplication : Application() {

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
        settingsRepository = SettingsRepository(this)
        appUpdateRepository = AppUpdateRepository()
        val database = Room.databaseBuilder(
            this,
            SomniaDatabase::class.java,
            "somnia.db"
        )
            .addMigrations(SomniaDatabase.MIGRATION_1_2)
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
    }
}
