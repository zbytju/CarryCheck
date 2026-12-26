package com.carrycheck.app.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.prefs.SettingsStore
import com.carrycheck.app.data.repo.CarryCheckRepository
import com.carrycheck.app.domain.OutingProgressCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HomeWifiMonitor(
    private val context: Context,
    private val repository: CarryCheckRepository,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var registered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch { checkWifiArrival() }
        }
    }

    fun start() {
        if (registered) return
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(req, networkCallback)
            registered = true
        }
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    @Suppress("DEPRECATION")
    fun readCurrentWifiSsid(): String? {
        if (!hasLocationPermission()) return null
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
        val info = runCatching { wm.connectionInfo }.getOrNull() ?: return null
        val raw = info.ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"") ?: return null
        return if (raw.isBlank() || raw.equals("<unknown ssid>", ignoreCase = true)) null else raw
    }

    suspend fun checkWifiArrival() {
        val settings = settingsStore.current()
        if (!settings.homeWifiReminderEnabled) return

        val now = System.currentTimeMillis()
        // 30-minute cooldown to avoid repeated notifications
        if (now - settings.lastHomeWifiAlertAt < 30 * 60_000L) return

        val primary = repository.getPrimaryActiveOuting() ?: return
        if (primary.stage != OutingStage.OUTING.name && primary.stage != OutingStage.RETURNING.name) return

        val items = repository.getOutingItems(primary.id)
        val progress = OutingProgressCalculator.calculate(items)
        if (progress.pendingReturnCount <= 0) return

        val currentSsid = readCurrentWifiSsid()
        val matched = when {
            settings.homeWifiSsid.isNotBlank() && currentSsid != null ->
                currentSsid.equals(settings.homeWifiSsid, ignoreCase = true)
            settings.fallbackAnyWifiWhenNoLocation && (!hasLocationPermission() || settings.homeWifiSsid.isBlank()) ->
                true
            else -> false
        }
        if (!matched) return

        settingsStore.markHomeWifiAlertSent(now)
        val wifiLabel = currentSsid ?: "Wi-Fi"
        NotificationHelper.showReminderNotification(
            context = context,
            outingId = primary.id,
            title = "欢迎回家！开始清点「${primary.title}」",
            body = "已连接 $wifiLabel，本次还有 ${progress.pendingReturnCount} 件物品待确认带回，点击打开返程核对表。",
            isHomeWifi = true
        )
    }
}
