package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DiscoveredDevice
import com.example.model.NetworkInterfaceInfo
import com.example.model.VulnerabilityFinding
import com.example.model.VulnerabilitySeverity
import com.example.ui.components.KeyValueMetricRow
import com.example.ui.components.MonoTagChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.severityColor
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MediumOrange

@Composable
fun SecurityAuditScreen(
    devices: List<DiscoveredDevice>,
    interfaces: List<NetworkInterfaceInfo>,
    onDeviceClick: (String) -> Unit
) {
    val allFindings = remember(devices) {
        devices.flatMap { it.vulnerabilities }.sortedBy { it.severity.ordinal }
    }
    var selectedSeverity by remember { mutableStateOf<VulnerabilitySeverity?>(null) }

    val filteredFindings = remember(allFindings, selectedSeverity) {
        if (selectedSeverity == null) allFindings
        else allFindings.filter { it.severity == selectedSeverity }
    }

    val criticalCount = allFindings.count { it.severity == VulnerabilitySeverity.CRITICAL }
    val highCount = allFindings.count { it.severity == VulnerabilitySeverity.HIGH }
    val mediumCount = allFindings.count { it.severity == VulnerabilitySeverity.MEDIUM }
    val lowCount = allFindings.count { it.severity == VulnerabilitySeverity.LOW }

    val postureScore = remember(devices, allFindings) {
        if (devices.isEmpty()) 100
        else {
            val avg = devices.map { it.securityScore }.average().toInt()
            avg.coerceIn(0, 100)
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
                SecurityPostureCard(
                    score = postureScore,
                    totalDevices = devices.size,
                    criticalCount = criticalCount,
                    highCount = highCount,
                    mediumCount = mediumCount,
                    lowCount = lowCount
                )
            }

            // VLAN & Segmentation Overview
            item {
                SectionHeader(
                    title = "VLAN & Topology Segmentation",
                    subtitle = "Detected 802.1Q interfaces, wired links, and broadcast domains"
                )
            }

            if (interfaces.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "No active network interfaces detected. Connect Wi-Fi or a USB-to-Ethernet adapter to inspect VLANs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(interfaces, key = { it.interfaceName }) { iface ->
                    VlanTopologyCard(iface)
                }
            }

            // Vulnerability Findings Header & Filter
            item {
                SectionHeader(
                    title = "Vulnerability Findings (${allFindings.size})",
                    subtitle = "Tap any finding to inspect the affected device and remediation steps"
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedSeverity == null,
                        onClick = { selectedSeverity = null },
                        label = { Text("All (${allFindings.size})") }
                    )
                    listOf(
                        VulnerabilitySeverity.CRITICAL,
                        VulnerabilitySeverity.HIGH,
                        VulnerabilitySeverity.MEDIUM,
                        VulnerabilitySeverity.LOW
                    ).forEach { sev ->
                        val count = allFindings.count { it.severity == sev }
                        FilterChip(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = sev },
                            label = { Text("${sev.label} ($count)") }
                        )
                    }
                }
            }

            if (devices.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Run a network scan from the Scan tab to audit open ports, exposed services, and device vulnerabilities.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filteredFindings.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Clean audit",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "No vulnerabilities match this filter across ${devices.size} discovered devices.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                items(filteredFindings, key = { it.id }) { finding ->
                    AuditFindingRowCard(
                        finding = finding,
                        onClick = { onDeviceClick(finding.deviceIp) }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SecurityPostureCard(
    score: Int,
    totalDevices: Int,
    criticalCount: Int,
    highCount: Int,
    mediumCount: Int,
    lowCount: Int
) {
    val ringColor = when {
        score >= 85 -> MaterialTheme.colorScheme.tertiary
        score >= 60 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(92.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = (score / 100f) * 360f,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$score",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ringColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SCORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Network Security Posture",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (totalDevices == 0) "Awaiting network scan" else "Audited $totalDevices hosts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeverityMiniPill("CRIT", criticalCount, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    SeverityMiniPill("HIGH", highCount, MediumOrange, Modifier.weight(1f))
                    SeverityMiniPill("MED", mediumCount, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    SeverityMiniPill("LOW", lowCount, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SeverityMiniPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            Text(
                text = "$count",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.titleSmall,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
    }
}

@Composable
private fun VlanTopologyCard(iface: NetworkInterfaceInfo) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lan,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = iface.displayName,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                MonoTagChip(
                    text = iface.vlanId?.let { "802.1Q VLAN $it" } ?: "ACCESS / UNTAGGED",
                    accentColor = if (iface.vlanId != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            KeyValueMetricRow("Subnet CIDR", iface.cidr)
            KeyValueMetricRow("Subnet Mask", iface.subnetMask)
            KeyValueMetricRow("Gateway", iface.gatewayIp ?: "Isolated L2 segment")
            KeyValueMetricRow("MTU / Parent", "${iface.mtu} bytes${iface.parentInterface?.let { " • $it" } ?: ""}")
        }
    }
}

@Composable
private fun AuditFindingRowCard(
    finding: VulnerabilityFinding,
    onClick: () -> Unit
) {
    val accent = severityColor(finding.severity)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_finding_${finding.id}")
            .clickable(onClick = onClick)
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
                Text(
                    text = finding.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                MonoTagChip(text = finding.severity.label.uppercase(), accentColor = accent)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoTagChip(text = "${finding.deviceName} (${finding.deviceIp})", accentColor = MaterialTheme.colorScheme.primary)
                if (finding.affectedPort != null) {
                    MonoTagChip(text = "TCP/${finding.affectedPort}", accentColor = accent)
                }
            }
            Text(
                text = finding.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Fix: ${finding.remediation}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
