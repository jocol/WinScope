package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WireScopeDao {
    @Query("SELECT * FROM scan_sessions ORDER BY timestampMs DESC LIMIT 50")
    fun observeScanSessions(): Flow<List<ScanSessionEntity>>

    @Query("SELECT * FROM scan_sessions WHERE id = :id LIMIT 1")
    suspend fun getScanSessionById(id: Long): ScanSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScanSession(session: ScanSessionEntity): Long

    @Query("DELETE FROM scan_sessions WHERE id = :id")
    suspend fun deleteScanSession(id: Long)

    @Query("DELETE FROM scan_sessions")
    suspend fun clearAllSessions()

    @Query("SELECT * FROM device_notes")
    fun observeDeviceNotes(): Flow<List<DeviceNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceNote(note: DeviceNoteEntity)

    @Query("SELECT * FROM wifi_ap_observations ORDER BY lastSeenMs DESC, rssiDbm DESC")
    fun observeWifiAccessPoints(): Flow<List<WifiApEntity>>

    @Query("SELECT * FROM wifi_ap_observations")
    suspend fun getAllWifiAccessPointsOnce(): List<WifiApEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWifiAccessPoints(aps: List<WifiApEntity>)

    @Query("DELETE FROM wifi_ap_observations WHERE bssid = :bssid")
    suspend fun deleteWifiAccessPoint(bssid: String)

    @Query("DELETE FROM wifi_ap_observations")
    suspend fun clearWifiAccessPoints()
}
