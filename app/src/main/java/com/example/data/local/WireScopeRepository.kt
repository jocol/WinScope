package com.example.data.local

import com.example.model.DeviceCategory
import com.example.model.DiscoveredDevice
import com.example.model.NetworkInterfaceInfo
import com.example.model.OpenPortInfo
import com.example.model.ScanSessionSummary
import com.example.model.VulnerabilityFinding
import com.example.model.VulnerabilitySeverity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class WireScopeRepository(private val dao: WireScopeDao) {

    val scanHistory: Flow<List<ScanSessionSummary>> = dao.observeScanSessions().map { list ->
        list.map { entity ->
            ScanSessionSummary(
                id = entity.id,
                timestampMs = entity.timestampMs,
                interfaceName = entity.interfaceName,
                transportLabel = entity.transportLabel,
                subnetCidr = entity.subnetCidr,
                gatewayIp = entity.gatewayIp,
                vlanId = entity.vlanId,
                deviceCount = entity.deviceCount,
                vulnerabilityCount = entity.vulnerabilityCount,
                criticalCount = entity.criticalCount,
                highCount = entity.highCount
            )
        }
    }

    val deviceNotes: Flow<Map<String, DeviceNoteEntity>> = dao.observeDeviceNotes().map { list ->
        list.associateBy { it.deviceKey }
    }

    suspend fun saveScanSession(
        iface: NetworkInterfaceInfo,
        devices: List<DiscoveredDevice>
    ): Long {
        val allVulns = devices.flatMap { it.vulnerabilities }
        val entity = ScanSessionEntity(
            interfaceName = iface.interfaceName,
            transportLabel = iface.transport.label,
            subnetCidr = iface.cidr,
            gatewayIp = iface.gatewayIp,
            vlanId = iface.vlanId,
            deviceCount = devices.size,
            vulnerabilityCount = allVulns.size,
            criticalCount = allVulns.count { it.severity == VulnerabilitySeverity.CRITICAL },
            highCount = allVulns.count { it.severity == VulnerabilitySeverity.HIGH },
            devicesJson = serializeDevices(devices)
        )
        return dao.insertScanSession(entity)
    }

    suspend fun loadSessionDevices(sessionId: Long): Pair<ScanSessionSummary, List<DiscoveredDevice>>? {
        val entity = dao.getScanSessionById(sessionId) ?: return null
        val summary = ScanSessionSummary(
            id = entity.id,
            timestampMs = entity.timestampMs,
            interfaceName = entity.interfaceName,
            transportLabel = entity.transportLabel,
            subnetCidr = entity.subnetCidr,
            gatewayIp = entity.gatewayIp,
            vlanId = entity.vlanId,
            deviceCount = entity.deviceCount,
            vulnerabilityCount = entity.vulnerabilityCount,
            criticalCount = entity.criticalCount,
            highCount = entity.highCount
        )
        return summary to deserializeDevices(entity.devicesJson)
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteScanSession(sessionId)
    }

    suspend fun clearHistory() {
        dao.clearAllSessions()
    }

    suspend fun saveDeviceNote(deviceKey: String, alias: String, notes: String) {
        dao.upsertDeviceNote(
            DeviceNoteEntity(
                deviceKey = deviceKey,
                customAlias = alias.trim(),
                notes = notes.trim()
            )
        )
    }

    private fun serializeDevices(devices: List<DiscoveredDevice>): String {
        val array = JSONArray()
        devices.forEach { d ->
            val obj = JSONObject().apply {
                put("ipAddress", d.ipAddress)
                put("ipv6Address", d.ipv6Address ?: "")
                put("macAddress", d.macAddress ?: "")
                put("macStatusNote", d.macStatusNote ?: "")
                put("hostname", d.hostname ?: "")
                put("netbiosName", d.netbiosName ?: "")
                put("customAlias", d.customAlias ?: "")
                put("customNotes", d.customNotes ?: "")
                put("manufacturer", d.manufacturer)
                put("ouiPrefix", d.ouiPrefix ?: "")
                put("category", d.category.name)
                put("rttMs", d.rttMs ?: -1)
                put("isGateway", d.isGateway)
                put("isLocalDevice", d.isLocalDevice)
                put("interfaceName", d.interfaceName)
                put("vlanId", d.vlanId ?: -1)
                put("discoveredAtMs", d.discoveredAtMs)

                val portsArr = JSONArray()
                d.openPorts.forEach { p ->
                    portsArr.put(JSONObject().apply {
                        put("port", p.port)
                        put("protocol", p.protocol)
                        put("serviceName", p.serviceName)
                        put("banner", p.banner ?: "")
                        put("riskLevel", p.riskLevel.name)
                        put("description", p.description)
                    })
                }
                put("openPorts", portsArr)

                val vulnsArr = JSONArray()
                d.vulnerabilities.forEach { v ->
                    vulnsArr.put(JSONObject().apply {
                        put("id", v.id)
                        put("title", v.title)
                        put("severity", v.severity.name)
                        put("cveOrCwe", v.cveOrCwe)
                        put("affectedPort", v.affectedPort ?: -1)
                        put("affectedService", v.affectedService)
                        put("description", v.description)
                        put("remediation", v.remediation)
                        put("deviceIp", v.deviceIp)
                        put("deviceName", v.deviceName)
                    })
                }
                put("vulnerabilities", vulnsArr)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun deserializeDevices(json: String): List<DiscoveredDevice> {
        val list = mutableListOf<DiscoveredDevice>()
        val array = JSONArray(json)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val portsArr = obj.optJSONArray("openPorts") ?: JSONArray()
            val ports = buildList {
                for (pIdx in 0 until portsArr.length()) {
                    val pObj = portsArr.getJSONObject(pIdx)
                    add(
                        OpenPortInfo(
                            port = pObj.getInt("port"),
                            protocol = pObj.optString("protocol", "TCP"),
                            serviceName = pObj.optString("serviceName", "Unknown"),
                            banner = pObj.optString("banner").takeIf { it.isNotBlank() },
                            riskLevel = runCatching {
                                VulnerabilitySeverity.valueOf(pObj.optString("riskLevel", "INFO"))
                            }.getOrDefault(VulnerabilitySeverity.INFO),
                            description = pObj.optString("description", "")
                        )
                    )
                }
            }
            val vulnsArr = obj.optJSONArray("vulnerabilities") ?: JSONArray()
            val vulns = buildList {
                for (vIdx in 0 until vulnsArr.length()) {
                    val vObj = vulnsArr.getJSONObject(vIdx)
                    val portVal = vObj.optInt("affectedPort", -1)
                    add(
                        VulnerabilityFinding(
                            id = vObj.optString("id"),
                            title = vObj.optString("title"),
                            severity = runCatching {
                                VulnerabilitySeverity.valueOf(vObj.optString("severity", "LOW"))
                            }.getOrDefault(VulnerabilitySeverity.LOW),
                            cveOrCwe = vObj.optString("cveOrCwe"),
                            affectedPort = if (portVal >= 0) portVal else null,
                            affectedService = vObj.optString("affectedService"),
                            description = vObj.optString("description"),
                            remediation = vObj.optString("remediation"),
                            deviceIp = vObj.optString("deviceIp"),
                            deviceName = vObj.optString("deviceName")
                        )
                    )
                }
            }
            val rttVal = obj.optInt("rttMs", -1)
            val vlanVal = obj.optInt("vlanId", -1)
            list.add(
                DiscoveredDevice(
                    ipAddress = obj.getString("ipAddress"),
                    ipv6Address = obj.optString("ipv6Address").takeIf { it.isNotBlank() },
                    macAddress = obj.optString("macAddress").takeIf { it.isNotBlank() },
                    macStatusNote = obj.optString("macStatusNote").takeIf { it.isNotBlank() },
                    hostname = obj.optString("hostname").takeIf { it.isNotBlank() },
                    netbiosName = obj.optString("netbiosName").takeIf { it.isNotBlank() },
                    customAlias = obj.optString("customAlias").takeIf { it.isNotBlank() },
                    customNotes = obj.optString("customNotes").takeIf { it.isNotBlank() },
                    manufacturer = obj.optString("manufacturer", "Unknown Vendor"),
                    ouiPrefix = obj.optString("ouiPrefix").takeIf { it.isNotBlank() },
                    category = runCatching {
                        DeviceCategory.valueOf(obj.optString("category", "UNKNOWN"))
                    }.getOrDefault(DeviceCategory.UNKNOWN),
                    rttMs = if (rttVal >= 0) rttVal else null,
                    isGateway = obj.optBoolean("isGateway", false),
                    isLocalDevice = obj.optBoolean("isLocalDevice", false),
                    interfaceName = obj.optString("interfaceName", ""),
                    vlanId = if (vlanVal >= 0) vlanVal else null,
                    openPorts = ports,
                    vulnerabilities = vulns,
                    discoveredAtMs = obj.optLong("discoveredAtMs", System.currentTimeMillis())
                )
            )
        }
        return list
    }
}
