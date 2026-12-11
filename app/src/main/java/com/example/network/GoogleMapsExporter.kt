package com.example.network

import com.example.model.WifiAccessPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object GoogleMapsExporter {

    /**
     * Generates a KML 2.2 document compatible with Google My Maps (mymaps.google.com -> Import)
     * and Google Earth. Only access points with valid GPS coordinates are included as Placemarks.
     */
    fun toKml(aps: List<WifiAccessPoint>): String {
        val mappable = aps.filter { it.hasGps }
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<kml xmlns="http://www.opengis.net/kml/2.2">""")
        sb.appendLine("  <Document>")
        sb.appendLine("    <name>WireScope Wi-Fi GPS Survey</name>")
        sb.appendLine("    <description>Discovered Wi-Fi access points exported from WireScope (${mappable.size} geolocated APs)</description>")

        // Color-coded map pin styles for Google My Maps
        appendIconStyle(sb, "style_open", "http://maps.google.com/mapfiles/kml/paddle/red-circle.png")
        appendIconStyle(sb, "style_secure", "http://maps.google.com/mapfiles/kml/paddle/blu-circle.png")
        appendIconStyle(sb, "style_6ghz", "http://maps.google.com/mapfiles/kml/paddle/ylw-circle.png")

        mappable.forEach { ap ->
            val styleId = when {
                ap.isOpenNetwork -> "#style_open"
                ap.bandLabel == "6 GHz" -> "#style_6ghz"
                else -> "#style_secure"
            }
            val timestampIso = isoFormat.format(Date(ap.lastSeenMs))
            val accuracyStr = ap.accuracyMeters?.let { String.format(Locale.US, "%.1f m", it) } ?: "N/A"
            val descHtml = buildString {
                append("BSSID: ${ap.bssid}\n")
                append("Vendor: ${ap.manufacturer}\n")
                append("Security: ${ap.securityLabel}\n")
                append("Signal: ${ap.rssiDbm} dBm\n")
                append("Band / Channel: ${ap.bandLabel} • Ch ${ap.channel} (${ap.frequencyMhz} MHz, ${ap.channelWidthLabel})\n")
                append("GPS Accuracy: $accuracyStr\n")
                append("Seen Count: ${ap.seenCount}\n")
                append("Last Seen: $timestampIso")
            }

            sb.appendLine("    <Placemark>")
            sb.appendLine("      <name>${escapeXml(ap.ssid)}</name>")
            sb.appendLine("      <styleUrl>$styleId</styleUrl>")
            sb.appendLine("      <description>${escapeXml(descHtml)}</description>")
            sb.appendLine("      <ExtendedData>")
            appendExtendedData(sb, "BSSID", ap.bssid)
            appendExtendedData(sb, "Security", ap.securityLabel)
            appendExtendedData(sb, "RSSI_dBm", ap.rssiDbm.toString())
            appendExtendedData(sb, "Band", ap.bandLabel)
            appendExtendedData(sb, "Channel", ap.channel.toString())
            appendExtendedData(sb, "Frequency_MHz", ap.frequencyMhz.toString())
            appendExtendedData(sb, "Manufacturer", ap.manufacturer)
            appendExtendedData(sb, "Accuracy_m", ap.accuracyMeters?.let { String.format(Locale.US, "%.1f", it) } ?: "")
            appendExtendedData(sb, "SeenCount", ap.seenCount.toString())
            appendExtendedData(sb, "Timestamp", timestampIso)
            sb.appendLine("      </ExtendedData>")
            sb.appendLine("      <Point>")
            // KML coordinate order is longitude,latitude,altitude
            sb.appendLine(
                String.format(
                    Locale.US,
                    "        <coordinates>%.6f,%.6f,0</coordinates>",
                    ap.longitude!!,
                    ap.latitude!!
                )
            )
            sb.appendLine("      </Point>")
            sb.appendLine("    </Placemark>")
        }

        sb.appendLine("  </Document>")
        sb.appendLine("</kml>")
        return sb.toString()
    }

    /**
     * Generates a CSV file with Latitude and Longitude columns that can be directly imported
     * into Google My Maps (Import -> CSV -> Select Latitude/Longitude columns).
     */
    fun toCsv(aps: List<WifiAccessPoint>): String {
        val mappable = aps.filter { it.hasGps }
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("Name,Latitude,Longitude,BSSID,RSSI_dBm,Band,Channel,Frequency_MHz,Width,Security,Manufacturer,Accuracy_m,Seen_Count,Last_Seen_UTC")
        mappable.forEach { ap ->
            val row = listOf(
                ap.ssid,
                String.format(Locale.US, "%.6f", ap.latitude!!),
                String.format(Locale.US, "%.6f", ap.longitude!!),
                ap.bssid,
                ap.rssiDbm.toString(),
                ap.bandLabel,
                ap.channel.toString(),
                ap.frequencyMhz.toString(),
                ap.channelWidthLabel,
                ap.securityLabel,
                ap.manufacturer,
                ap.accuracyMeters?.let { String.format(Locale.US, "%.1f", it) } ?: "",
                ap.seenCount.toString(),
                isoFormat.format(Date(ap.lastSeenMs))
            ).joinToString(",") { escapeCsv(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    private fun appendIconStyle(sb: StringBuilder, id: String, href: String) {
        sb.appendLine("""    <Style id="$id">""")
        sb.appendLine("      <IconStyle>")
        sb.appendLine("        <scale>1.0</scale>")
        sb.appendLine("        <Icon><href>$href</href></Icon>")
        sb.appendLine("      </IconStyle>")
        sb.appendLine("    </Style>")
    }

    private fun appendExtendedData(sb: StringBuilder, name: String, value: String) {
        sb.appendLine("""        <Data name="${escapeXml(name)}"><value>${escapeXml(value)}</value></Data>""")
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun escapeCsv(field: String): String {
        val needsQuotes = field.contains(',') || field.contains('"') || field.contains('\n') || field.contains('\r')
        return if (needsQuotes) "\"${field.replace("\"", "\"\"")}\"" else field
    }
}
