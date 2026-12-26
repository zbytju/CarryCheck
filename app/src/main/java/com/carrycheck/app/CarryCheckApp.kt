package com.carrycheck.app

import android.app.Application
import com.carrycheck.app.data.db.CarryCheckDatabase
import com.carrycheck.app.data.prefs.SettingsStore
import com.carrycheck.app.data.repo.CarryCheckRepository
import com.carrycheck.app.service.AiChecklistService
import com.carrycheck.app.service.HomeWifiMonitor
import com.carrycheck.app.service.NotificationHelper
import com.carrycheck.app.service.WeatherService

class CarryCheckApp : Application() {
    lateinit var database: CarryCheckDatabase
        private set
    lateinit var repository: CarryCheckRepository
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var weatherService: WeatherService
        private set
    lateinit var aiService: AiChecklistService
        private set
    lateinit var homeWifiMonitor: HomeWifiMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        database = CarryCheckDatabase.getInstance(this)
        repository = CarryCheckRepository(this, database)
        settingsStore = SettingsStore(this)
        weatherService = WeatherService()
        aiService = AiChecklistService()
        homeWifiMonitor = HomeWifiMonitor(this, repository, settingsStore)

        NotificationHelper.ensureChannels(this)
        homeWifiMonitor.start()
    }
}
