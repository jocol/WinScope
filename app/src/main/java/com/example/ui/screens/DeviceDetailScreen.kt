package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DiscoveredDevice
import com.example.model.OpenPortInfo
import com.example.model.PingEntry
import com.example.model.VulnerabilityFinding
import com.example.network.NetworkScannerEngine
import com.example.ui.components.KeyValueMetricRow
import com.example.ui.components.MonoTagChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.SeverityBadge
import com.example.ui.components.categoryIcon
import com.example.ui.components.severityColor
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceDetailScreen(
    device: DiscoveredDevice?,
    pingEntries: List<PingEntry>,
    isPinging: Boolean,
    isDeepScanning: Boolean,
    onBack: () -> Unit,
    onSaveAliasAndNotes: (DiscoveredDevice, String, String) -> Unit,
    onRescanPorts: (String, List<Int>) -> Unit,
    onStartPing: (String) -> Unit,
    onStopPing: () -> Unit,
    onWakeOnLan: (DiscoveredDevice) -> Unit
) {
    BackHandler { onBack() }

    if (device == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Device Not Found") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Device is no longer in the active scan list.")
            }
        }
        return
    }

    var aliasInput by remember(device.ipAddress, device.customAlias) {
        mutableStateOf(device.customAlias ?: "")
    }
    var notesInput by remember(device.ipAddress, device.customNotes) {
        mutableStateOf(device.customNotes ?: "")
    }
    var customPortInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = device.displayTitle,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = device.ipAddress,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to devices")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Device Identity & Hardware Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = categoryIcon(device.category),
                                            contentDescription = device.category.label,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = device.manufacturer,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = device.category.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                SeverityBadge(
                                    severity = device.highestSeverity,
                                    vulnCount = device.vulnerabilities.size
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            KeyValueMetricRow("IPv4 Address", device.ipAddress)
                            device.ipv6Address?.let { KeyValueMetricRow("IPv6 Address", it) }
                            KeyValueMetricRow(
                                "MAC Address",
                                device.macAddress ?: (device.macStatusNote ?: "Unavailable")
                            )
                            device.ouiPrefix?.let { KeyValueMetricRow("IEEE OUI Prefix", it) }
                            KeyValueMetricRow("Hostname (DNS)", device.hostname ?: "Not resolved")
                            device.netbiosName?.let { KeyValueMetricRow("NetBIOS Name", it) }
                            KeyValueMetricRow(
                                "Interface / VLAN",
                                if (device.vlanId != null) "${device.interfaceName} (VLAN ${device.vlanId})"
                                else device.interfaceName.ifEmpty { "Unknown" }
                            )
                            KeyValueMetricRow("Round-Trip Time", device.rttMs?.let { "$it ms" } ?: "TCP-only")
                            KeyValueMetricRow(
                                "Security Score",
                                "${device.securityScore}/100",
                                valueColor = if (device.securityScore >= 85) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Quick Diagnostic Actions
                item {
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
                            Text("Active Probes & Controls", style = MaterialTheme.typography.titleMedium)

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isPinging) onStopPing() else onStartPing(device.ipAddress)
                                    },
                                    modifier = Modifier.testTag("detail_ping_button")
                                ) {
                                    Icon(Icons.Rounded.NetworkPing, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPinging) "Stop Ping" else "Live Ping")
                                }

                                OutlinedButton(
                                    onClick = {
                                        onRescanPorts(device.ipAddress, NetworkScannerEngine.COMMON_AUDIT_PORTS)
                                    },
                                    enabled = !isDeepScanning,
                                    modifier = Modifier.testTag("detail_rescan_ports_button")
                                ) {
                                    if (isDeepScanning) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text("Re-Audit Ports")
                                }

                                if (device.macAddress != null) {
                                    OutlinedButton(
                                        onClick = { onWakeOnLan(device) },
                                        modifier = Modifier.testTag("detail_wol_button")
                                    ) {
                                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Wake-on-LAN")
                                    }
                                }
                            }

                            // Custom Port Probe Row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customPortInput,
                                    onValueChange = { customPortInput = it },
                                    label = { Text("Custom ports (e.g. 22,8080 or 1-1024)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_port_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        val parsed = parsePortsInput(customPortInput)
                                        if (parsed.isNotEmpty()) {
                                            onRescanPorts(device.ipAddress, parsed)
                                        }
                                    },
                                    enabled = !isDeepScanning && customPortInput.isNotBlank(),
                                    modifier = Modifier.testTag("custom_port_scan_button")
                                ) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = "Scan custom ports")
                                }
                            }

                            // Live Ping Output
                            if (pingEntries.isNotEmpty() && pingEntries.first().target == device.ipAddress) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "Ping Telemetry (${pingEntries.count { it.success }}/${pingEntries.size} ok)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        pingEntries.forEach { entry ->
                                            Text(
                                                text = if (entry.success) {
                                                    "seq=${entry.sequence}  ${entry.method}  time=${entry.rttMs} ms"
                                                } else {
                                                    "seq=${entry.sequence}  timeout"
                                                },
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (entry.success) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Vulnerabilities Section
                item {
                    SectionHeader(
                        title = "Security Vulnerabilities (${device.vulnerabilities.size})",
                        subtitle = "Port exposures, unencrypted management & protocol risks"
                    )
                }

                if (device.vulnerabilities.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "No high-risk exposures",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "No risky open services detected across probed TCP ports.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    items(device.vulnerabilities, key = { it.id }) { vuln ->
                        VulnerabilityDetailCard(vuln)
                    }
                }

                // Open Ports & Service Banners
                item {
                    SectionHeader(
                        title = "Open TCP Ports (${device.openPorts.size})",
                        subtitle = "Active listening sockets & service banners"
                    )
                }

                if (device.openPorts.isEmpty()) {
                    item {
                        Text(
                            text = "No open ports detected in the current probe set. Tap 'Re-Audit Ports' or enter a custom range above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(device.openPorts, key = { it.port }) { portInfo ->
                        OpenPortCard(portInfo)
                    }
                }

                // Custom Label & Admin Notes
                item {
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Asset Label & Admin Notes", style = MaterialTheme.typography.titleMedium)
                            }
                            OutlinedTextField(
                                value = aliasInput,
                                onValueChange = { aliasInput = it },
                                label = { Text("Custom Device Name (e.g. Core Switch Rack B)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("device_alias_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = { notesInput = it },
                                label = { Text("Rack / VLAN / Port Patch Notes") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("device_notes_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = { onSaveAliasAndNotes(device, aliasInput, notesInput) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_device_notes_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Asset Metadata")
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
fun OpenPortCard(portInfo: OpenPortInfo) {
    val color = severityColor(portInfo.riskLevel)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonoTagChip(text = "${portInfo.port}/${portInfo.protocol}", accentColor = color)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = portInfo.serviceName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                MonoTagChip(text = portInfo.riskLevel.label.uppercase(), accentColor = color)
            }
            if (portInfo.description.isNotBlank()) {
                Text(
                    text = portInfo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!portInfo.banner.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = portInfo.banner,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VulnerabilityDetailCard(vuln: VulnerabilityFinding) {
    val accent = severityColor(vuln.severity)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = vuln.severity.label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = vuln.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(8.dp))
                MonoTagChip(text = vuln.severity.label.uppercase(), accentColor = accent)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoTagChip(text = vuln.cveOrCwe, accentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                if (vuln.affectedPort != null) {
                    MonoTagChip(text = "TCP/${vuln.affectedPort} (${vuln.affectedService})", accentColor = accent)
                }
            }

            Text(
                text = vuln.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Remediation",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Remediation: ${vuln.remediation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

fun parsePortsInput(raw: String): List<Int> {
    val ports = mutableSetOf<Int>()
    raw.split(",", " ").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
        if ("-" in token) {
            val parts = token.split("-")
            val start = parts.getOrNull(0)?.toIntOrNull()
            val end = parts.getOrNull(1)?.toIntOrNull()
            if (start != null && end != null && start in 1..65535 && end in start..65535) {
                val cappedEnd = (start + 1024).coerceAtMost(end)
                for (p in start..cappedEnd) ports.add(p)
            }
        } else {
            token.toIntOrNull()?.takeIf { it in 1..65535 }?.let { ports.add(it) }
        }
    }
    return ports.toList().sorted()
}
