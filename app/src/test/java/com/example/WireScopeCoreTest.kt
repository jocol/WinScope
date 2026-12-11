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
}
