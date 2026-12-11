package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.DiscoveredDevice
import com.example.model.InterfaceTransport
import com.example.model.NetworkInterfaceInfo
import com.example.model.ScanProgress
import com.example.model.UsbEthernetAdapter
import com.example.ui.components.KeyValueMetricRow
import com.example.ui.components.MonoTagChip
import com.example.ui.components.SeverityBadge
import com.example.ui.components.categoryIcon
import com.example.ui.components.severityColor
import com.example.ui.components.transportIcon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.DeviceFilter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerScreen(
    interfaces: List<NetworkInterfaceInfo>,
    selectedInterface: NetworkInterfaceInfo?,
    usbAdapters: List<UsbEthernetAdapter>,
    devices: List<DiscoveredDevice>,
    totalDiscoveredCount: Int,
    scanProgress: ScanProgress,
    searchQuery: String,
    selectedFilter: DeviceFilter,
    deepPortAudit: Boolean,
    loadedSnapshotLabel: String?,
    onRefreshInterfaces: () -> Unit,
    onSelectInterface: (String) -> Unit,
    onRequestUsbPermission: (Int) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onToggleDeepAudit: (Boolean) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (DeviceFilter) -> Unit,
    onDeviceClick: (DiscoveredDevice) -> Unit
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
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPerm = granted
        if (granted) onRefreshInterfaces()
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Dashboard Header
            item {
                NetworkHeroBanner(
                    selectedInterface = selectedInterface,
                    loadedSnapshotLabel = loadedSnapshotLabel,
                    deviceCount = totalDiscoveredCount,
                    vulnCount = devices.sumOf { it.vulnerabilities.size },
                    onRefreshInterfaces = onRefreshInterfaces
                )
            }

            // Interface Selector Chips (USB Ethernet, VLAN, Wi-Fi)
            if (interfaces.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ACTIVE INTERFACES & VLANS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            interfaces.forEach { iface ->
                                val selected = iface.interfaceName == selectedInterface?.interfaceName
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectInterface(iface.interfaceName) },
                                    modifier = Modifier.testTag("iface_chip_${iface.interfaceName}"),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = transportIcon(iface.transport),
                                            contentDescription = iface.transport.label,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        val vlanText = iface.vlanId?.let { " • VLAN $it" } ?: ""
                                        Text(
                                            text = "${iface.interfaceName}$vlanText",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Selected Interface & USB-to-Ethernet Hardware Status Card
            item {
                UsbAndInterfaceCard(
                    selectedInterface = selectedInterface,
                    usbAdapters = usbAdapters,
                    hasLocationPerm = hasLocationPerm,
                    onRequestUsbPermission = onRequestUsbPermission,
                    onRequestLocation = {
                        locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    onRefreshInterfaces = onRefreshInterfaces
                )
            }

            // Scan Control Card
            item {
                ScanControlCard(
                    selectedInterface = selectedInterface,
                    scanProgress = scanProgress,
                    deepPortAudit = deepPortAudit,
                    onToggleDeepAudit = onToggleDeepAudit,
                    onStartScan = onStartScan,
                    onStopScan = onStopScan
                )
            }

            // Search & Filter Bar (visible when devices exist or scanning)
            if (totalDiscoveredCount > 0 || searchQuery.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_search_input"),
                            placeholder = {
                                Text("Filter by IP, MAC, vendor, or port (e.g. 445)")
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = "Search devices")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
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
                            DeviceFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { onSelectFilter(filter) },
                                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                                    label = { Text(filter.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Empty State
            if (devices.isEmpty() && !scanProgress.isScanning) {
                item {
                    EmptyDevicesCard(
                        hasEthernet = interfaces.any {
                            it.transport == InterfaceTransport.USB_ETHERNET ||
                                it.transport == InterfaceTransport.VLAN
                        } || usbAdapters.any { it.isEthernetCandidate },
                        hasSelectedInterface = selectedInterface != null,
                        onStartScan = onStartScan
                    )
                }
            }

            // Discovered Devices List
            items(devices, key = { it.ipAddress }) { device ->
                DiscoveredDeviceCard(
                    device = device,
                    onClick = { onDeviceClick(device) }
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun NetworkHeroBanner(
    selectedInterface: NetworkInterfaceInfo?,
    loadedSnapshotLabel: String?,
    deviceCount: Int,
    vulnCount: Int,
    onRefreshInterfaces: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_network_hero_1796998340327),
                contentDescription = "Network topology hero visual",
                contentScale = ContentScale.Crop,
                alpha = 0.35f,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(22.dp))
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MonoTagChip(
                                text = loadedSnapshotLabel ?: (selectedInterface?.transport?.label ?: "NO LINK"),
                                accentColor = when (selectedInterface?.transport) {
                                    InterfaceTransport.USB_ETHERNET, InterfaceTransport.VLAN ->
                                        MaterialTheme.colorScheme.secondary
                                    InterfaceTransport.WIFI -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (selectedInterface?.vlanId != null) {
                                Spacer(Modifier.width(6.dp))
                                MonoTagChip(
                                    text = "VLAN ${selectedInterface.vlanId}",
                                    accentColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = selectedInterface?.displayName ?: "No Active Network Interface",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onRefreshInterfaces,
                        modifier = Modifier.testTag("refresh_interfaces_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_interfaces),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroStatPill(
                        label = "SUBNET",
                        value = selectedInterface?.cidr ?: "—",
                        modifier = Modifier.weight(1.3f)
                    )
                    HeroStatPill(
                        label = "HOSTS",
                        value = "$deviceCount",
                        modifier = Modifier.weight(0.7f)
                    )
                    HeroStatPill(
                        label = "ALERTS",
                        value = "$vulnCount",
                        accent = if (vulnCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UsbAndInterfaceCard(
    selectedInterface: NetworkInterfaceInfo?,
    usbAdapters: List<UsbEthernetAdapter>,
    hasLocationPerm: Boolean,
    onRequestUsbPermission: (Int) -> Unit,
    onRequestLocation: () -> Unit,
    onRefreshInterfaces: () -> Unit
) {
    val ethAdapter = usbAdapters.firstOrNull { it.isEthernetCandidate } ?: usbAdapters.firstOrNull()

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (ethAdapter != null) Icons.Rounded.Usb else Icons.Rounded.Lan,
                        contentDescription = "USB Ethernet Hardware",
                        tint = if (ethAdapter != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (ethAdapter != null) "USB-to-Ethernet Hardware" else "Interface & VLAN Telemetry",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (selectedInterface?.linkSpeedMbps != null) {
                    MonoTagChip(
                        text = "${selectedInterface.linkSpeedMbps} Mbps",
                        accentColor = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            if (ethAdapter != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ethAdapter.productName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${ethAdapter.chipsetVendor} • VID:PID ${ethAdapter.vidPidHex}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!ethAdapter.hasPermission) {
                                OutlinedButton(
                                    onClick = { onRequestUsbPermission(ethAdapter.deviceId) },
                                    modifier = Modifier.testTag("usb_permission_button"),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(stringResource(R.string.action_grant_usb), style = MaterialTheme.typography.labelSmall)
                                }
                            } else {
                                MonoTagChip("USB READY", MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "No USB-Ethernet adapter detected on OTG port. Plug in a USB-C/OTG RJ45 dongle to scan wired switches & VLANs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedInterface != null) {
                KeyValueMetricRow("Local IPv4", "${selectedInterface.ipAddress} /${selectedInterface.prefixLength}")
                KeyValueMetricRow("Gateway", selectedInterface.gatewayIp ?: "No default gateway")
                KeyValueMetricRow("Local MAC", selectedInterface.macAddress ?: "Unavailable")
                KeyValueMetricRow(
                    "802.1Q VLAN / MTU",
                    valString(selectedInterface.vlanId, selectedInterface.mtu)
                )
                if (selectedInterface.dnsServers.isNotEmpty()) {
                    KeyValueMetricRow("DNS Servers", selectedInterface.dnsServers.joinToString(", "))
                }
                if (selectedInterface.transport == InterfaceTransport.WIFI && selectedInterface.ssid == null && !hasLocationPerm) {
                    OutlinedButton(
                        onClick = onRequestLocation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wifi_ssid_permission_button")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Grant Location to Show Wi-Fi SSID (Optional)")
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onRefreshInterfaces,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Re-scan Network & USB Bus")
                }
            }
        }
    }
}

private fun valString(vlanId: Int?, mtu: Int): String {
    return if (vlanId != null) {
        "VLAN ID $vlanId • MTU $mtu"
    } else {
        "Untagged / Access • MTU $mtu"
    }
}

@Composable
private fun ScanControlCard(
    selectedInterface: NetworkInterfaceInfo?,
    scanProgress: ScanProgress,
    deepPortAudit: Boolean,
    onToggleDeepAudit: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deep Port & Vulnerability Audit",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Probes 38 TCP service ports, banners & CVE risks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = deepPortAudit,
                    onCheckedChange = onToggleDeepAudit,
                    enabled = !scanProgress.isScanning,
                    modifier = Modifier.testTag("deep_audit_switch")
                )
            }

            AnimatedVisibility(visible = scanProgress.isScanning || scanProgress.totalHosts > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = scanProgress.phase,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${scanProgress.scannedHosts}/${scanProgress.totalHosts} IPs",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { scanProgress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            if (scanProgress.isScanning) {
                Button(
                    onClick = onStopScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("stop_scan_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_stop_scan))
                }
            } else {
                Button(
                    onClick = onStartScan,
                    enabled = selectedInterface != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_scan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedInterface != null) {
                            "Scan ${selectedInterface.cidr} (${selectedInterface.interfaceName})"
                        } else {
                            stringResource(R.string.action_scan_network)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDevicesCard(
    hasEthernet: Boolean,
    hasSelectedInterface: Boolean,
    onStartScan: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_usb_ethernet_empty_1796998341798),
                contentDescription = "USB-C to Ethernet adapter diagram",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Text(
                text = if (hasEthernet) "Wired Adapter Ready to Scan" else stringResource(R.string.empty_devices_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.empty_devices_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasSelectedInterface) {
                OutlinedButton(
                    onClick = onStartScan,
                    modifier = Modifier.testTag("empty_state_scan_button")
                ) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Launch Subnet Discovery")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveredDeviceCard(
    device: DiscoveredDevice,
    onClick: () -> Unit
) {
    val accent = when {
        device.vulnerabilities.any { it.severity.ordinal <= 1 } -> severityColor(device.highestSeverity!!)
        device.isGateway -> MaterialTheme.colorScheme.secondary
        device.isLocalDevice -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_${device.ipAddress}")
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(device.category),
                        contentDescription = device.category.label,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = device.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (device.isGateway) {
                            MonoTagChip("GW", MaterialTheme.colorScheme.secondary)
                        }
                        if (device.isLocalDevice) {
                            MonoTagChip("THIS", MaterialTheme.colorScheme.tertiary)
                        }
                        if (device.vlanId != null) {
                            MonoTagChip("V${device.vlanId}", MaterialTheme.colorScheme.primary)
                        }
                    }

                    Text(
                        text = device.manufacturer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SeverityBadge(
                    severity = device.highestSeverity,
                    vulnCount = device.vulnerabilities.size
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = device.ipAddress,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = device.macAddress ?: (device.macStatusNote ?: "MAC N/A"),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (device.rttMs != null) {
                        MonoTagChip(
                            text = "${device.rttMs} ms",
                            accentColor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "View device details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (device.openPorts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    device.openPorts.take(5).forEach { p ->
                        val pColor = if (p.riskLevel.ordinal <= 2) {
                            severityColor(p.riskLevel)
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        MonoTagChip(text = "${p.port} ${p.serviceName}", accentColor = pColor)
                    }
                    if (device.openPorts.size > 5) {
                        MonoTagChip(
                            text = "+${device.openPorts.size - 5} ports",
                            accentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
