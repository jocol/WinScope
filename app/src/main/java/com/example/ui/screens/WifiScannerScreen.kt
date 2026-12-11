package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.GpsFix
import com.example.model.WifiAccessPoint
import com.example.ui.components.KeyValueMetricRow
import com.example.ui.components.MonoTagChip
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.WifiApFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiScannerScreen(
    currentGps: GpsFix?,
    wifiAps: List<WifiAccessPoint>,
    totalWifiCount: Int,
    mappedWifiCount: Int,
    isWifiScanning: Boolean,
    isContinuousSurvey: Boolean,
    searchQuery: String,
    selectedFilter: WifiApFilter,
    isOsLocationEnabled: Boolean,
    onStartWifiSession: () -> Unit,
    onScanWifiNow: () -> Unit,
    onToggleContinuousSurvey: (Boolean) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (WifiApFilter) -> Unit,
    onDeleteAp: (String) -> Unit,
    onClearSurvey: () -> Unit,
    generateKmlContent: () -> String,
    generateCsvContent: () -> String,
    createShareUri: (Boolean) -> Uri?,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPerm = fine || coarse
        if (hasLocationPerm) {
            onStartWifiSession()
            onScanWifiNow()
        }
    }

    LaunchedEffect(hasLocationPerm) {
        if (hasLocationPerm) {
            onStartWifiSession()
        }
    }

    val saveKmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.google-earth.kml+xml")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(generateKmlContent().toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Saved KML file for Google Maps ($mappedWifiCount APs)")
            }.onFailure {
                onShowMessage("Failed to write KML file")
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(generateCsvContent().toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Saved CSV file for Google Maps ($mappedWifiCount APs)")
            }.onFailure {
                onShowMessage("Failed to write CSV file")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Wi-Fi & GPS Site Survey",
                    subtitle = "Map nearby access points with GPS coordinates and export to Google Maps",
                    trailing = {
                        if (totalWifiCount > 0) {
                            TextButton(onClick = onClearSurvey) {
                                Text("Clear", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                )
            }

            if (!hasLocationPerm) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Location Permission Required", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Android requires foreground Location permission to scan nearby Wi-Fi BSSIDs/SSIDs and tag each access point with GPS coordinates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wifi_grant_location_button")
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Enable Wi-Fi & GPS Scanning")
                            }
                        }
                    }
                }
            } else {
                // Live GPS Lock & Scan Controls Card
                item {
                    GpsAndScanCard(
                        currentGps = currentGps,
                        totalWifiCount = totalWifiCount,
                        mappedWifiCount = mappedWifiCount,
                        isWifiScanning = isWifiScanning,
                        isContinuousSurvey = isContinuousSurvey,
                        isOsLocationEnabled = isOsLocationEnabled,
                        onOpenLocationSettings = {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        },
                        onScanNow = onScanWifiNow,
                        onToggleContinuous = onToggleContinuousSurvey
                    )
                }
            }

            // Google Maps Export Card
            item {
                GoogleMapsExportCard(
                    mappedCount = mappedWifiCount,
                    onSaveKml = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        saveKmlLauncher.launch("wirescope_wifi_$stamp.kml")
                    },
                    onSaveCsv = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        saveCsvLauncher.launch("wirescope_wifi_$stamp.csv")
                    },
                    onShareFile = { isKml ->
                        val uri = createShareUri(isKml)
                        if (uri != null) {
                            val mime = if (isKml) "application/vnd.google-earth.kml+xml" else "text/csv"
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = mime
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "WireScope Wi-Fi GPS Survey")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Wi-Fi Survey"))
                        }
                    }
                )
            }

            // Search & Filter
            if (totalWifiCount > 0 || searchQuery.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wifi_search_input"),
                            placeholder = { Text("Filter by SSID, BSSID, vendor, or security") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WifiApFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    modifier = Modifier.testTag("wifi_filter_${filter.name.lowercase()}"),
                                    label = { Text(filter.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (wifiAps.isEmpty() && hasLocationPerm) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text("No Access Points Logged Yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Tap 'Scan Wi-Fi + GPS' to capture nearby Wi-Fi networks with your current GPS coordinates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(wifiAps, key = { it.bssid }) { ap ->
                WifiAccessPointCard(
                    ap = ap,
                    onOpenInMaps = {
                        if (ap.hasGps) {
                            val label = Uri.encode("${ap.ssid} (${ap.bssid})")
                            val geoUri = Uri.parse("geo:${ap.latitude},${ap.longitude}?q=${ap.latitude},${ap.longitude}($label)")
                            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                            runCatching { context.startActivity(mapIntent) }.onFailure {
                                val webUri = Uri.parse("https://maps.google.com/?q=${ap.latitude},${ap.longitude}")
                                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                            }
                        }
                    },
                    onDelete = { onDeleteAp(ap.bssid) }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GpsAndScanCard(
    currentGps: GpsFix?,
    totalWifiCount: Int,
    mappedWifiCount: Int,
    isWifiScanning: Boolean,
    isContinuousSurvey: Boolean,
    isOsLocationEnabled: Boolean,
    onOpenLocationSettings: () -> Unit,
    onScanNow: () -> Unit,
    onToggleContinuous: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (currentGps != null) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed,
                        contentDescription = "GPS status",
                        tint = if (currentGps != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (currentGps != null) "GPS Fix Locked" else "Acquiring GPS Fix...",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                MonoTagChip(
                    text = "$mappedWifiCount/$totalWifiCount MAPPED",
                    accentColor = MaterialTheme.colorScheme.primary
                )
            }

            if (currentGps != null) {
                KeyValueMetricRow(
                    "Coordinates",
                    String.format(Locale.US, "%.6f, %.6f", currentGps.latitude, currentGps.longitude)
                )
                KeyValueMetricRow(
                    "Accuracy / Source",
                    String.format(Locale.US, "±%.1f m (%s)", currentGps.accuracyMeters, currentGps.provider)
                )
            } else if (!isOsLocationEnabled) {
                OutlinedButton(
                    onClick = onOpenLocationSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Turn On Device Location in Settings")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Continuous Walk/Drive Survey", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Auto-samples Wi-Fi & GPS every 10s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isContinuousSurvey,
                    onCheckedChange = onToggleContinuous,
                    modifier = Modifier.testTag("wifi_continuous_switch")
                )
            }

            Button(
                onClick = onScanNow,
                enabled = !isWifiScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("wifi_scan_now_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isWifiScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning Wi-Fi Spectrum...")
                } else {
                    Icon(Icons.Rounded.Radar, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Scan Wi-Fi + GPS")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoogleMapsExportCard(
    mappedCount: Int,
    onSaveKml: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareFile: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Map, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text("Export for Google Maps", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Export $mappedCount geolocated APs as KML or CSV, then import into Google My Maps (mymaps.google.com → Import).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveKml,
                    enabled = mappedCount > 0,
                    modifier = Modifier.testTag("export_kml_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save .KML")
                }

                OutlinedButton(
                    onClick = onSaveCsv,
                    enabled = mappedCount > 0,
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save .CSV")
                }

                OutlinedButton(
                    onClick = { onShareFile(true) },
                    enabled = mappedCount > 0,
                    modifier = Modifier.testTag("share_kml_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share KML")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WifiAccessPointCard(
    ap: WifiAccessPoint,
    onOpenInMaps: () -> Unit,
    onDelete: () -> Unit
) {
    val signalColor = when {
        ap.rssiDbm >= -60 -> MaterialTheme.colorScheme.tertiary
        ap.rssiDbm >= -75 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    val secColor = if (ap.isOpenNetwork) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("wifi_ap_card_${ap.bssid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(signalColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = "Wi-Fi signal",
                        tint = signalColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ap.ssid,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ap.bssid} • ${ap.manufacturer}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MonoTagChip(text = "${ap.rssiDbm} dBm", accentColor = signalColor)
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove AP",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MonoTagChip(ap.securityLabel, secColor)
                MonoTagChip("${ap.bandLabel} • Ch ${ap.channel}", MaterialTheme.colorScheme.primary)
                MonoTagChip(ap.channelWidthLabel, MaterialTheme.colorScheme.onSurfaceVariant)
                if (ap.seenCount > 1) {
                    MonoTagChip("Seen ×${ap.seenCount}", MaterialTheme.colorScheme.secondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ap.hasGps) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "GPS coordinates",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%.5f, %.5f (±%.0fm)",
                                    ap.latitude,
                                    ap.longitude,
                                    ap.accuracyMeters ?: 0f
                                ),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    TextButton(
                        onClick = onOpenInMaps,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Map", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "No GPS fix recorded for this sighting",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
