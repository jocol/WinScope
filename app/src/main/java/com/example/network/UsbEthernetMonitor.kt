package com.example.network

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.InterfaceTransport
import com.example.model.NetworkInterfaceInfo
import com.example.model.UsbEthernetAdapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

class UsbEthernetMonitor(private val context: Context) {

    companion object {
        const val ACTION_USB_PERMISSION = "com.aistudio.wirescope.USB_PERMISSION"
        private val KNOWN_ETHERNET_USB_VIDS = setOf(
            0x0BDA, // Realtek RTL8152/8153/8156
            0x0B95, // ASIX AX88179 / AX88772
            0x0424, // Microchip / SMSC LAN9514/7500
            0x0FE6, // Davicom DM9601
            0x2357, // TP-Link UE300/UE200
            0x050D, // Belkin
            0x291A, // Anker
            0x17E9, // DisplayLink
            0x13B1, // Linksys
            0x2001, // D-Link
            0x0846, // Netgear
            0x07B8, // AboCom
            0x0411  // Buffalo
        )

        fun prefixToNetmask(prefix: Int): String {
            val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
            return "${(mask shr 24) and 0xFF}.${(mask shr 16) and 0xFF}.${(mask shr 8) and 0xFF}.${mask and 0xFF}"
        }

        fun ipToLong(ip: String): Long {
            val parts = ip.split(".")
            if (parts.size != 4) return 0L
            return parts.fold(0L) { acc, part ->
                (acc shl 8) or (part.toLongOrNull()?.coerceIn(0, 255) ?: 0L)
            }
        }

        fun longToIp(value: Long): String {
            return "${(value shr 24) and 0xFF}.${(value shr 16) and 0xFF}.${(value shr 8) and 0xFF}.${value and 0xFF}"
        }

        fun networkAddress(ip: String, prefix: Int): String {
            val ipLong = ipToLong(ip)
            val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
            return longToIp(ipLong and mask)
        }

        fun broadcastAddress(ip: String, prefix: Int): String {
            val ipLong = ipToLong(ip)
            val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
            val hostMask = mask.inv() and 0xFFFFFFFFL
            return longToIp((ipLong and mask) or hostMask)
        }
    }

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val usbManager =
        context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _usbAdapters = MutableStateFlow<List<UsbEthernetAdapter>>(emptyList())
    val usbAdapters: StateFlow<List<UsbEthernetAdapter>> = _usbAdapters.asStateFlow()

    private val _interfaces = MutableStateFlow<List<NetworkInterfaceInfo>>(emptyList())
    val interfaces: StateFlow<List<NetworkInterfaceInfo>> = _interfaces.asStateFlow()

    private var callbacksRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onLost(network: Network) = refresh()
        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) = refresh()
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = refresh()
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED,
                ACTION_USB_PERMISSION -> refresh()
            }
        }
    }

    fun start() {
        if (!callbacksRegistered) {
            runCatching {
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            addTransportType(NetworkCapabilities.TRANSPORT_USB)
                        }
                    }
                    .build()
                connectivityManager.registerNetworkCallback(request, networkCallback)
            }
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(ACTION_USB_PERMISSION)
            }
            ContextCompat.registerReceiver(
                context,
                usbReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            callbacksRegistered = true
        }
        refresh()
    }

    fun stop() {
        if (callbacksRegistered) {
            runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
            runCatching { context.unregisterReceiver(usbReceiver) }
            callbacksRegistered = false
        }
    }

    fun requestUsbPermission(deviceId: Int) {
        val device = usbManager.deviceList.values.firstOrNull { it.deviceId == deviceId } ?: return
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(
            context,
            deviceId,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            flags
        )
        usbManager.requestPermission(device, pi)
    }

    fun refresh() {
        val adapters = inspectUsbDevices()
        _usbAdapters.value = adapters
        _interfaces.value = inspectNetworkInterfaces(adapters)
    }

    private fun inspectUsbDevices(): List<UsbEthernetAdapter> {
        val devices: Collection<UsbDevice> = runCatching { usbManager.deviceList.values }.getOrElse { emptyList() }
        return devices.map { dev ->
            val hasPerm = runCatching { usbManager.hasPermission(dev) }.getOrDefault(false)
            val classes = (0 until dev.interfaceCount).map { idx ->
                val intf = dev.getInterface(idx)
                usbClassLabel(intf.interfaceClass, intf.interfaceSubclass)
            }.distinct()

            val isCdcOrEth = dev.vendorId in KNOWN_ETHERNET_USB_VIDS ||
                dev.deviceClass == UsbConstants.USB_CLASS_COMM ||
                (0 until dev.interfaceCount).any { idx ->
                    val c = dev.getInterface(idx).interfaceClass
                    c == UsbConstants.USB_CLASS_COMM || c == UsbConstants.USB_CLASS_CDC_DATA
                } ||
                (dev.productName?.contains("ethernet", ignoreCase = true) == true) ||
                (dev.productName?.contains("lan", ignoreCase = true) == true) ||
                (dev.productName?.contains("gbe", ignoreCase = true) == true)

            val vendorText = OuiDatabase.lookupUsbVendor(dev.vendorId, dev.manufacturerName)
            val prodText = dev.productName?.takeIf { it.isNotBlank() }
                ?: if (isCdcOrEth) "USB-to-Ethernet Adapter" else "USB Peripheral"

            UsbEthernetAdapter(
                deviceId = dev.deviceId,
                systemName = dev.deviceName,
                vendorId = dev.vendorId,
                productId = dev.productId,
                vendorName = dev.manufacturerName?.takeIf { it.isNotBlank() } ?: vendorText,
                productName = prodText,
                chipsetVendor = vendorText,
                hasPermission = hasPerm,
                interfaceCount = dev.interfaceCount,
                usbClassSummary = classes.ifEmpty { listOf(usbClassLabel(dev.deviceClass, dev.deviceSubclass)) }
                    .joinToString(", "),
                isEthernetCandidate = isCdcOrEth
            )
        }.sortedByDescending { it.isEthernetCandidate }
    }

    private fun usbClassLabel(cls: Int, sub: Int): String = when (cls) {
        UsbConstants.USB_CLASS_COMM -> "CDC Ethernet (0x02/$sub)"
        UsbConstants.USB_CLASS_CDC_DATA -> "CDC Data (0x0A)"
        UsbConstants.USB_CLASS_VENDOR_SPEC -> "Vendor-Specific NIC (0xFF)"
        UsbConstants.USB_CLASS_HUB -> "USB Hub"
        UsbConstants.USB_CLASS_PER_INTERFACE -> "Composite USB"
        else -> "USB Class 0x${cls.toString(16).uppercase()}"
    }

    @Suppress("DEPRECATION")
    private fun inspectNetworkInterfaces(usbAdapters: List<UsbEthernetAdapter>): List<NetworkInterfaceInfo> {
        val activeDefaultNetwork = connectivityManager.activeNetwork
        val cmInfoByIface = mutableMapOf<String, Triple<NetworkCapabilities?, LinkProperties?, Boolean>>()

        for (net in connectivityManager.allNetworks) {
            val caps = connectivityManager.getNetworkCapabilities(net)
            val lp = connectivityManager.getLinkProperties(net)
            val ifName = lp?.interfaceName
            if (!ifName.isNullOrBlank()) {
                cmInfoByIface[ifName] = Triple(caps, lp, net == activeDefaultNetwork)
            }
        }

        val wifiSsid = runCatching {
            val info = wifiManager.connectionInfo
            val raw = info?.ssid?.trim('"')
            if (raw.isNullOrBlank() || raw == "<unknown ssid>") null else raw
        }.getOrNull()

        val primaryEthAdapter = usbAdapters.firstOrNull { it.isEthernetCandidate }
        val result = mutableListOf<NetworkInterfaceInfo>()

        val sysInterfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull().orEmpty()
        for (nif in sysInterfaces) {
            if (nif.isLoopback) continue
            val name = nif.name ?: continue
            val isUp = runCatching { nif.isUp }.getOrDefault(false)
            if (!isUp) continue

            val ipv4IfAddr = nif.interfaceAddresses.firstOrNull { it.address is Inet4Address } ?: continue
            val ipv4 = ipv4IfAddr.address.hostAddress ?: continue
            val prefixLen = ipv4IfAddr.networkPrefixLength.toInt().coerceIn(8, 32)
            val ipv6 = nif.interfaceAddresses.firstOrNull {
                it.address is Inet6Address && !it.address.isLinkLocalAddress
            }?.address?.hostAddress?.substringBefore('%')

            val cmTriple = cmInfoByIface[name]
            val caps = cmTriple?.first
            val lp = cmTriple?.second
            val isDefault = cmTriple?.third == true

            val parsedVlan = parseVlanInterface(name)
            val isEthernetTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_USB) == true) ||
                name.startsWith("eth") || name.startsWith("enx") || name.startsWith("usb") || name.startsWith("rndis")
            val isWifiTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                name.startsWith("wlan")
            val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true ||
                name.startsWith("rmnet") || name.startsWith("ccmni")
            if (isCellular || name.startsWith("tun") || name.startsWith("ppp")) continue

            val transport = when {
                parsedVlan != null -> InterfaceTransport.VLAN
                isEthernetTransport -> InterfaceTransport.USB_ETHERNET
                isWifiTransport -> InterfaceTransport.WIFI
                else -> InterfaceTransport.OTHER
            }

            val gatewayIp = lp?.routes?.firstOrNull {
                it.isDefaultRoute && it.gateway is Inet4Address
            }?.gateway?.hostAddress ?: readGatewayFromProcRoute(name)

            val dnsList = lp?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
            val mac = OuiDatabase.formatMacBytes(runCatching { nif.hardwareAddress }.getOrNull())
            val mtu = runCatching { nif.mtu }.getOrDefault(1500)
            val linkSpeedMbps = when {
                isWifiTransport -> runCatching { wifiManager.connectionInfo?.linkSpeed }.getOrNull()?.takeIf { it > 0 }
                caps != null && caps.linkDownstreamBandwidthKbps > 0 ->
                    (caps.linkDownstreamBandwidthKbps / 1000).takeIf { it > 0 }
                else -> null
            }

            val subnetMask = prefixToNetmask(prefixLen)
            val networkCidr = "${networkAddress(ipv4, prefixLen)}/$prefixLen"

            val displayTitle = when (transport) {
                InterfaceTransport.USB_ETHERNET ->
                    primaryEthAdapter?.productName?.let { "$it ($name)" } ?: "Wired Ethernet ($name)"
                InterfaceTransport.VLAN ->
                    "VLAN ${parsedVlan?.first} on ${parsedVlan?.second} ($name)"
                InterfaceTransport.WIFI ->
                    if (wifiSsid != null) "Wi-Fi: $wifiSsid ($name)" else "Wi-Fi ($name)"
                else -> "Interface $name"
            }

            result += NetworkInterfaceInfo(
                interfaceName = name,
                displayName = displayTitle,
                transport = transport,
                ipAddress = ipv4,
                ipv6Address = ipv6,
                prefixLength = prefixLen,
                subnetMask = subnetMask,
                cidr = networkCidr,
                gatewayIp = gatewayIp,
                dnsServers = dnsList,
                macAddress = mac,
                mtu = mtu,
                vlanId = parsedVlan?.first,
                parentInterface = parsedVlan?.second,
                linkSpeedMbps = linkSpeedMbps,
                ssid = if (isWifiTransport) wifiSsid else null,
                isUp = isUp,
                isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
                isDefaultRoute = isDefault,
                usbAdapter = if (isEthernetTransport) primaryEthAdapter else null
            )
        }

        // Prioritize USB Ethernet & VLAN interfaces first, then Wi-Fi
        return result.sortedWith(
            compareBy<NetworkInterfaceInfo> {
                when (it.transport) {
                    InterfaceTransport.USB_ETHERNET -> 0
                    InterfaceTransport.VLAN -> 1
                    InterfaceTransport.WIFI -> 2
                    else -> 3
                }
            }.thenBy { it.interfaceName }
        )
    }

    fun readArpTable(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val file = File("/proc/net/arp")
            if (file.exists() && file.canRead()) {
                file.readLines().drop(1).forEach { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    if (parts.size >= 4) {
                        val ip = parts[0]
                        val mac = OuiDatabase.normalizeMac(parts[3])
                        if (mac != null) {
                            map[ip] = mac
                        }
                    }
                }
            }
        }
        return map
    }

    private fun parseVlanInterface(name: String): Pair<Int, String>? {
        val dotMatch = Regex("^([a-zA-Z0-9_-]+)\\.(\\d{1,4})$").matchEntire(name)
        if (dotMatch != null) {
            val vlan = dotMatch.groupValues[2].toIntOrNull()
            if (vlan != null && vlan in 1..4094) return vlan to dotMatch.groupValues[1]
        }
        val vlanMatch = Regex("^vlan(\\d{1,4})$", RegexOption.IGNORE_CASE).matchEntire(name)
        if (vlanMatch != null) {
            val vlan = vlanMatch.groupValues[1].toIntOrNull()
            if (vlan != null && vlan in 1..4094) return vlan to "eth0"
        }
        return null
    }

    private fun readGatewayFromProcRoute(ifaceName: String): String? {
        return runCatching {
            val file = File("/proc/net/route")
            if (!file.exists() || !file.canRead()) return null
            file.readLines().drop(1).forEach { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size >= 3 && cols[0] == ifaceName && cols[1] == "00000000") {
                    val gwHex = cols[2]
                    if (gwHex.length == 8) {
                        val v = gwHex.toLong(16)
                        val b1 = v and 0xFF
                        val b2 = (v shr 8) and 0xFF
                        val b3 = (v shr 16) and 0xFF
                        val b4 = (v shr 24) and 0xFF
                        return "$b1.$b2.$b3.$b4"
                    }
                }
            }
            null
        }.getOrNull()
    }
}
