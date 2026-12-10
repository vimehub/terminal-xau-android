package com.vimehub.terminalxau

import android.content.BroadcastReceiver
import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Ambil kalender ekonomi tiap hari dari feed publik Forex Factory (JSON mingguan),
 * lalu jadwalkan notifikasi tahapan untuk event berdampak tinggi/menengah
 * (USD High/Medium + GBP/EUR High) dalam jam WIB.
 *
 * Bila feed gagal diakses, jadwal bawaan (Stages) tetap aktif sebagai fallback.
 */
object CalendarSync {
    private val FEEDS = listOf(
        "https://nfs.faireconomy.media/ff_calendar_thisweek.json",
        "https://nfs.faireconomy.media/ff_calendar_nextweek.json"
    )
    private val ZONE: ZoneId = ZoneId.of("Asia/Jakarta")
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm", Locale("id", "ID"))
    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))

    data class Result(val ok: Boolean, val eventCount: Int, val nextLabel: String)

    private data class Event(val ts: Long, val country: String, val titles: MutableList<String>, var impact: String)

    fun refreshAsync(context: Context, onDone: ((Result) -> Unit)? = null) {
        val app = context.applicationContext
        thread {
            val result = try {
                refresh(app)
            } catch (_: Exception) {
                Result(false, 0, "")
            }
            onDone?.invoke(result)
        }
    }

    fun refresh(context: Context): Result {
        val now = System.currentTimeMillis()
        val horizon = now + 8L * 24 * 60 * 60 * 1000
        val grouped = LinkedHashMap<String, Event>()
        var anyFeedOk = false

        for (feed in FEEDS) {
            val body = fetch(feed) ?: continue
            anyFeedOk = true
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val country = o.optString("country")
                val impact = o.optString("impact")
                val wanted = (country == "USD" && (impact == "High" || impact == "Medium")) ||
                    ((country == "GBP" || country == "EUR") && impact == "High")
                if (!wanted) continue
                val ts = try {
                    OffsetDateTime.parse(o.optString("date")).toInstant().toEpochMilli()
                } catch (_: Exception) {
                    continue
                }
                if (ts < now - 5 * 60 * 1000 || ts > horizon) continue
                val key = "$country|$ts"
                val ev = grouped.getOrPut(key) { Event(ts, country, mutableListOf(), impact) }
                val title = o.optString("title")
                if (title.isNotEmpty() && title !in ev.titles) ev.titles.add(title)
                if (impact == "High") ev.impact = "High"
            }
        }

        if (!anyFeedOk) {
            saveStatus(context, "Kalender online gagal diambil, jadwal bawaan tetap aktif.")
            return Result(false, 0, "")
        }

        val events = grouped.values.sortedBy { it.ts }
        for (ev in events) scheduleEvent(context, ev)

        val next = events.firstOrNull { it.ts > now }
        val nextLabel = if (next == null) {
            "Belum ada event besar 8 hari ke depan."
        } else {
            val at = Instant.ofEpochMilli(next.ts).atZone(ZONE)
            "Berikutnya: ${next.titles.joinToString(", ")} (${next.country}) ${DATE_FMT.format(at)} ${TIME_FMT.format(at)} WIB."
        }
        saveStatus(context, "Kalender diperbarui: ${events.size} event terjadwal. $nextLabel")
        return Result(true, events.size, nextLabel)
    }

    private fun scheduleEvent(context: Context, ev: Event) {
        val name = ev.titles.joinToString(", ")
        val at = Instant.ofEpochMilli(ev.ts).atZone(ZONE)
        val clock = TIME_FMT.format(at)
        val stages = listOf(
            Triple(-30, "$name 30 menit lagi ($clock WIB)", "Siap-siap, cek chart dan lot. Event ${ev.country} jam $clock WIB."),
            Triple(-5, "$name 5 menit lagi ($clock WIB)", "Jangan entry baru. Tunggu rilis jam $clock WIB."),
            Triple(0, "$name rilis ($clock WIB)", "Berita keluar. Jangan kejar spike pertama, tunggu candle M5 tutup."),
            Triple(5, "Nilai arah buy/sell ($name)", "Candle M5 pertama tutup. Nilai berita + chart: buy, sell, atau tunggu. Bukan order otomatis.")
        )
        for ((offsetMin, title, body) in stages) {
            val time = ev.ts + offsetMin * 60_000L
            if (time <= System.currentTimeMillis()) continue
            val id = 10_000 + ((ev.country + ev.ts + offsetMin).hashCode() and 0x3fffffff)
            Scheduler.scheduleAt(context, id, time, title, body)
        }
    }

    private fun fetch(url: String): String? {
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "TerminalXAU-Android/1.1")
            if (conn.responseCode != 200) {
                conn.disconnect()
                null
            } else {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                text
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveStatus(context: Context, text: String) {
        context.getSharedPreferences("terminal_xau", Context.MODE_PRIVATE)
            .edit()
            .putString("calendar_status", text)
            .putLong("calendar_sync_at", System.currentTimeMillis())
            .apply()
    }

    fun lastStatus(context: Context): String {
        return context.getSharedPreferences("terminal_xau", Context.MODE_PRIVATE)
            .getString("calendar_status", "") ?: ""
    }
}

class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: android.content.Intent) {
        val pending = goAsync()
        val app = context.applicationContext
        thread {
            try {
                Scheduler.scheduleAll(app)
                CalendarSync.refresh(app)
            } catch (_: Exception) {
                // Jadwal bawaan tetap aktif; percobaan berikutnya besok / saat aplikasi dibuka.
            } finally {
                pending.finish()
            }
        }
    }
}
