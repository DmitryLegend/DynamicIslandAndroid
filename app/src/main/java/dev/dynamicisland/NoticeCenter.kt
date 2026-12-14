package dev.dynamicisland

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Turns system changes (charge, network, VPN) into short island notices,
 * like MainWindow.Notices on Windows.
 */
class NoticeCenter(private val context: Context, private val scope: CoroutineScope) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var clearJob: Job? = null
    private var plugged = false
    private var lowWarned = 0
    private var networkType = ""
    private var firstNetwork = true

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) battery(intent)
        }
    }

    private val networks = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            networkType = ""
            show(NoticeIcon.Offline, "Интернет", "Отключён")
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val type = when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная сеть"
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Интернет"
            }
            if (type == networkType) return
            networkType = type
            if (firstNetwork) {
                firstNetwork = false
                return
            }
            show(if (type == "VPN") NoticeIcon.Vpn else NoticeIcon.Wifi, type, "Подключено")
        }
    }

    fun start() {
        // Registering a battery receiver returns the current sticky state right away.
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            plugged = sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            IslandState.battery = level(sticky)
            IslandState.charging = plugged
        }
        runCatching { connectivity?.registerDefaultNetworkCallback(networks) }
    }

    fun stop() {
        clearJob?.cancel()
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { connectivity?.unregisterNetworkCallback(networks) }
    }

    private fun battery(intent: Intent) {
        val percent = level(intent)
        val charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        IslandState.battery = percent
        IslandState.charging = charging

        if (charging != plugged) {
            plugged = charging
            show(
                if (charging) NoticeIcon.Charge else NoticeIcon.BatteryLow,
                "Зарядка",
                if (charging) "$percent%" else "Отключена",
            )
        }

        val threshold = when {
            percent <= 10 -> 10
            percent <= 20 -> 20
            else -> 0
        }
        if (!charging && threshold > lowWarned) {
            lowWarned = threshold
            show(NoticeIcon.BatteryLow, "Батарея", "$percent%")
        }
        if (threshold == 0) lowWarned = 0
    }

    private fun level(intent: Intent): Int {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (level < 0 || scale <= 0) -1 else level * 100 / scale
    }

    private fun show(icon: NoticeIcon, title: String, subtitle: String) {
        if (!IslandState.settings.notices) return
        clearJob?.cancel()
        IslandState.notice = Notice(icon, title, subtitle)
        clearJob = scope.launch {
            delay(3000)
            IslandState.notice = null
        }
    }
}
