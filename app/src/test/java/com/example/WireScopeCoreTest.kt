package com.example

import com.example.model.DeviceCategory
import com.example.model.OpenPortInfo
import com.example.model.VulnerabilitySeverity
import com.example.network.OuiDatabase
import com.example.network.UsbEthernetMonitor
import com.example.network.VulnerabilityAuditor
import com.example.ui.screens.parsePortsInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WireScopeCoreTest {

    @Test
    fun `oui lookup identifies networking and usb ethernet vendors`() {
        val ubnt = OuiDatabase.lookupOui("78:45:58:11:22:33")
        assertNotNull(ubnt)
        assertEquals("Ubiquiti Inc.", ubnt?.manufacturer)
        assertEquals(DeviceCategory.SWITCH_AP, ubnt?.suggestedCategory)

        val usbVendor = OuiDatabase.lookupUsbVendor(0x0BDA, null)
        assertTrue(usbVendor.contains("Realtek"))
    }

    @Test
    fun `vulnerability auditor flags telnet and smb exposures`() {
        val ports = listOf(
            OpenPortInfo(port = 23, serviceName = "Telnet", riskLevel = VulnerabilitySeverity.CRITICAL),
            OpenPortInfo(port = 445, serviceName = "SMB", riskLevel = VulnerabilitySeverity.HIGH),
            OpenPortInfo(port = 443, serviceName = "HTTPS", riskLevel = VulnerabilitySeverity.INFO)
        )
        val findings = VulnerabilityAuditor.auditDevice(
            deviceIp = "192.168.10.50",
            deviceName = "CoreSwitch",
            openPorts = ports,
            isGateway = false
        )
        assertTrue(findings.any { it.affectedPort == 23 && it.severity == VulnerabilitySeverity.CRITICAL })
        assertTrue(findings.any { it.affectedPort == 445 && it.severity == VulnerabilitySeverity.HIGH })
    }

    @Test
    fun `cidr network and broadcast calculations are accurate`() {
        assertEquals("192.168.10.0", UsbEthernetMonitor.networkAddress("192.168.10.42", 24))
        assertEquals("192.168.10.255", UsbEthernetMonitor.broadcastAddress("192.168.10.42", 24))
        assertEquals("255.255.255.0", UsbEthernetMonitor.prefixToNetmask(24))
        assertEquals("255.255.240.0", UsbEthernetMonitor.prefixToNetmask(20))
    }

    @Test
    fun `custom port range parser handles single ports and ranges`() {
        val parsed = parsePortsInput("22, 80-82, 443")
        assertEquals(listOf(22, 80, 81, 82, 443), parsed)
    }

    @Test
    fun `google maps exporter generates valid kml and csv with coordinates`() {
        val aps = listOf(
            com.example.model.WifiAccessPoint(
                bssid = "78:45:58:AA:BB:CC",
                ssid = "Corp & Guest <WiFi>",
                rssiDbm = -55,
                frequencyMhz = 5745,
                channel = 149,
                bandLabel = "5 GHz",
                channelWidthLabel = "80 MHz",
                capabilities = "[WPA2-PSK-CCMP][ESS]",
                securityLabel = "WPA2-PSK",
                manufacturer = "Ubiquiti Inc.",
                latitude = 37.422001,
                longitude = -122.084002,
                accuracyMeters = 4.5f,
                seenCount = 3
            ),
            com.example.model.WifiAccessPoint(
                bssid = "00:11:22:33:44:55",
                ssid = "NoGpsAp",
                rssiDbm = -80,
                frequencyMhz = 2437,
                channel = 6,
                bandLabel = "2.4 GHz",
                channelWidthLabel = "20 MHz",
                capabilities = "[ESS]",
                securityLabel = "Open",
                manufacturer = "Unknown",
                latitude = null,
                longitude = null,
                accuracyMeters = null
            )
        )

        val kml = com.example.network.GoogleMapsExporter.toKml(aps)
        assertTrue(kml.contains("<kml xmlns=\"http://www.opengis.net/kml/2.2\">"))
        assertTrue(kml.contains("Corp &amp; Guest &lt;WiFi&gt;"))
        // KML uses longitude,latitude order
        assertTrue(kml.contains("<coordinates>-122.084002,37.422001,0</coordinates>"))
        assertTrue(!kml.contains("NoGpsAp"))

        val csv = com.example.network.GoogleMapsExporter.toCsv(aps)
        assertTrue(csv.contains("Name,Latitude,Longitude,BSSID"))
        assertTrue(csv.contains("37.422001,-122.084002,78:45:58:AA:BB:CC"))
        assertTrue(!csv.contains("NoGpsAp"))
    }

    @Test
    fun `wifi frequency and security parsers work across bands`() {
        assertEquals("2.4 GHz" to 6, com.example.network.WifiGpsScanner.frequencyToBandAndChannel(2437))
        assertEquals("5 GHz" to 149, com.example.network.WifiGpsScanner.frequencyToBandAndChannel(5745))
        assertEquals("6 GHz" to 5, com.example.network.WifiGpsScanner.frequencyToBandAndChannel(5975))
        assertEquals("WPA3-SAE", com.example.network.WifiGpsScanner.parseSecurityLabel("[WPA3-SAE-CCMP][ESS]"))
        assertEquals("Open", com.example.network.WifiGpsScanner.parseSecurityLabel("[ESS]"))
    }
}
