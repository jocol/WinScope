package com.example.network

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.model.GpsFix
import com.example.model.WifiAccessPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WifiGpsScanner(private val context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _currentGps = MutableStateFlow<GpsFix?>(null)
    val currentGps: StateFlow<GpsFix?> = _currentGps.asStateFlow()

    private val _lastScanTimestamp = MutableStateFlow<Long?>(null)
    val lastScanTimestamp: StateFlow<Long?> = _lastScanTimestamp.asStateFlow()

    private var receiversRegistered = false
    private var locationActive = false
    private var onScanResultsReady: ((List<WifiAccessPoint>) -> Unit)? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            updateBestLocation(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    private val wifiScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                val results = readLatestScanResults()
                onScanResultsReady?.invoke(results)
            }
        }
    }

    fun startListening(onResults: (List<WifiAccessPoint>) -> Unit) {
        onScanResultsReady = onResults
        if (!receiversRegistered) {
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            ContextCompat.registerReceiver(
                context,
                wifiScanReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiversRegistered = true
        }
        startLocationUpdates()
    }

    fun stopListening() {
        stopLocationUpdates()
        if (receiversRegistered) {
            runCatching { context.unregisterReceiver(wifiScanReceiver) }
            receiversRegistered = false
        }
        onScanResultsReady = null
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates() {
        if (locationActive) return
        runCatching {
            val providers = buildList {
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    locationManager.allProviders.contains(LocationManager.FUSED_PROVIDER)
                ) {
                    add(LocationManager.FUSED_PROVIDER)
                }
            }

            // Seed from last known location immediately
            providers.forEach { provider ->
                locationManager.getLastKnownLocation(provider)?.let { updateBestLocation(it) }
            }

            // Subscribe to live foreground GPS/Network updates
            providers.forEach { provider ->
                locationManager.requestLocationUpdates(
                    provider,
                    1500L,
                    1f,
                    locationListener,
                    Looper.getMainLooper()
                )
            }
            locationActive = true
        }
    }

    fun stopLocationUpdates() {
        if (!locationActive) return
        runCatching { locationManager.removeUpdates(locationListener) }
        locationActive = false
    }

    fun isLocationEnabledInOs(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                locationManager.isLocationEnabled
            } else {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun triggerWifiScan(): Pair<Boolean, List<WifiAccessPoint>> {
        startLocationUpdates()
        val started = runCatching { wifiManager.startScan() }.getOrDefault(false)
        // Also immediately return current cached scan results so UI responds even if Android throttles startScan()
        val current = readLatestScanResults()
        return started to current
    }

    @SuppressLint("MissingPermission")
    fun readLatestScanResults(): List<WifiAccessPoint> {
        val fix = _currentGps.value
        val now = System.currentTimeMillis()
        _lastScanTimestamp.value = now

        val rawList: List<ScanResult> = runCatching { wifiManager.scanResults }.getOrElse { emptyList() }
        return rawList.mapNotNull { sr ->
            val bssid = OuiDatabase.normalizeMac(sr.BSSID) ?: return@mapNotNull null
            val rawSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.trim('"')
            } else {
                @Suppress("DEPRECATION")
                sr.SSID?.trim('"')
            }
            val ssid = rawSsid?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "<Hidden SSID>"
            val freq = sr.frequency
            val (band, channel) = frequencyToBandAndChannel(freq)
            val width = channelWidthLabel(sr)
            val caps = sr.capabilities.orEmpty()
            val security = parseSecurityLabel(caps)
            val vendor = OuiDatabase.lookupOui(bssid)?.manufacturer ?: "Unknown Vendor"

            WifiAccessPoint(
                bssid = bssid,
                ssid = ssid,
                rssiDbm = sr.level,
                frequencyMhz = freq,
                channel = channel,
                bandLabel = band,
                channelWidthLabel = width,
                capabilities = caps,
                securityLabel = security,
                manufacturer = vendor,
                latitude = fix?.latitude,
                longitude = fix?.longitude,
                accuracyMeters = fix?.accuracyMeters,
                seenCount = 1,
                lastSeenMs = now
            )
        }.sortedByDescending { it.rssiDbm }
    }

    private fun updateBestLocation(location: Location) {
        val current = _currentGps.value
        val accept = current == null ||
            (location.time - current.timestampMs > 15_000L) ||
            (location.accuracy <= current.accuracyMeters + 10f)
        if (accept) {
            _currentGps.value = GpsFix(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy,
                provider = location.provider ?: "gps",
                timestampMs = if (location.time > 0) location.time else System.currentTimeMillis()
            )
        }
    }

    companion object {
        fun frequencyToBandAndChannel(freqMhz: Int): Pair<String, Int> {
            return when {
                freqMhz == 2484 -> "2.4 GHz" to 14
                freqMhz in 2412..2472 -> "2.4 GHz" to ((freqMhz - 2407) / 5)
                freqMhz in 5160..5885 -> "5 GHz" to ((freqMhz - 5000) / 5)
                freqMhz in 5925..7125 -> "6 GHz" to ((freqMhz - 5950) / 5)
                else -> "Wi-Fi" to 0
            }
        }

        fun parseSecurityLabel(capabilities: String): String {
            val upper = capabilities.uppercase()
            return when {
                "SAE" in upper && "PSK" in upper -> "WPA2/WPA3"
                "SAE" in upper -> "WPA3-SAE"
                "EAP" in upper -> "WPA-Enterprise"
                "WPA2" in upper || "RSN" in upper -> "WPA2-PSK"
                "WPA" in upper -> "WPA-PSK"
                "WEP" in upper -> "WEP"
                else -> "Open"
            }
        }

        private fun channelWidthLabel(sr: ScanResult): String {
            return when (sr.channelWidth) {
                ScanResult.CHANNEL_WIDTH_20MHZ -> "20 MHz"
                ScanResult.CHANNEL_WIDTH_40MHZ -> "40 MHz"
                ScanResult.CHANNEL_WIDTH_80MHZ -> "80 MHz"
                ScanResult.CHANNEL_WIDTH_160MHZ -> "160 MHz"
                ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> "80+80 MHz"
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    sr.channelWidth == ScanResult.CHANNEL_WIDTH_320MHZ
                ) "320 MHz" else "20 MHz"
            }
        }
    }
}
