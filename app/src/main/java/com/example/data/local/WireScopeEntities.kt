package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_sessions")
data class ScanSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val interfaceName: String,
    val transportLabel: String,
    val subnetCidr: String,
    val gatewayIp: String?,
    val vlanId: Int?,
    val deviceCount: Int,
    val vulnerabilityCount: Int,
    val criticalCount: Int,
    val highCount: Int,
    val devicesJson: String
)

@Entity(tableName = "device_notes")
data class DeviceNoteEntity(
    @PrimaryKey val deviceKey: String,
    val customAlias: String,
    val notes: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "wifi_ap_observations")
data class WifiApEntity(
    @PrimaryKey val bssid: String,
    val ssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val bandLabel: String,
    val channelWidthLabel: String,
    val capabilities: String,
    val securityLabel: String,
    val manufacturer: String,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val seenCount: Int = 1,
    val lastSeenMs: Long = System.currentTimeMillis()
)

