package tv.zman.display.power

import android.content.Context
import android.util.Log
import tv.zman.display.data.Settings
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL

private const val Tag = "DisplayTvPower"
private const val EcpPort = 8060

/**
 * Switches a Roku TV on and off over the network, with Roku's External Control Protocol (the
 * same one the Roku phone app uses). Roku TVs ignore the HDMI-CEC "standby" from the Streamer,
 * so this is the only reliable way to switch them off.
 *
 * The TV needs Settings → System → Advanced system settings → Control by mobile apps →
 * Network access set to Default (otherwise it answers 403), and Fast TV start on so it still
 * listens while off.
 *
 * The TV is found on the network by itself and its address remembered. The "RokuTvAddress"
 * setting picks a specific TV instead. Calls block on the network: never use the main thread.
 */
object RokuTv {
    const val PowerOn = "PowerOn"
    const val PowerOff = "PowerOff"

    /** Presses [key] on the Roku TV's remote. False if there's no Roku TV or it refused. */
    fun press(context: Context, settings: Settings, key: String): Boolean {
        settings.rokuTvAddress?.let { return post(it, key) == 200 }

        val prefs = context.getSharedPreferences("roku", Context.MODE_PRIVATE)
        val saved = prefs.getString("address", null)
        if (saved != null) {
            val code = post(saved, key)
            if (code != null) return code == 200
        }

        // Not found where it was last time (or never looked): look for it.
        val found = discover() ?: return false.also { Log.i(Tag, "No Roku TV found on the network") }
        prefs.edit().putString("address", found).apply()
        return post(found, key) == 200
    }

    /** The HTTP status, or null if the TV couldn't be reached. */
    private fun post(address: String, key: String): Int? = try {
        val connection = URL("http://$address:$EcpPort/keypress/$key").openConnection() as HttpURLConnection
        connection.connectTimeout = 3_000
        connection.readTimeout = 3_000
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setFixedLengthStreamingMode(0)
        try {
            connection.outputStream.close()
            connection.responseCode.also { code ->
                if (code == 403) {
                    Log.w(Tag, "Roku TV at $address refused $key: set Control by mobile apps → Network access to Default")
                } else {
                    Log.i(Tag, "Roku TV at $address: $key → $code")
                }
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        Log.i(Tag, "Roku TV at $address not reachable: $e")
        null
    }

    /** Asks the network for Roku devices (SSDP) and returns the address of the first that's a TV. */
    private fun discover(): String? = try {
        DatagramSocket().use { socket ->
            socket.soTimeout = 2_000
            val search = "M-SEARCH * HTTP/1.1\r\nHost: 239.255.255.250:1900\r\nMan: \"ssdp:discover\"\r\n" +
                "ST: roku:ecp\r\nMX: 2\r\n\r\n"
            val bytes = search.toByteArray()
            socket.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName("239.255.255.250"), 1900))

            val buffer = ByteArray(2048)
            generateSequence {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    locationPattern.find(String(buffer, 0, packet.length))?.groupValues?.get(1) ?: ""
                } catch (e: SocketTimeoutException) {
                    null
                }
            }
                .filter { it.isNotEmpty() }
                .distinct()
                .firstOrNull(::isTv)
                ?.also { Log.i(Tag, "Found Roku TV at $it") }
        }
    } catch (e: IOException) {
        null
    }

    private fun isTv(address: String): Boolean = try {
        val connection = URL("http://$address:$EcpPort/query/device-info").openConnection() as HttpURLConnection
        connection.connectTimeout = 2_000
        connection.readTimeout = 2_000
        try {
            connection.inputStream.bufferedReader().use { it.readText() }.contains("<is-tv>true</is-tv>")
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        false
    }

    private val locationPattern = Regex("""(?im)^location:\s*http://([^:/\s]+)""")
}
