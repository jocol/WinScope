package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.DiscoveredDevice
import com.example.model.NetworkInterfaceInfo
import com.example.model.OpenPortInfo
import com.example.model.PingEntry
import com.example.model.ScanProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

class NetworkScannerEngine(
    private val context: Context,
    private val monitor: UsbEthernetMonitor
) {

    companion object {
        val DISCOVERY_PROBE_PORTS = listOf(80, 443, 22, 445, 135, 139, 53, 554, 8080, 9100, 5000, 62078)

        val COMMON_AUDIT_PORTS = listOf(
            21, 22, 23, 25, 53, 80, 88, 110, 111, 135, 139, 143, 161,
            443, 445, 548, 554, 631, 636, 830, 1883, 1900, 2049, 2375,
            3306, 3389, 5000, 5432, 5900, 6379, 8000, 8008, 8009, 8080, 8443, 8883, 9100, 62078
        )
    }

    suspend fun scanSubnet(
        iface: NetworkInterfaceInfo,
        deepPortAudit: Boolean,
        onProgress: (ScanProgress) -> Unit,
        onDeviceFound: (DiscoveredDevice) -> Unit
    ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val multicastLock = runCatching {
            wifiMgr.createMulticastLock("wirescope_discovery").apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        try {
            val hosts = computeTargetHosts(iface)
            val total = hosts.size
            val scannedCounter = AtomicInteger(0)
            val foundCounter = AtomicInteger(0)
            val discovered = java.util.Collections.synchronizedList(mutableListOf<DiscoveredDevice>())

            onProgress(
                ScanProgress(
                    isScanning = true,
                    phase = "Probing ${iface.cidr} on ${iface.interfaceName}...",
                    scannedHosts = 0,
                    totalHosts = total,
                    foundCount = 0
                )
            )

            // Pre-seed local device and gateway first for instant responsiveness
            val arpSnapshot = monitor.readArpTable()
            val semaphore = Semaphore(40)

            coroutineScope {
                hosts.map { targetIp ->
                    async {
                        semaphore.withPermit {
                            val device = probeHost(
                                targetIp = targetIp,
                                iface = iface,
                                arpTable = arpSnapshot,
                                deepPortAudit = deepPortAudit
                            )
                            val done = scannedCounter.incrementAndGet()
                            if (device != null) {
                                discovered.add(device)
                                foundCounter.incrementAndGet()
                                onDeviceFound(device)
                            }
                            if (done % 4 == 0 || done == total || device != null) {
                                onProgress(
                                    ScanProgress(
                                        isScanning = true,
                                        phase = if (deepPortAudit) "Discovering hosts & auditing ports..." else "Fast ARP/ICMP/TCP sweep...",
                                        scannedHosts = done,
                                        totalHosts = total,
                                        foundCount = foundCounter.get()
                                    )
                                )
                            }
                        }
                    }
                }.awaitAll()
            }

            // Refresh ARP table after probing so newly resolved MACs are captured if /proc/net/arp is accessible
            val postArp = monitor.readArpTable()
            val finalized = discovered.map { dev ->
                val updatedMac = dev.macAddress ?: postArp[dev.ipAddress]
                if (updatedMac != null && updatedMac != dev.macAddress) {
                    val (vendor, category) = OuiDatabase.inferVendorAndCategory(
                        mac = updatedMac,
                        hostname = dev.hostname,
                        netbiosName = dev.netbiosName,
                        openPorts = dev.openPorts,
                        isGateway = dev.isGateway,
                        isLocalDevice = dev.isLocalDevice
                    )
                    dev.copy(
                        macAddress = updatedMac,
                        macStatusNote = null,
                        ouiPrefix = updatedMac.substring(0, 8),
                        manufacturer = vendor,
                        category = category
                    )
                } else {
                    dev
                }
            }.sortedWith(
                compareBy<DiscoveredDevice> { !it.isGateway }
                    .thenBy { !it.isLocalDevice }
                    .thenBy { UsbEthernetMonitor.ipToLong(it.ipAddress) }
            )

            onProgress(
                ScanProgress(
                    isScanning = false,
                    phase = "Scan complete",
                    scannedHosts = total,
                    totalHosts = total,
                    foundCount = finalized.size
                )
            )
            finalized
        } finally {
            runCatching { multicastLock?.release() }
        }
    }

    private suspend fun probeHost(
        targetIp: String,
        iface: NetworkInterfaceInfo,
        arpTable: Map<String, String>,
        deepPortAudit: Boolean
    ): DiscoveredDevice? = coroutineScope {
        val isLocal = targetIp == iface.ipAddress
        val isGw = targetIp == iface.gatewayIp

        var rttMs: Int? = null
        var reachable = isLocal
        val openPorts = mutableListOf<OpenPortInfo>()

        if (!isLocal) {
            val startNs = System.nanoTime()
            val icmpOk = runCatching { InetAddress.getByName(targetIp).isReachable(280) }.getOrDefault(false)
            if (icmpOk) {
                reachable = true
                rttMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            }

            // Probe key TCP ports even if ICMP is blocked (firewalled workstations/routers)
            val initialPorts = if (deepPortAudit) COMMON_AUDIT_PORTS else DISCOVERY_PROBE_PORTS
            val portSemaphore = Semaphore(16)
            val probedPorts = initialPorts.map { port ->
                async {
                    portSemaphore.withPermit {
                        probeTcpPort(targetIp, port, timeoutMs = if (deepPortAudit) 240 else 180)
                    }
                }
            }.awaitAll().filterNotNull()

            if (probedPorts.isNotEmpty()) {
                reachable = true
                openPorts.addAll(probedPorts.sortedBy { it.port })
                if (rttMs == null) {
                    rttMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                }
            }
        } else {
            rttMs = 0
        }

        if (!reachable && !isGw) return@coroutineScope null

        // Resolve hostname + NetBIOS NBSTAT (which can also retrieve MAC on Android 11+!)
        val hostDeferred = async {
            runCatching {
                val addr = InetAddress.getByName(targetIp)
                val canon = addr.canonicalHostName
                if (canon != targetIp) canon else null
            }.getOrNull()
        }
        val nbnsDeferred = async {
            if (isLocal) null else queryNetBiosNbstat(targetIp)
        }

        val hostname = hostDeferred.await()
        val nbnsResult = nbnsDeferred.await()

        val resolvedMac = when {
            isLocal -> iface.macAddress
            nbnsResult?.second != null -> nbnsResult.second
            else -> arpTable[targetIp]
        }

        val macNote = if (resolvedMac == null && !isLocal && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "Restricted by Android 11+ SELinux ARP policy"
        } else null

        val (vendor, category) = OuiDatabase.inferVendorAndCategory(
            mac = resolvedMac,
            hostname = hostname,
            netbiosName = nbnsResult?.first,
            openPorts = openPorts,
            isGateway = isGw,
            isLocalDevice = isLocal
        )

        val displayName = nbnsResult?.first ?: hostname ?: vendor
        val vulns = VulnerabilityAuditor.auditDevice(
            deviceIp = targetIp,
            deviceName = displayName,
            openPorts = openPorts,
            isGateway = isGw
        )

        DiscoveredDevice(
            ipAddress = targetIp,
            ipv6Address = if (isLocal) iface.ipv6Address else null,
            macAddress = resolvedMac,
            macStatusNote = macNote,
            hostname = hostname,
            netbiosName = nbnsResult?.first,
            manufacturer = vendor,
            ouiPrefix = resolvedMac?.take(8),
            category = category,
            rttMs = rttMs,
            isGateway = isGw,
            isLocalDevice = isLocal,
            interfaceName = iface.interfaceName,
            vlanId = iface.vlanId,
            openPorts = openPorts,
            vulnerabilities = vulns
        )
    }

    suspend fun scanCustomPorts(
        targetIp: String,
        ports: List<Int>,
        timeoutMs: Int = 350
    ): List<OpenPortInfo> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(32)
        coroutineScope {
            ports.distinct().sorted().map { port ->
                async {
                    semaphore.withPermit {
                        probeTcpPort(targetIp, port, timeoutMs)
                    }
                }
            }.awaitAll().filterNotNull().sortedBy { it.port }
        }
    }

    fun probeTcpPort(ip: String, port: Int, timeoutMs: Int = 260): OpenPortInfo? {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                val (serviceName, riskLevel, desc) = VulnerabilityAuditor.portMetadata(port)
                val banner = grabServiceBanner(socket, port)
                OpenPortInfo(
                    port = port,
                    protocol = "TCP",
                    serviceName = serviceName,
                    banner = banner,
                    riskLevel = riskLevel,
                    description = desc
                )
            }
        }.getOrNull()
    }

    private fun grabServiceBanner(socket: Socket, port: Int): String? {
        return runCatching {
            socket.soTimeout = 350
            val out = socket.getOutputStream()
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            when (port) {
                80, 8080, 8000, 5000 -> {
                    out.write("HEAD / HTTP/1.0\r\nHost: localhost\r\n\r\n".toByteArray())
                    out.flush()
                    val lines = mutableListOf<String>()
                    repeat(6) {
                        val line = reader.readLine() ?: return@repeat
                        if (line.startsWith("Server:", ignoreCase = true) ||
                            line.startsWith("HTTP/", ignoreCase = true) ||
                            line.startsWith("WWW-Authenticate:", ignoreCase = true)
                        ) {
                            lines.add(line.trim())
                        }
                    }
                    lines.joinToString(" | ").take(120).takeIf { it.isNotBlank() }
                }

                21, 22, 23, 25, 110, 143, 5900 -> {
                    reader.readLine()?.trim()?.take(100)?.takeIf { it.isNotBlank() }
                }

                else -> null
            }
        }.getOrNull()
    }

    // Standard NetBIOS Node Status Request (UDP port 137) — unprivileged and retrieves Windows/NAS name & MAC!
    private fun queryNetBiosNbstat(ip: String): Pair<String?, String?>? {
        return runCatching {
            val packetBytes = byteArrayOf(
                0xA2.toByte(), 0x48, // Transaction ID
                0x00, 0x00,           // Flags
                0x00, 0x01,           // Questions = 1
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                0x20,                 // Name length (32)
                0x43, 0x4B,           // '*' encoded
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x00,                 // Terminator
                0x00, 0x21,           // Type NBSTAT
                0x00, 0x01            // Class IN
            )
            DatagramSocket().use { socket ->
                socket.soTimeout = 250
                val addr = InetAddress.getByName(ip)
                socket.send(DatagramPacket(packetBytes, packetBytes.size, addr, 137))
                val buf = ByteArray(1024)
                val resp = DatagramPacket(buf, buf.size)
                socket.receive(resp)
                val data = resp.data
                val len = resp.length
                if (len < 57) return null

                val numNames = data[56].toInt() and 0xFF
                var hostName: String? = null
                var offset = 57
                for (i in 0 until numNames) {
                    if (offset + 18 > len) break
                    val nameBytes = data.copyOfRange(offset, offset + 15)
                    val suffix = data[offset + 15].toInt() and 0xFF
                    val flags = ((data[offset + 16].toInt() and 0xFF) shl 8) or (data[offset + 17].toInt() and 0xFF)
                    val isGroup = (flags and 0x8000) != 0
                    val candidate = String(nameBytes, Charsets.US_ASCII).trim()
                    if (!isGroup && suffix == 0x00 && candidate.isNotBlank() && hostName == null) {
                        hostName = candidate
                    }
                    offset += 18
                }
                val macOffset = 57 + numNames * 18
                val mac = if (macOffset + 6 <= len) {
                    OuiDatabase.formatMacBytes(data.copyOfRange(macOffset, macOffset + 6))
                } else null
                if (hostName != null || mac != null) hostName to mac else null
            }
        }.getOrNull()
    }

    fun pingStream(target: String, count: Int = 8): Flow<PingEntry> = flow {
        for (seq in 1..count) {
            val startNs = System.nanoTime()
            var ok = false
            var method = "ICMP"
            runCatching {
                val addr = InetAddress.getByName(target)
                ok = addr.isReachable(1200)
                if (!ok) {
                    // Fallback TCP RTT check on common ports if ICMP echo is blocked
                    for (p in listOf(443, 80, 22, 445)) {
                        val tcpOk = runCatching {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(addr, p), 800)
                                true
                            }
                        }.getOrDefault(false)
                        if (tcpOk) {
                            ok = true
                            method = "TCP/$p"
                            break
                        }
                    }
                }
            }
            val rtt = if (ok) ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1) else null
            emit(PingEntry(sequence = seq, target = target, success = ok, rttMs = rtt, method = method))
            if (seq < count) kotlinx.coroutines.delay(550)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun resolveDns(host: String): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            InetAddress.getAllByName(host.trim()).mapNotNull { it.hostAddress }.distinct()
        }.getOrElse { emptyList() }
    }

    suspend fun sendWakeOnLan(macAddress: String, broadcastIp: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val clean = OuiDatabase.normalizeMac(macAddress) ?: return@withContext false
            val macBytes = clean.split(":").map { it.toInt(16).toByte() }.toByteArray()
            val payload = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) payload[i] = 0xFF.toByte()
            for (i in 6 until payload.size step 6) {
                System.arraycopy(macBytes, 0, payload, i, 6)
            }
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val addr = InetAddress.getByName(broadcastIp)
                socket.send(DatagramPacket(payload, payload.size, addr, 9))
            }
            true
        }.getOrDefault(false)
    }

    private fun computeTargetHosts(iface: NetworkInterfaceInfo): List<String> {
        // Safely scope huge enterprise subnets (/8, /16) to the active /24 around the local host
        val effectivePrefix = iface.prefixLength.coerceAtLeast(24)
        val netLong = UsbEthernetMonitor.ipToLong(
            UsbEthernetMonitor.networkAddress(iface.ipAddress, effectivePrefix)
        )
        val hostCount = (1L shl (32 - effectivePrefix)).toInt()
        if (hostCount <= 2) return listOf(iface.ipAddress)
        val result = ArrayList<String>(hostCount - 2)
        for (i in 1 until (hostCount - 1)) {
            result.add(UsbEthernetMonitor.longToIp(netLong + i))
        }
        return result
    }
}
