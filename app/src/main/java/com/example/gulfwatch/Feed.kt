package com.example.gulfwatch

import android.content.Context
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Feed {
    // Public ADS-B feed returning only aircraft tagged military (worldwide).
    private const val MIL_URL = "https://api.adsb.lol/v2/mil"
    // Rough GCC bounding box and the ICAO address block allocated to US military aircraft.
    private val LAT = 16.0..30.5
    private val LON = 43.0..60.5
    private val US_MIL = 0xAE0000..0xAFFFFF

    private val NEWS = listOf(
        Triple("BBC World", "https://feeds.bbci.co.uk/news/world/rss.xml", 6),
        Triple("Al Jazeera", "https://www.aljazeera.com/xml/rss/all.xml", 6)
    )

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "GulfWatch/1.0")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    // Rough role guess from the ICAO type code.
    private fun cat(t: String): String = when {
        t.startsWith("K35") || t.startsWith("K46") || t.startsWith("KC") || t.startsWith("K10") -> "tank"
        t.startsWith("P8") || t.startsWith("P3") -> "pat"
        t.startsWith("E3") || t.startsWith("E8") || t.startsWith("E6") || t.startsWith("E2") -> "awacs"
        t.startsWith("MQ") || t.startsWith("RQ") || t.startsWith("Q4") || t.startsWith("Q9") -> "uav"
        t.startsWith("C") -> "air"
        else -> "oth"
    }

    private fun flights(): JSONArray {
        val ac = JSONObject(get(MIL_URL)).optJSONArray("ac") ?: return JSONArray()
        val out = JSONArray()
        for (i in 0 until ac.length()) {
            val a = ac.getJSONObject(i)
            val hex = a.optString("hex", "").toIntOrNull(16) ?: continue
            val lat = a.optDouble("lat", Double.NaN)
            val lon = a.optDouble("lon", Double.NaN)
            val alt = a.opt("alt_baro") as? Number ?: continue
            if (hex !in US_MIL || lat.isNaN() || lon.isNaN() || lat !in LAT || lon !in LON) continue
            val t = a.optString("t", "?").uppercase()
            out.put(
                JSONArray()
                    .put(a.optString("flight", "").trim().ifEmpty { a.optString("hex") })
                    .put(t)
                    .put(cat(t))
                    .put(Math.round(alt.toDouble() / 100).toInt())
                    .put(Math.round(a.optDouble("gs", 0.0)).toInt())
                    .put(Math.round(lat * 100) / 100.0)
                    .put(Math.round(lon * 100) / 100.0)
                    .put(Math.round(a.optDouble("track", 0.0)).toInt())
            )
        }
        return out
    }

    private fun ago(s: String): String = try {
        val t = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).parse(s.trim())!!.time
        val m = (System.currentTimeMillis() - t) / 60000
        if (m < 60) "$m min ago" else if (m < 1440) "${m / 60} h ago" else "${m / 1440} d ago"
    } catch (e: Exception) { "" }

    private fun news(name: String, url: String, max: Int): JSONArray {
        val p = Xml.newPullParser()
        p.setInput(StringReader(get(url)))
        val items = JSONArray()
        var inItem = false
        var title = ""; var link = ""; var pub = ""; var cat = ""
        var e = p.eventType
        while (e != XmlPullParser.END_DOCUMENT && items.length() < max) {
            if (e == XmlPullParser.START_TAG) {
                when (p.name) {
                    "item" -> { inItem = true; title = ""; link = ""; pub = ""; cat = "" }
                    "title" -> if (inItem) title = p.nextText()
                    "link" -> if (inItem) link = p.nextText()
                    "pubDate" -> if (inItem) pub = p.nextText()
                    "category" -> if (inItem && cat.isEmpty()) cat = p.nextText()
                }
            } else if (e == XmlPullParser.END_TAG && p.name == "item") {
                inItem = false
                items.put(JSONArray().put(title.trim()).put(ago(pub)).put(cat.trim()).put(link.trim()))
            }
            e = p.next()
        }
        return JSONArray().put(name).put(items)
    }

    /** Fetches flights and news, keeps a 12-hour count history, and caches one JSON blob for the page. */
    fun refresh(ctx: Context) {
        val sp = ctx.getSharedPreferences("feed", Context.MODE_PRIVATE)
        val msgs = ArrayList<String>()
        val fl = try { flights() } catch (e: Exception) { msgs.add("Flight feed unavailable."); null }
        val nw = JSONArray()
        for ((n, u, m) in NEWS) {
            try { nw.put(news(n, u, m)) } catch (e: Exception) { msgs.add("$n unavailable.") }
        }
        val hist = sp.getString("hist", "")!!.split(",").filter { it.isNotEmpty() }.toMutableList()
        val now = System.currentTimeMillis()
        if (fl != null && now - sp.getLong("histT", 0L) > 50 * 60 * 1000L) {
            hist.add(fl.length().toString())
            while (hist.size > 12) hist.removeAt(0)
            sp.edit().putString("hist", hist.joinToString(",")).putLong("histT", now).apply()
        }
        val act = JSONArray()
        hist.forEach { act.put(it.toInt()) }
        if (act.length() == 0 && fl != null) act.put(fl.length())
        val o = JSONObject()
            .put("upd", DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()))
            .put("msg", if (msgs.isEmpty()) "Live data from public ADS-B and RSS feeds." else msgs.joinToString(" "))
            .put("F", fl ?: JSONArray())
            .put("ACT", act)
            .put("NEWS", nw)
        sp.edit().putString("json", o.toString()).apply()
    }

    fun cachedJson(ctx: Context): String? =
        ctx.getSharedPreferences("feed", Context.MODE_PRIVATE).getString("json", null)
}
