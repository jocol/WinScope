package com.example.network

import com.example.model.DeviceCategory
import com.example.model.OpenPortInfo

data class OuiVendorInfo(
    val manufacturer: String,
    val suggestedCategory: DeviceCategory = DeviceCategory.UNKNOWN
)

object OuiDatabase {

    private val usbVendorMap: Map<Int, String> = mapOf(
        0x0BDA to "Realtek Semiconductor (RTL8152/8153/8156 GbE)",
        0x0B95 to "ASIX Electronics (AX88179/AX88772 Ethernet)",
        0x0424 to "Microchip / SMSC (LAN7500/LAN9514)",
        0x2357 to "TP-Link USB Ethernet",
        0x050D to "Belkin Components",
        0x291A to "Anker Innovations",
        0x05AC to "Apple Inc.",
        0x17E9 to "DisplayLink / Synaptics",
        0x0FE6 to "Davicom Semiconductor (DM9601)",
        0x13B1 to "Linksys / Cisco",
        0x2001 to "D-Link Corporation",
        0x0846 to "Netgear Inc.",
        0x0E8D to "MediaTek Inc.",
        0x8086 to "Intel Corporation",
        0x04E8 to "Samsung Electronics",
        0x18D1 to "Google LLC",
        0x0B05 to "ASUSTeK Computer",
        0x045E to "Microsoft Corporation",
        0x0411 to "Buffalo Inc.",
        0x07B8 to "AboCom Systems",
        0x0955 to "NVIDIA Corporation",
        0x413C to "Dell Inc.",
        0x17EF to "Lenovo Group",
        0x03F0 to "HP Inc.",
        0x1D6B to "Linux Foundation"
    )

    // Real IEEE OUI 24-bit prefixes (uppercase XX:XX:XX)
    private val ouiMap: Map<String, OuiVendorInfo> = mapOf(
        // Networking / Switches / Routers / APs
        "00:00:0C" to OuiVendorInfo("Cisco Systems", DeviceCategory.ROUTER_GATEWAY),
        "00:1A:A1" to OuiVendorInfo("Cisco Systems", DeviceCategory.SWITCH_AP),
        "00:1B:54" to OuiVendorInfo("Cisco Systems", DeviceCategory.SWITCH_AP),
        "00:26:0B" to OuiVendorInfo("Cisco Systems", DeviceCategory.SWITCH_AP),
        "F4:CF:E2" to OuiVendorInfo("Cisco Systems", DeviceCategory.SWITCH_AP),
        "00:15:6D" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "00:27:22" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "24:5A:4C" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "44:D9:E7" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "68:D7:9A" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "74:83:C2" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "78:45:58" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "80:2A:A8" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "B4:FB:E4" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "DC:9F:DB" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "E0:63:DA" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "F0:9F:C2" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "FC:EC:DA" to OuiVendorInfo("Ubiquiti Inc.", DeviceCategory.SWITCH_AP),
        "00:0C:42" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "4C:5E:0C" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "64:D1:54" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "B8:69:F4" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "CC:2D:E0" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "D4:CA:6D" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "E4:8D:8C" to OuiVendorInfo("MikroTik (RouterBOARD)", DeviceCategory.ROUTER_GATEWAY),
        "00:0B:86" to OuiVendorInfo("Aruba / Hewlett Packard Enterprise", DeviceCategory.SWITCH_AP),
        "24:DE:C6" to OuiVendorInfo("Aruba / Hewlett Packard Enterprise", DeviceCategory.SWITCH_AP),
        "94:B4:0F" to OuiVendorInfo("Aruba / Hewlett Packard Enterprise", DeviceCategory.SWITCH_AP),
        "00:09:0F" to OuiVendorInfo("Fortinet Inc.", DeviceCategory.ROUTER_GATEWAY),
        "70:4C:A5" to OuiVendorInfo("Fortinet Inc.", DeviceCategory.ROUTER_GATEWAY),
        "90:6C:AC" to OuiVendorInfo("Fortinet Inc.", DeviceCategory.ROUTER_GATEWAY),
        "00:05:85" to OuiVendorInfo("Juniper Networks", DeviceCategory.ROUTER_GATEWAY),
        "28:C0:DA" to OuiVendorInfo("Juniper Networks", DeviceCategory.SWITCH_AP),
        "00:0F:B5" to OuiVendorInfo("NETGEAR", DeviceCategory.SWITCH_AP),
        "20:4E:7F" to OuiVendorInfo("NETGEAR", DeviceCategory.ROUTER_GATEWAY),
        "28:C6:8E" to OuiVendorInfo("NETGEAR", DeviceCategory.ROUTER_GATEWAY),
        "9C:3D:CF" to OuiVendorInfo("NETGEAR", DeviceCategory.SWITCH_AP),
        "A4:2B:8C" to OuiVendorInfo("NETGEAR", DeviceCategory.ROUTER_GATEWAY),
        "C0:FF:D4" to OuiVendorInfo("NETGEAR", DeviceCategory.SWITCH_AP),
        "14:CC:20" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.ROUTER_GATEWAY),
        "50:C7:BF" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.SWITCH_AP),
        "60:E3:27" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.ROUTER_GATEWAY),
        "98:DA:C4" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.SWITCH_AP),
        "B0:95:75" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.SWITCH_AP),
        "C0:06:C3" to OuiVendorInfo("TP-Link Technologies", DeviceCategory.ROUTER_GATEWAY),
        "04:92:26" to OuiVendorInfo("ASUSTek Computer", DeviceCategory.ROUTER_GATEWAY),
        "1C:87:2C" to OuiVendorInfo("ASUSTek Computer", DeviceCategory.ROUTER_GATEWAY),
        "2C:FD:A1" to OuiVendorInfo("ASUSTek Computer", DeviceCategory.WORKSTATION),
        "AC:9E:17" to OuiVendorInfo("ASUSTek Computer", DeviceCategory.ROUTER_GATEWAY),
        "00:14:BF" to OuiVendorInfo("Linksys", DeviceCategory.ROUTER_GATEWAY),
        "14:91:82" to OuiVendorInfo("Linksys / Belkin", DeviceCategory.ROUTER_GATEWAY),
        "00:1B:11" to OuiVendorInfo("D-Link Corporation", DeviceCategory.SWITCH_AP),
        "1C:7E:E5" to OuiVendorInfo("D-Link Corporation", DeviceCategory.ROUTER_GATEWAY),

        // USB-Ethernet & NIC Chipset Vendors
        "00:E0:4C" to OuiVendorInfo("Realtek Semiconductor", DeviceCategory.WORKSTATION),
        "52:54:00" to OuiVendorInfo("QEMU / KVM Virtual NIC", DeviceCategory.SERVER_NAS),
        "00:0C:29" to OuiVendorInfo("VMware Virtual NIC", DeviceCategory.SERVER_NAS),
        "00:50:56" to OuiVendorInfo("VMware ESXi", DeviceCategory.SERVER_NAS),
        "00:15:5D" to OuiVendorInfo("Microsoft Hyper-V", DeviceCategory.SERVER_NAS),
        "08:00:27" to OuiVendorInfo("Oracle VirtualBox", DeviceCategory.WORKSTATION),
        "00:0E:C6" to OuiVendorInfo("ASIX Electronics (USB Ethernet)", DeviceCategory.WORKSTATION),
        "00:50:B6" to OuiVendorInfo("ASIX / Good Way Tech (USB Ethernet)", DeviceCategory.WORKSTATION),
        "00:10:60" to OuiVendorInfo("Realtek / Billiton USB LAN", DeviceCategory.WORKSTATION),

        // NAS / Servers / SBCs
        "00:11:32" to OuiVendorInfo("Synology Inc.", DeviceCategory.SERVER_NAS),
        "90:09:D0" to OuiVendorInfo("Synology Inc.", DeviceCategory.SERVER_NAS),
        "00:08:9B" to OuiVendorInfo("QNAP Systems", DeviceCategory.SERVER_NAS),
        "24:5E:BE" to OuiVendorInfo("QNAP Systems", DeviceCategory.SERVER_NAS),
        "B8:27:EB" to OuiVendorInfo("Raspberry Pi Foundation", DeviceCategory.SERVER_NAS),
        "DC:A6:32" to OuiVendorInfo("Raspberry Pi Trading", DeviceCategory.SERVER_NAS),
        "E4:5F:01" to OuiVendorInfo("Raspberry Pi Trading", DeviceCategory.SERVER_NAS),
        "2C:CF:67" to OuiVendorInfo("Raspberry Pi Trading", DeviceCategory.SERVER_NAS),
        "D8:3A:DD" to OuiVendorInfo("Raspberry Pi Trading", DeviceCategory.SERVER_NAS),
        "00:1B:21" to OuiVendorInfo("Intel Corporate", DeviceCategory.WORKSTATION),
        "3C:FD:FE" to OuiVendorInfo("Intel Corporate", DeviceCategory.WORKSTATION),
        "8C:8D:28" to OuiVendorInfo("Intel Corporate", DeviceCategory.WORKSTATION),
        "A4:BF:01" to OuiVendorInfo("Intel Corporate", DeviceCategory.SERVER_NAS),
        "00:14:22" to OuiVendorInfo("Dell Inc.", DeviceCategory.WORKSTATION),
        "18:66:DA" to OuiVendorInfo("Dell Inc.", DeviceCategory.SERVER_NAS),
        "F8:BC:12" to OuiVendorInfo("Dell Inc.", DeviceCategory.WORKSTATION),
        "00:1E:68" to OuiVendorInfo("Hewlett Packard", DeviceCategory.WORKSTATION),
        "3C:D9:2B" to OuiVendorInfo("Hewlett Packard", DeviceCategory.SERVER_NAS),
        "94:57:A5" to OuiVendorInfo("HP Inc.", DeviceCategory.WORKSTATION),
        "C8:5B:76" to OuiVendorInfo("Lenovo", DeviceCategory.WORKSTATION),
        "54:EE:75" to OuiVendorInfo("Lenovo", DeviceCategory.WORKSTATION),

        // Apple / Google / Mobile
        "00:03:93" to OuiVendorInfo("Apple, Inc.", DeviceCategory.WORKSTATION),
        "00:1C:B3" to OuiVendorInfo("Apple, Inc.", DeviceCategory.MOBILE),
        "3C:15:C2" to OuiVendorInfo("Apple, Inc.", DeviceCategory.WORKSTATION),
        "A4:83:E7" to OuiVendorInfo("Apple, Inc.", DeviceCategory.WORKSTATION),
        "DC:A9:04" to OuiVendorInfo("Apple, Inc.", DeviceCategory.MOBILE),
        "F0:18:98" to OuiVendorInfo("Apple, Inc.", DeviceCategory.WORKSTATION),
        "3C:5A:B4" to OuiVendorInfo("Google, Inc.", DeviceCategory.MOBILE),
        "54:60:09" to OuiVendorInfo("Google, Inc.", DeviceCategory.SMART_TV),
        "F4:F5:D8" to OuiVendorInfo("Google, Inc.", DeviceCategory.CAMERA_IOT),
        "F8:8F:CA" to OuiVendorInfo("Google, Inc.", DeviceCategory.SMART_TV),
        "00:16:6C" to OuiVendorInfo("Samsung Electronics", DeviceCategory.MOBILE),
        "34:23:BA" to OuiVendorInfo("Samsung Electronics", DeviceCategory.SMART_TV),
        "8C:77:12" to OuiVendorInfo("Samsung Electronics", DeviceCategory.MOBILE),
        "BC:14:85" to OuiVendorInfo("Samsung Electronics", DeviceCategory.SMART_TV),
        "18:B4:30" to OuiVendorInfo("Nest Labs (Google)", DeviceCategory.CAMERA_IOT),

        // Printers / Cameras / IoT / Audio
        "00:80:77" to OuiVendorInfo("Brother Industries", DeviceCategory.PRINTER),
        "30:05:5C" to OuiVendorInfo("Brother Industries", DeviceCategory.PRINTER),
        "00:1E:8F" to OuiVendorInfo("Canon Inc.", DeviceCategory.PRINTER),
        "18:0C:AC" to OuiVendorInfo("Canon Inc.", DeviceCategory.PRINTER),
        "00:26:AB" to OuiVendorInfo("Seiko Epson", DeviceCategory.PRINTER),
        "44:D2:44" to OuiVendorInfo("Seiko Epson", DeviceCategory.PRINTER),
        "00:17:88" to OuiVendorInfo("Philips Lighting (Hue)", DeviceCategory.CAMERA_IOT),
        "EC:B5:FA" to OuiVendorInfo("Signify / Philips Hue", DeviceCategory.CAMERA_IOT),
        "00:0E:58" to OuiVendorInfo("Sonos, Inc.", DeviceCategory.SMART_TV),
        "48:A6:B8" to OuiVendorInfo("Sonos, Inc.", DeviceCategory.SMART_TV),
        "94:9F:3E" to OuiVendorInfo("Sonos, Inc.", DeviceCategory.SMART_TV),
        "24:0A:C4" to OuiVendorInfo("Espressif (ESP32/ESP8266 IoT)", DeviceCategory.CAMERA_IOT),
        "30:AE:A4" to OuiVendorInfo("Espressif (ESP32 IoT)", DeviceCategory.CAMERA_IOT),
        "A4:CF:12" to OuiVendorInfo("Espressif (ESP8266 IoT)", DeviceCategory.CAMERA_IOT),
        "EC:FA:BC" to OuiVendorInfo("Espressif IoT", DeviceCategory.CAMERA_IOT),
        "00:40:8C" to OuiVendorInfo("Axis Communications (IP Camera)", DeviceCategory.CAMERA_IOT),
        "AC:CC:8E" to OuiVendorInfo("Axis Communications (IP Camera)", DeviceCategory.CAMERA_IOT),
        "B8:A4:4F" to OuiVendorInfo("Axis Communications (IP Camera)", DeviceCategory.CAMERA_IOT),
        "44:19:B6" to OuiVendorInfo("Hikvision Digital Technology", DeviceCategory.CAMERA_IOT),
        "C0:56:E3" to OuiVendorInfo("Hikvision Digital Technology", DeviceCategory.CAMERA_IOT),
        "54:C4:15" to OuiVendorInfo("Hikvision Digital Technology", DeviceCategory.CAMERA_IOT),
        "3C:EF:8C" to OuiVendorInfo("Dahua Technology", DeviceCategory.CAMERA_IOT),
        "A0:BD:1D" to OuiVendorInfo("Dahua Technology", DeviceCategory.CAMERA_IOT),
        "D4:43:0E" to OuiVendorInfo("Dahua Technology", DeviceCategory.CAMERA_IOT),
        "B0:C5:54" to OuiVendorInfo("D-Link IP Camera", DeviceCategory.CAMERA_IOT),
        "AC:37:43" to OuiVendorInfo("HTC / Sony", DeviceCategory.MOBILE),
        "CC:50:E3" to OuiVendorInfo("Espressif Smart Plug/Sensor", DeviceCategory.CAMERA_IOT),
        "DC:4F:22" to OuiVendorInfo("Espressif IoT", DeviceCategory.CAMERA_IOT),
        "00:11:D9" to OuiVendorInfo("TiVo / Roku", DeviceCategory.SMART_TV),
        "B0:A7:37" to OuiVendorInfo("Roku, Inc.", DeviceCategory.SMART_TV),
        "D8:31:34" to OuiVendorInfo("Roku, Inc.", DeviceCategory.SMART_TV),
        "F0:27:2D" to OuiVendorInfo("Amazon Technologies", DeviceCategory.SMART_TV),
        "74:C2:46" to OuiVendorInfo("Amazon Technologies", DeviceCategory.SMART_TV)
    )

    fun lookupUsbVendor(vendorId: Int, manufacturerName: String?): String {
        return usbVendorMap[vendorId]
            ?: manufacturerName?.takeIf { it.isNotBlank() }
            ?: "USB Vendor 0x${vendorId.toString(16).uppercase().padStart(4, '0')}"
    }

    fun formatMacBytes(bytes: ByteArray?): String? {
        if (bytes == null || bytes.size != 6) return null
        if (bytes.all { it.toInt() == 0 }) return null
        return bytes.joinToString(":") { b -> "%02X".format(b) }
    }

    fun normalizeMac(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val cleaned = mac.trim().uppercase().replace("-", ":")
        val hexOnly = cleaned.replace(":", "")
        if (hexOnly.length != 12) return null
        if (hexOnly == "000000000000" || hexOnly == "FFFFFFFFFFFF") return null
        return hexOnly.chunked(2).joinToString(":")
    }

    fun isLocallyAdministeredMac(mac: String?): Boolean {
        val norm = normalizeMac(mac) ?: return false
        val firstByte = norm.substring(0, 2).toIntOrNull(16) ?: return false
        return (firstByte and 0x02) != 0
    }

    fun lookupOui(mac: String?): OuiVendorInfo? {
        val norm = normalizeMac(mac) ?: return null
        val prefix = norm.substring(0, 8)
        ouiMap[prefix]?.let { return it }
        if (isLocallyAdministeredMac(norm)) {
            return OuiVendorInfo(
                manufacturer = "Private / Randomized MAC (LAA)",
                suggestedCategory = DeviceCategory.MOBILE
            )
        }
        return null
    }

    fun inferVendorAndCategory(
        mac: String?,
        hostname: String?,
        netbiosName: String?,
        openPorts: List<OpenPortInfo>,
        isGateway: Boolean,
        isLocalDevice: Boolean
    ): Pair<String, DeviceCategory> {
        val ouiInfo = lookupOui(mac)
        val portSet = openPorts.map { it.port }.toSet()
        val combinedName = "${hostname.orEmpty()} ${netbiosName.orEmpty()}".lowercase()
        val banners = openPorts.mapNotNull { it.banner }.joinToString(" ").lowercase()

        val inferredVendor = when {
            ouiInfo != null -> ouiInfo.manufacturer
            "synology" in combinedName || "synology" in banners -> "Synology NAS"
            "qnap" in combinedName || "qnap" in banners -> "QNAP NAS"
            "ubiquiti" in combinedName || "unifi" in combinedName || "ubnt" in combinedName -> "Ubiquiti UniFi"
            "mikrotik" in combinedName || "routeros" in banners -> "MikroTik"
            "cisco" in combinedName || "cisco" in banners -> "Cisco Systems"
            "hp" in combinedName || "laserjet" in combinedName || "officejet" in combinedName -> "HP Inc."
            "brother" in combinedName -> "Brother Industries"
            "epson" in combinedName -> "Seiko Epson"
            "canon" in combinedName -> "Canon Inc."
            "hikvision" in combinedName || "hikvision" in banners -> "Hikvision"
            "axis" in combinedName -> "Axis Communications"
            "iphone" in combinedName || "ipad" in combinedName || "macbook" in combinedName || 62078 in portSet -> "Apple, Inc."
            "android" in combinedName || "pixel" in combinedName || "galaxy" in combinedName -> "Android / Mobile Device"
            "raspberry" in combinedName || "raspbian" in banners -> "Raspberry Pi"
            "espressif" in combinedName || "esp-" in combinedName -> "Espressif IoT"
            isLocalDevice -> "${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL}"
            isGateway -> "Router / Gateway"
            else -> "Unknown Vendor"
        }

        val inferredCategory = when {
            isGateway -> DeviceCategory.ROUTER_GATEWAY
            isLocalDevice -> DeviceCategory.MOBILE
            9100 in portSet || 515 in portSet || 631 in portSet || "printer" in combinedName -> DeviceCategory.PRINTER
            554 in portSet || 1883 in portSet || 8883 in portSet || "cam" in combinedName || "nvr" in combinedName -> DeviceCategory.CAMERA_IOT
            161 in portSet || 830 in portSet || "switch" in combinedName || "ap-" in combinedName || "unifi" in combinedName -> DeviceCategory.SWITCH_AP
            445 in portSet || 2049 in portSet || 548 in portSet || 3306 in portSet || 5432 in portSet || 6379 in portSet || 2375 in portSet -> DeviceCategory.SERVER_NAS
            62078 in portSet || "iphone" in combinedName || "android" in combinedName -> DeviceCategory.MOBILE
            8008 in portSet || 8009 in portSet || "tv" in combinedName || "roku" in combinedName || "sonos" in combinedName -> DeviceCategory.SMART_TV
            3389 in portSet || 5900 in portSet || 22 in portSet || 135 in portSet -> DeviceCategory.WORKSTATION
            ouiInfo != null && ouiInfo.suggestedCategory != DeviceCategory.UNKNOWN -> ouiInfo.suggestedCategory
            else -> DeviceCategory.UNKNOWN
        }

        return inferredVendor to inferredCategory
    }
}
