package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.NetworkInterfaceInfo
import com.example.model.OpenPortInfo
import com.example.model.PingEntry
import com.example.model.UsbEthernetAdapter
import com.example.network.NetworkScannerEngine
import com.example.network.UsbEthernetMonitor
import com.example.ui.components.KeyValueMetricRow
import com.example.ui.components.MonoTagChip
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFamily

private enum class ToolMode(val label: String) {
    PING("Ping"),
    PORT_SCAN("Port Scan"),
    USB_VLAN("USB & VLANs"),
    DNS_CIDR("DNS & CIDR")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    selectedInterface: NetworkInterfaceInfo?,
    interfaces: List<NetworkInterfaceInfo>,
    usbAdapters: List<UsbEthernetAdapter>,
    pingEntries: List<PingEntry>,
    isPinging: Boolean,
    toolPortResults: List<OpenPortInfo>,
    isToolScanningPorts: Boolean,
    dnsResults: List<String>,
    onStartPing: (String) -> Unit,
    onStopPing: () -> Unit,
    onRunPortScan: (String, List<Int>) -> Unit,
    onLookupDns: (String) -> Unit,
    onRequestUsbPermission: (Int) -> Unit,
    onRefreshInterfaces: () -> Unit
) {
    var mode by remember { mutableStateOf(ToolMode.PING) }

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
                    title = "Network Diagnostics Toolkit",
                    subtitle = "Ping, TCP port scanner, USB Ethernet & VLAN inspector, DNS/CIDR"
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolMode.entries.forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            onClick = { mode = item },
                            modifier = Modifier.testTag("tool_tab_${item.name.lowercase()}"),
                            label = { Text(item.label) }
                        )
                    }
                }
            }

            when (mode) {
                ToolMode.PING -> {
                    item {
                        PingToolCard(
                            selectedInterface = selectedInterface,
                            pingEntries = pingEntries,
                            isPinging = isPinging,
                            onStartPing = onStartPing,
                            onStopPing = onStopPing
                        )
                    }
                }

                ToolMode.PORT_SCAN -> {
                    item {
                        PortScannerToolCard(
                            selectedInterface = selectedInterface,
                            results = toolPortResults,
                            isScanning = isToolScanningPorts,
                            onRunPortScan = onRunPortScan
                        )
                    }
                }

                ToolMode.USB_VLAN -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("USB Bus & Hardware Adapters (${usbAdapters.size})", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = onRefreshInterfaces) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh")
                            }
                        }
                    }

                    if (usbAdapters.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Usb, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "No USB devices attached. Connect a USB-C / OTG Ethernet adapter to inspect VID/PID and CDC descriptors.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(usbAdapters, key = { it.deviceId }) { adapter ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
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
                                        Text(adapter.productName, style = MaterialTheme.typography.titleSmall)
                                        MonoTagChip(
                                            text = if (adapter.isEthernetCandidate) "ETHERNET NIC" else "USB DEVICE",
                                            accentColor = if (adapter.isEthernetCandidate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    KeyValueMetricRow("Chipset / Vendor", adapter.chipsetVendor, monoValue = false)
                                    KeyValueMetricRow("USB VID:PID", adapter.vidPidHex)
                                    KeyValueMetricRow("System Path", adapter.systemName)
                                    KeyValueMetricRow("USB Interfaces", "${adapter.interfaceCount} (${adapter.usbClassSummary})", monoValue = false)
                                    if (!adapter.hasPermission) {
                                        OutlinedButton(
                                            onClick = { onRequestUsbPermission(adapter.deviceId) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Request USB Hardware Permission")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Kernel Network Interfaces & 802.1Q VLANs (${interfaces.size})", style = MaterialTheme.typography.titleMedium)
                    }

                    items(interfaces, key = { it.interfaceName }) { iface ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(iface.interfaceName, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.titleSmall)
                                    MonoTagChip(iface.transport.label, MaterialTheme.colorScheme.primary)
                                }
                                KeyValueMetricRow("IPv4 / CIDR", iface.cidr)
                                KeyValueMetricRow("Local IP", iface.ipAddress)
                                KeyValueMetricRow("Hardware MAC", iface.macAddress ?: "Restricted / N/A")
                                KeyValueMetricRow("VLAN Tag", iface.vlanId?.let { "VLAN $it (${iface.parentInterface})" } ?: "None / Untagged")
                                KeyValueMetricRow("MTU", "${iface.mtu} bytes")
                                KeyValueMetricRow("Gateway", iface.gatewayIp ?: "None")
                            }
                        }
                    }
                }

                ToolMode.DNS_CIDR -> {
                    item {
                        DnsAndCidrToolCard(
                            selectedInterface = selectedInterface,
                            dnsResults = dnsResults,
                            onLookupDns = onLookupDns
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PingToolCard(
    selectedInterface: NetworkInterfaceInfo?,
    pingEntries: List<PingEntry>,
    isPinging: Boolean,
    onStartPing: (String) -> Unit,
    onStopPing: () -> Unit
) {
    var target by remember(selectedInterface?.gatewayIp) {
        mutableStateOf(selectedInterface?.gatewayIp ?: "192.168.1.1")
    }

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
                Icon(Icons.Rounded.NetworkPing, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("ICMP / TCP Latency Probe", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                label = { Text("Target IP or Hostname") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_ping_input"),
                shape = RoundedCornerShape(12.dp)
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedInterface?.gatewayIp?.let { gw ->
                    MonoTagChip(text = "Gateway $gw", accentColor = MaterialTheme.colorScheme.secondary)
                }
                selectedInterface?.dnsServers?.firstOrNull()?.let { dns ->
                    MonoTagChip(text = "DNS $dns", accentColor = MaterialTheme.colorScheme.primary)
                }
            }

            Button(
                onClick = { if (isPinging) onStopPing() else onStartPing(target) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_ping_button")
            ) {
                Text(if (isPinging) "Stop Ping" else "Start 8-Packet Ping")
            }

            if (pingEntries.isNotEmpty()) {
                val rtts = pingEntries.mapNotNull { it.rttMs }
                val lossPct = ((pingEntries.count { !it.success } * 100f) / pingEntries.size).toInt()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MonoTagChip("Loss: $lossPct%", if (lossPct == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                    if (rtts.isNotEmpty()) {
                        MonoTagChip("Avg: ${rtts.average().toInt()} ms", MaterialTheme.colorScheme.primary)
                        MonoTagChip("Max: ${rtts.max()} ms", MaterialTheme.colorScheme.secondary)
                    }
                }

                // Live RTT sparkline Canvas
                if (rtts.size >= 2) {
                    val lineColor = MaterialTheme.colorScheme.primary
                    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        val maxRtt = (rtts.maxOrNull() ?: 10).coerceAtLeast(5).toFloat()
                        drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                        val path = Path()
                        rtts.forEachIndexed { idx, value ->
                            val x = if (rtts.size == 1) 0f else (idx.toFloat() / (rtts.size - 1)) * size.width
                            val y = size.height - ((value / maxRtt) * (size.height * 0.85f)) - 4.dp.toPx()
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        pingEntries.forEach { entry ->
                            Text(
                                text = if (entry.success) {
                                    "#${entry.sequence} ${entry.target} via ${entry.method}: ${entry.rttMs} ms"
                                } else {
                                    "#${entry.sequence} ${entry.target}: request timed out"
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortScannerToolCard(
    selectedInterface: NetworkInterfaceInfo?,
    results: List<OpenPortInfo>,
    isScanning: Boolean,
    onRunPortScan: (String, List<Int>) -> Unit
) {
    var targetIp by remember(selectedInterface?.gatewayIp) {
        mutableStateOf(selectedInterface?.gatewayIp ?: "192.168.1.1")
    }
    var customRange by remember { mutableStateOf("21,22,23,53,80,443,445,554,3389,8080,9100") }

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
                Icon(Icons.Rounded.Radar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Single-Host TCP Port Scanner", style = MaterialTheme.typography.titleMedium)
            }

            OutlinedTextField(
                value = targetIp,
                onValueChange = { targetIp = it },
                label = { Text("Target Host IP") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = customRange,
                onValueChange = { customRange = it },
                label = { Text("Ports or Range (e.g. 1-1024 or 22,80,443)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    customRange = NetworkScannerEngine.COMMON_AUDIT_PORTS.joinToString(",")
                }) {
                    Text("Common 38")
                }
                OutlinedButton(onClick = { customRange = "22,23,80,161,443,830,8080,8443" }) {
                    Text("Switch / Router")
                }
                OutlinedButton(onClick = { customRange = "1-1024" }) {
                    Text("Well-Known 1-1024")
                }
            }

            Button(
                onClick = {
                    val ports = parsePortsInput(customRange)
                    if (ports.isNotEmpty()) onRunPortScan(targetIp, ports)
                },
                enabled = !isScanning && targetIp.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tool_port_scan_button")
            ) {
                if (isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Probing Ports...")
                } else {
                    Text("Scan TCP Ports")
                }
            }

            if (results.isNotEmpty()) {
                Text("Open Ports (${results.size})", style = MaterialTheme.typography.titleSmall)
                results.forEach { portInfo ->
                    OpenPortCard(portInfo)
                }
            }
        }
    }
}

@Composable
private fun DnsAndCidrToolCard(
    selectedInterface: NetworkInterfaceInfo?,
    dnsResults: List<String>,
    onLookupDns: (String) -> Unit
) {
    var hostInput by remember { mutableStateOf("gateway.local") }
    var cidrIp by remember(selectedInterface?.ipAddress) {
        mutableStateOf(selectedInterface?.ipAddress ?: "192.168.10.42")
    }
    var cidrPrefix by remember(selectedInterface?.prefixLength) {
        mutableIntStateOf(selectedInterface?.prefixLength ?: 24)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("DNS Resolver", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("Hostname or IP for lookup") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = { onLookupDns(hostInput) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Resolve DNS")
                }
                if (dnsResults.isNotEmpty()) {
                    dnsResults.forEach { addr ->
                        MonoTagChip(addr, MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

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
                    Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("CIDR Subnet Calculator", style = MaterialTheme.typography.titleMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cidrIp,
                        onValueChange = { cidrIp = it },
                        label = { Text("IPv4 Address") },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = cidrPrefix.toString(),
                        onValueChange = { v -> v.toIntOrNull()?.let { cidrPrefix = it.coerceIn(1, 32) } },
                        label = { Text("Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                val netAddr = UsbEthernetMonitor.networkAddress(cidrIp, cidrPrefix)
                val bcastAddr = UsbEthernetMonitor.broadcastAddress(cidrIp, cidrPrefix)
                val mask = UsbEthernetMonitor.prefixToNetmask(cidrPrefix)
                val usableHosts = if (cidrPrefix >= 31) 0L else (1L shl (32 - cidrPrefix)) - 2L
                KeyValueMetricRow("Network ID", "$netAddr/$cidrPrefix")
                KeyValueMetricRow("Subnet Mask", mask)
                KeyValueMetricRow("Broadcast", bcastAddr)
                KeyValueMetricRow("Usable Hosts", "$usableHosts")
            }
        }
    }
}
