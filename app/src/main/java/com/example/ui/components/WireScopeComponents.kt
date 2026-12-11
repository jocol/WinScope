package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeviceUnknown
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DeviceCategory
import com.example.model.InterfaceTransport
import com.example.model.VulnerabilitySeverity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MediumOrange

fun categoryIcon(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.ROUTER_GATEWAY -> Icons.Rounded.Router
    DeviceCategory.SWITCH_AP -> Icons.Rounded.Hub
    DeviceCategory.SERVER_NAS -> Icons.Rounded.Storage
    DeviceCategory.WORKSTATION -> Icons.Rounded.Computer
    DeviceCategory.MOBILE -> Icons.Rounded.Smartphone
    DeviceCategory.PRINTER -> Icons.Rounded.Print
    DeviceCategory.CAMERA_IOT -> Icons.Rounded.CameraAlt
    DeviceCategory.SMART_TV -> Icons.Rounded.Tv
    DeviceCategory.UNKNOWN -> Icons.Rounded.DeviceUnknown
}

fun transportIcon(transport: InterfaceTransport): ImageVector = when (transport) {
    InterfaceTransport.USB_ETHERNET -> Icons.Rounded.Cable
    InterfaceTransport.VLAN -> Icons.Rounded.Lan
    InterfaceTransport.WIFI -> Icons.Rounded.Wifi
    else -> Icons.Rounded.Hub
}

@Composable
fun severityColor(severity: VulnerabilitySeverity): Color = when (severity) {
    VulnerabilitySeverity.CRITICAL -> MaterialTheme.colorScheme.error
    VulnerabilitySeverity.HIGH -> MediumOrange
    VulnerabilitySeverity.MEDIUM -> MaterialTheme.colorScheme.secondary
    VulnerabilitySeverity.LOW -> MaterialTheme.colorScheme.primary
    VulnerabilitySeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun SeverityBadge(
    severity: VulnerabilitySeverity?,
    vulnCount: Int,
    modifier: Modifier = Modifier
) {
    val bgColor: Color
    val fgColor: Color
    val label: String
    val icon: ImageVector

    if (severity == null || vulnCount == 0) {
        bgColor = MaterialTheme.colorScheme.tertiaryContainer
        fgColor = MaterialTheme.colorScheme.onTertiaryContainer
        label = "Secure"
        icon = Icons.Rounded.VerifiedUser
    } else {
        fgColor = severityColor(severity)
        bgColor = fgColor.copy(alpha = 0.16f)
        label = "$vulnCount ${severity.label}"
        icon = if (severity == VulnerabilitySeverity.CRITICAL || severity == VulnerabilitySeverity.HIGH) {
            Icons.Rounded.Warning
        } else {
            Icons.Rounded.Security
        }
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MonoTagChip(
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accentColor.copy(alpha = 0.12f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun KeyValueMetricRow(
    label: String,
    value: String,
    monoValue: Boolean = true,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontFamily = if (monoValue) JetBrainsMonoFamily else MaterialTheme.typography.bodyMedium.fontFamily,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Box(modifier = Modifier.padding(start = 8.dp)) {
                trailing()
            }
        }
    }
}
