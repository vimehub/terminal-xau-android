package com.vimehub.terminalxau

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannel(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(255, 248, 220))
        }
        status = TextView(this).apply {
            text = "Terminal XAU • Notif CPI WIB: 20.25 • 20.30 • 20.35 • 20.45\nBuy/sell dinilai dari CPI + chart jam 20.35, bukan order otomatis."
            textSize = 15f
            setTextColor(Color.rgb(30, 30, 30))
            setPadding(28, 22, 28, 12)
        }
        root.addView(status)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 0, 20, 14)
        }
        val enable = Button(this).apply {
            text = "Aktifkan Notif"
            setOnClickListener { enableNotifications() }
        }
        val test = Button(this).apply {
            text = "Tes Notif"
            setOnClickListener {
                Notifier.show(this@MainActivity, 99, "Tes notif Terminal XAU", "Notif bunyi/getar aktif. Jadwal CPI ikut jam WIB.")
            }
        }
        row.addView(enable, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(test, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(row)

        webView = WebView(this).apply {
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            loadUrl("https://xau.gemu.dev")
        }
        root.addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        Scheduler.scheduleAll(this)
        updateStatus()
    }

    private fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        if (Build.VERSION.SDK_INT >= 31 && !Scheduler.canExact(this)) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                Toast.makeText(this, "Izinkan alarm tepat waktu di Pengaturan aplikasi", Toast.LENGTH_LONG).show()
            }
        }
        Scheduler.scheduleAll(this)
        updateStatus()
        Toast.makeText(this, "Jadwal notif CPI dipasang (WIB)", Toast.LENGTH_SHORT).show()
    }

    private fun updateStatus() {
        val notif = if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) "izin notif OK" else "izin notif belum diberikan"
        val exact = if (Scheduler.canExact(this)) "alarm tepat OK" else "alarm tepat belum diizinkan"
        status.text = "Terminal XAU • $notif • $exact\nNotif CPI WIB: 20.25 • 20.30 • 20.35 • 20.45. Buy/sell dinilai jam 20.35."
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updateStatus()
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
