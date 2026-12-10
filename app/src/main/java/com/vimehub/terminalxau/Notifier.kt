package com.vimehub.terminalxau

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

data class Stage(
    val id: Int,
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val title: String,
    val body: String
)

object Stages {
    val all = listOf(
        // CPI AS — Kamis, 10 Desember 2026 (WIB)
        Stage(1, 2026, 12, 10, 20, 25, "CPI 5 menit lagi (20.25 WIB)", "Siap-siap, jangan entry baru. Tunggu CPI rilis 20.30 WIB."),
        Stage(2, 2026, 12, 10, 20, 30, "CPI AS rilis (20.30 WIB)", "Angka CPI keluar. Jangan kejar spike pertama, tunggu candle M5 tutup 20.35."),
        Stage(3, 2026, 12, 10, 20, 35, "Nilai arah buy/sell (20.35 WIB)", "Candle M5 pertama tutup. Nilai CPI + chart: buy, sell, atau tunggu. Bukan order otomatis."),
        Stage(4, 2026, 12, 10, 20, 45, "Evaluasi CPI (20.45 WIB)", "Evaluasi posisi/arah. Jangan kejar harga kalau sudah jauh."),
        // GDP Inggris m/m — Jumat, 11 Desember 2026 (WIB)
        Stage(5, 2026, 12, 11, 13, 30, "GDP Inggris 30 menit lagi (13.30 WIB)", "Siap-siap, cek chart dan lot. GDP Inggris m/m rilis 14.00 WIB."),
        Stage(6, 2026, 12, 11, 13, 55, "GDP Inggris 5 menit lagi (13.55 WIB)", "Jangan entry baru. Tunggu GDP Inggris rilis 14.00 WIB."),
        Stage(7, 2026, 12, 11, 14, 0, "GDP Inggris rilis (14.00 WIB)", "Angka GDP Inggris keluar. Jangan kejar spike pertama, tunggu candle M5 tutup 14.05."),
        Stage(8, 2026, 12, 11, 14, 5, "Nilai arah buy/sell (14.05 WIB)", "Candle M5 pertama tutup. Nilai GDP Inggris + chart: buy, sell, atau tunggu. Bukan order otomatis."),
        // Pidato FOMC Member Waller — Sabtu, 12 Desember 2026 (WIB)
        Stage(9, 2026, 12, 12, 1, 30, "Pidato Waller 30 menit lagi (01.30 WIB)", "Siap-siap, cek chart dan lot. Pidato FOMC Member Waller mulai 02.00 dini hari WIB."),
        Stage(10, 2026, 12, 12, 1, 55, "Pidato Waller 5 menit lagi (01.55 WIB)", "Jangan entry baru. Tunggu pidato FOMC Member Waller mulai 02.00 dini hari WIB."),
        Stage(11, 2026, 12, 12, 2, 0, "Pidato Waller mulai (02.00 WIB)", "Pidato FOMC Member Waller mulai. Waspada gerakan emas, jangan kejar spike pertama.")
    )
}

object Scheduler {
    fun canExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun scheduleAt(context: Context, id: Int, time: Long, title: String, body: String) {
        if (time <= System.currentTimeMillis()) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("id", id)
            putExtra("title", title)
            putExtra("body", body)
        }
        val pi = PendingIntent.getBroadcast(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }

    /** Alarm harian 00.05 WIB untuk mengambil kalender ekonomi terbaru. */
    fun scheduleDailyRefresh(context: Context) {
        val zone = ZoneId.of("Asia/Jakarta")
        val now = java.time.ZonedDateTime.now(zone)
        var next = now.toLocalDate().atTime(0, 5).atZone(zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 9001, Intent(context, RefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val time = next.toInstant().toEpochMilli()
        if (canExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }

    fun scheduleAll(context: Context) {
        val zone = ZoneId.of("Asia/Jakarta")
        for (stage in Stages.all) {
            val time = LocalDateTime.of(stage.year, stage.month, stage.day, stage.hour, stage.minute)
                .atZone(zone).toInstant().toEpochMilli()
            scheduleAt(context, stage.id, time, stage.title, stage.body)
        }
        scheduleDailyRefresh(context)
    }
}

object Notifier {
    private const val CHANNEL = "terminal_xau_event"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(CHANNEL, "Pantauan Event XAU", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Notifikasi jadwal buy/sell event ekonomi Terminal XAU"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 150, 300)
            setSound(sound, attrs)
        }
        nm.createNotificationChannel(channel)
    }

    fun show(context: Context, id: Int, title: String, body: String) {
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notification)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 1)
        val title = intent.getStringExtra("title") ?: "Terminal XAU"
        val body = intent.getStringExtra("body") ?: "Cek Terminal XAU."
        Notifier.show(context, id, title, body)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.scheduleAll(context)
        CalendarSync.refreshAsync(context)
    }
}
