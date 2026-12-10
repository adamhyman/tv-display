package tv.zman.display.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

/**
 * Loads the shul's data from a Google Sheet shared as "Anyone with the link can view".
 *
 * Each tab is downloaded as CSV and saved on the device, so the display keeps working
 * from the last good copy if the internet goes down. With no sheet ID configured,
 * the sample tabs in sheet-template/ are used as demo data.
 */
class SheetRepository(private val context: Context, private val sheetId: String) {

    private var lastUpdated: Instant? = null

    suspend fun load(): ShulData = withContext(Dispatchers.IO) {
        val isDemo = sheetId.isBlank()
        var allDownloaded = true

        fun rows(tab: String): List<List<String>> {
            val text = if (isDemo) {
                demoText(tab)
            } else {
                download(tab)?.also { cacheFile(tab).writeText(it) }
                    ?: run {
                        allDownloaded = false
                        savedText(tab)
                    }
            }
            return dataRows(text)
        }

        val settings = settingsFrom(rows("Settings"))
        val davening = rows("Davening").map { DaveningTime(it.col(0), it.col(1), it.col(2)) }
        val memorial = rows("Memorial").map {
            MemorialEntry(
                englishName = it.col(0),
                hebrewName = it.col(1),
                day = it.col(2).toIntOrNull()?.takeIf { day -> day in 1..30 },
                month = HebrewMonth.parse(it.col(3)),
                year = it.col(4),
            )
        }

        if (!isDemo && allDownloaded) lastUpdated = Instant.now()
        ShulData(settings, davening, memorial, isDemo, lastUpdated, isOffline = !isDemo && !allDownloaded)
    }

    /** The Settings tab as last downloaded (or the demo data), without going online. */
    fun savedSettings(): Settings =
        settingsFrom(dataRows(if (sheetId.isBlank()) demoText("Settings") else savedText("Settings")))

    private fun settingsFrom(rows: List<List<String>>) = Settings(rows.map { it.col(0) to it.col(1) })

    /** The rows of a tab's CSV, without the header row and blank rows. */
    private fun dataRows(text: String) = parseCsv(text).drop(1)
        .map { row -> row.map { it.trim() } }
        .filter { row -> row.any { it.isNotEmpty() } }

    private fun demoText(tab: String) = context.assets.open("$tab.csv").bufferedReader().use { it.readText() }

    private fun savedText(tab: String) = cacheFile(tab).takeIf { it.exists() }?.readText().orEmpty()

    /**
     * Downloads a tab as CSV. The export URL returns values exactly as typed, but needs the
     * tab's numeric ID (gid). The gviz URL finds tabs by name, but drops values that don't
     * match a column's majority type (e.g. text in the mostly-numeric Settings "Value" column),
     * so it's only a fallback.
     */
    private fun download(tab: String): String? {
        val gid = tabGids()[tab]
        val url = if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$sheetId/gviz/tq?tqx=out:csv&headers=1&sheet=" +
                URLEncoder.encode(tab, "UTF-8")
        }
        // A sheet that isn't shared redirects to a sign-in page instead of returning CSV.
        return fetch(url) { it.contains("csv") }
    }

    /** Tab name → gid, read from the sheet's public HTML view. */
    private fun tabGids(): Map<String, String> {
        val html = fetch("https://docs.google.com/spreadsheets/d/$sheetId/htmlview") { it.contains("html") }
            ?: return emptyMap()
        return tabPattern.findAll(html).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun fetch(url: String, acceptContentType: (String) -> Boolean): String? = try {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        try {
            if (connection.responseCode == 200 && acceptContentType(connection.contentType.orEmpty())) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: IOException) {
        null
    }

    private fun cacheFile(tab: String) = File(context.filesDir, "sheet-$tab.csv")

    private fun List<String>.col(index: Int) = getOrElse(index) { "" }

    private companion object {
        // Matches entries like: items.push({name: "Settings", pageUrl: "...", gid: "0", ...
        val tabPattern = Regex("""name: "([^"]+)", pageUrl: "[^"]*", gid: "(\d+)"""")
    }
}
