package com.pulse.locator

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.util.Base64
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class LocationForegroundService : Service(), LocationListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: PrefsManager
    private lateinit var api: SupabaseApi
    private var locationManager: LocationManager? = null
    private var lastLocation: Location? = null
    private var syncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(this)
        api = SupabaseApi(prefs)
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildKeepAliveNotification(prefs.status))
        startLocationUpdates()
        startSyncLoop()
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        try {
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            locationManager?.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                2000L,
                1f,
                this
            )
            locationManager?.requestLocationUpdates(
                LocationManager.NETWORK_PROVIDER,
                3000L,
                2f,
                this
            )
            lastLocation = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            lastLocation?.let {
                prefs.lastLat = it.latitude
                prefs.lastLng = it.longitude
                prefs.hasLocation = true
            }
        } catch (_: SecurityException) {
        }
    }

    private fun startSyncLoop() {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            while (true) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildKeepAliveNotification(prefs.status))

                if (prefs.status == "online") {
                    lastLocation?.let { loc ->
                        prefs.lastLat = loc.latitude
                        prefs.lastLng = loc.longitude
                        prefs.hasLocation = true
                        api.pushLocation(loc.latitude, loc.longitude, "online")
                    }
                } else {
                    // Explicitly mark invisible in DB so friends' maps hide you immediately
                    api.updateStatus("invisible")
                }

                // Check for new chat messages and show a real Android notification
                val msgs = api.fetchMessages()
                val latest = msgs.lastOrNull()
                if (latest != null && latest.id.isNotBlank() && latest.id != prefs.lastSeenMsgId) {
                    val isFirst = prefs.lastSeenMsgId.isBlank()
                    prefs.lastSeenMsgId = latest.id
                    if (!isFirst && !latest.senderUsername.equals(prefs.username, true)) {
                        showChatNotification(latest.senderName, latest.body)
                    }
                }

                // Check for incoming walkie-talkie audio and play even if app is in background
                val walkies = api.fetchLatestWalkieEvents()
                val newestWalkie = walkies.firstOrNull()
                if (newestWalkie != null && newestWalkie.id.isNotBlank() && newestWalkie.id != prefs.lastPlayedWalkieId) {
                    val isFirst = prefs.lastPlayedWalkieId.isBlank()
                    prefs.lastPlayedWalkieId = newestWalkie.id
                    val forMe = newestWalkie.recipientUsername == "ALL" ||
                        newestWalkie.recipientUsername.equals(prefs.username, true)
                    val notFromMe = !newestWalkie.senderName.equals(prefs.displayName, true)
                    if (!isFirst && forMe && notFromMe && newestWalkie.audioBase64 != null) {
                        playAudio(newestWalkie.audioBase64)
                        showChatNotification("Walkie-Talkie · ${newestWalkie.senderName}", "Incoming voice message")
                    }
                }

                delay(3000L)
            }
        }
    }

    private fun playAudio(base64: String) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tmp = File(cacheDir, "wt_bg_${System.currentTimeMillis()}.m4a")
            FileOutputStream(tmp).use { it.write(bytes) }
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .build()
                )
                setDataSource(tmp.absolutePath)
                prepare()
                setOnCompletionListener {
                    it.release()
                    tmp.delete()
                }
                start()
            }
        } catch (_: Exception) {}
    }

    override fun onLocationChanged(location: Location) {
        lastLocation = location
        prefs.lastLat = location.latitude
        prefs.lastLng = location.longitude
        prefs.hasLocation = true
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val keepAlive = NotificationChannel(
                CHANNEL_ID,
                "Pulse Live Locator",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps live location and walkie-talkie active in the background."
            }
            val alerts = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Pulse Messages & Walkie-Talkie",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for new chat messages and incoming walkie-talkie clips."
            }
            nm.createNotificationChannel(keepAlive)
            nm.createNotificationChannel(alerts)
        }
    }

    private fun buildKeepAliveNotification(status: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val statusText = if (status == "online") {
            "Online · Sharing live GPS"
        } else {
            "Invisible · Location hidden"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Pulse is running")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun showChatNotification(title: String, body: String) {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify((System.currentTimeMillis() % 10000).toInt() + 2000, notif)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            locationManager?.removeUpdates(this)
        } catch (_: Exception) {}
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "pulse_location_channel"
        const val ALERT_CHANNEL_ID = "pulse_alert_channel"
        const val NOTIFICATION_ID = 1001
    }
}
