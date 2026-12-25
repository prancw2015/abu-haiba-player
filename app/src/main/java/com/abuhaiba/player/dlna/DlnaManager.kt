package com.abuhaiba.player.dlna

import com.abuhaiba.player.data.DlnaDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.TimeUnit

object DlnaManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun discoverDevices(): List<DlnaDevice> = withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, DlnaDevice>()
        val searchMsg = buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: 239.255.255.250:1900\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            append("MX: 2\r\n")
            append("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)

        runCatching {
            val socket = DatagramSocket().apply { soTimeout = 2500 }
            val group = InetAddress.getByName("239.255.255.250")
            socket.send(DatagramPacket(searchMsg, searchMsg.size, group, 1900))

            val buffer = ByteArray(4096)
            val deadline = System.currentTimeMillis() + 3000L
            while (System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val response = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val location = extractHeader(response, "LOCATION") ?: continue
                    val usn = extractHeader(response, "USN") ?: location
                    if (found.containsKey(usn)) continue
                    val (friendlyName, controlUrl) = fetchDeviceDescription(location)
                    found[usn] = DlnaDevice(
                        usn = usn,
                        name = friendlyName ?: "شاشة ذكية DLNA",
                        locationUrl = location,
                        controlUrl = controlUrl
                    )
                } catch (_: Exception) {
                    break
                }
            }
            socket.close()
        }
        found.values.toList()
    }

    suspend fun castStreamUrl(
        device: DlnaDevice,
        streamUrl: String,
        title: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val control = device.controlUrl
                ?: throw IllegalStateException("تعذر تحديد عنوان التحكم بالبث على هذه الشاشة")
            val safeTitle = escapeXml(title)
            val safeUrl = escapeXml(streamUrl)

            val setUriSoap = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                      <InstanceID>0</InstanceID>
                      <CurrentURI>$safeUrl</CurrentURI>
                      <CurrentURIMetaData>&lt;DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"&gt;&lt;item id="0" parentID="-1" restricted="1"&gt;&lt;dc:title&gt;$safeTitle&lt;/dc:title&gt;&lt;upnp:class&gt;object.item.videoItem&lt;/upnp:class&gt;&lt;/item&gt;&lt;/DIDL-Lite&gt;</CurrentURIMetaData>
                    </u:SetAVTransportURI>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()
            sendSoap(control, "urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI", setUriSoap)

            val playSoap = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:Play xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                      <InstanceID>0</InstanceID>
                      <Speed>1</Speed>
                    </u:Play>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()
            sendSoap(control, "urn:schemas-upnp-org:service:AVTransport:1#Play", playSoap)
            "تم إرسال البث إلى ${device.name}"
        }
    }

    suspend fun stopCasting(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val control = device.controlUrl ?: return@runCatching
            val stopSoap = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:Stop xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                      <InstanceID>0</InstanceID>
                    </u:Stop>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()
            sendSoap(control, "urn:schemas-upnp-org:service:AVTransport:1#Stop", stopSoap)
        }
    }

    private fun fetchDeviceDescription(locationUrl: String): Pair<String?, String?> {
        return runCatching {
            val req = Request.Builder().url(locationUrl).build()
            client.newCall(req).execute().use { resp ->
                val xml = resp.body?.string().orEmpty()
                val name = Regex("<friendlyName>([^<]+)</friendlyName>").find(xml)?.groupValues?.get(1)
                val avBlock = xml.substringAfter("AVTransport:1", "")
                val relControl = Regex("<controlURL>([^<]+)</controlURL>").find(avBlock)?.groupValues?.get(1)
                val absControl = relControl?.let { URL(URL(locationUrl), it).toString() }
                name to absControl
            }
        }.getOrDefault(null to null)
    }

    private fun sendSoap(url: String, soapAction: String, bodyXml: String) {
        val req = Request.Builder()
            .url(url)
            .header("SOAPACTION", "\"$soapAction\"")
            .post(bodyXml.toRequestBody("text/xml; charset=\"utf-8\"".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("خطأ DLNA HTTP ${resp.code}")
        }
    }

    private fun extractHeader(response: String, header: String): String? {
        return response.lineSequence()
            .firstOrNull { it.startsWith("$header:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
