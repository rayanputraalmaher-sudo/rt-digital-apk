package com.rt009.ertdigital

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.*
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ErtNotificationService : Service() {

    companion object {
        private const val CHANNEL_SERVICE = "ert_monitor_service"
        private const val CHANNEL_ALERT = "ert_digital_alerts"
        private const val NOTIF_SERVICE_ID = 3001
    }

    private val handler = Handler(Looper.getMainLooper())
    private var isPolling = false
    private var firstRun = true
    private var notifCounter = 3100
    private val seenKeys = mutableSetOf<String>()

    private val pollRunnable = object : Runnable {
        override fun run() {
            pollGoogleSheet()
            handler.postDelayed(this, 20000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIF_SERVICE_ID, buildServiceNotification())
        if (!isPolling) {
            isPolling = true
            handler.post(pollRunnable)
        }
        return START_STICKY
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SERVICE,
                    "Layanan E-RT Digital",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            val alertCh = NotificationChannel(
                CHANNEL_ALERT,
                "Pengumuman, Pengaduan & Surat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setSound(
                    uri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(alertCh)
        }
    }

    private fun buildServiceNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("E-RT Digital Aktif")
            .setContentText("Memantau pengumuman, pengaduan & surat warga")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    private fun showAlert(title: String, message: String) {
        val openIntent = PendingIntent.getActivity(
            this, notifCounter,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(notifCounter++, notif)
    }

    private fun checkCategory(data: JSONObject, key: String, titlePrefix: String, fields: List<String>) {
        val arr: JSONArray = data.optJSONArray(key) ?: return
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val rowId = row.optString("id", "").ifEmpty { "${key}_$i" }
            val unique = "$key:$rowId"
            if (!seenKeys.contains(unique)) {
                seenKeys.add(unique)
                if (!firstRun) {
                    val text = fields.mapNotNull { f ->
                        row.optString(f, "").trim().takeIf { it.isNotEmpty() }
                    }.joinToString(" · ").ifEmpty { "Data baru tersedia — ketuk untuk melihat" }
                    showAlert(titlePrefix, text)
                }
            }
        }
    }

    private fun pollGoogleSheet() {
        val prefs = getSharedPreferences("ert_digital_prefs", MODE_PRIVATE)
        val gasUrl = prefs.getString("gas_url", "") ?: ""
        if (gasUrl.isBlank()) return

        Thread {
            try {
                val conn = (URL(gasUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                if (conn.responseCode != 200) return@Thread
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(body)
                if (json.optString("status") != "ok") return@Thread
                val data = json.optJSONObject("data") ?: return@Thread

                checkCategory(data, "pengumuman", "📢 Pengumuman Baru RT", listOf("judul", "isi", "kategori"))
                checkCategory(data, "pengaduan", "⚠️ Pengaduan Warga Baru", listOf("judul", "nama", "pelapor", "pesan", "isi"))
                checkCategory(data, "surat", "📄 Permohonan Surat Baru", listOf("jenis", "nama", "pemohon", "status"))
                checkCategory(data, "kegiatan", "📅 Kegiatan Warga Baru", listOf("judul", "nama", "tanggal", "lokasi"))
                checkCategory(data, "laporan_warga", "📝 Laporan Warga Baru", listOf("judul", "nama", "keterangan", "isi"))

                firstRun = false
            } catch (_: Exception) {
                // Ignore transient errors
            }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(pollRunnable)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
