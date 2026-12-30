package com.nvgps.app.offline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.nvgps.app.MainActivity
import com.nvgps.app.R

/**
 * Descarga la zona en primer plano para que siga en segundo plano y al girar la
 * pantalla. Muestra una notificación con el progreso y un botón para cancelar.
 * Si la opción "Descargar solo con WiFi" está activa y no hay WiFi, la descarga
 * espera a una red WiFi y lo avisa en la notificación.
 */
class OfflineDownloadService : Service() {
    private lateinit var store: OfflineStore
    private var downloader: OfflineDownloader? = null
    private var lastNotifyAt = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var waitingForWifi = false
    private var monitorWifi = false
    private var pausingForWifi = false
    private var activeArea: OfflineArea? = null
    private var activeUpdateZoneId: String? = null

    override fun onCreate() {
        super.onCreate()
        store = OfflineStore(applicationContext)
        createChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startDownload(intent)
            ACTION_CANCEL -> cancelDownload()
        }
        if (downloader == null && !waitingForWifi) stopSelf()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (downloader == null) {
            if (waitingForWifi) {
                finishWaitingWithError(getString(R.string.offline_error_interrupted))
            } else {
                stopSelf()
            }
            return
        }
        downloader?.cancel()
        finishWithError(getString(R.string.offline_error_timeout))
    }

    override fun onDestroy() {
        unregisterNetworkMonitor()
        val active = downloader
        val wasWaiting = waitingForWifi
        downloader = null
        waitingForWifi = false
        pausingForWifi = false
        monitorWifi = false
        OfflineDownloadManager.setCancelHandler(null)
        if (active != null) {
            // El sistema detuvo el servicio con la descarga en curso.
            active.cancel()
            if (OfflineDownloadManager.snapshot.cancelling) {
                store.clearPendingDownload()
                OfflineDownloadManager.onCancelled()
            } else {
                // Se conserva pending.json para poder retomar al reabrir la app.
                OfflineDownloadManager.onError(getString(R.string.offline_error_interrupted))
            }
        } else if (wasWaiting) {
            if (OfflineDownloadManager.snapshot.cancelling) {
                store.clearPendingDownload()
                OfflineDownloadManager.onCancelled()
            } else {
                // Se conserva pending.json para poder retomar al reabrir la app.
                OfflineDownloadManager.onError(getString(R.string.offline_error_interrupted))
            }
        }
        super.onDestroy()
    }

    private fun startDownload(intent: Intent) {
        if (downloader != null || waitingForWifi) return
        lastNotifyAt = 0L
        val pending = store.loadPendingDownload()
        activeUpdateZoneId = pending?.zoneId
        startAsForeground(buildProgressNotification(0, 0, 0L, cancelling = false))
        getSystemService(NotificationManager::class.java)?.cancel(RESULT_NOTIFICATION_ID)

        val area = pending?.area
        if (area == null || !area.isValid) {
            finishWithError(getString(R.string.offline_error_start))
            return
        }
        activeArea = area
        val wifiOnly = intent.getBooleanExtra(EXTRA_WIFI_ONLY, false)
        monitorWifi = wifiOnly
        if (wifiOnly && !isOnWifiNetwork(this)) {
            enterWaitingForWifi()
            return
        }
        if (OfflineDownloadManager.snapshot.cancelling) {
            finishCancelled()
            return
        }
        if (wifiOnly) registerNetworkMonitor()
        startDownloader()
    }

    private fun startDownloader() {
        val active = OfflineDownloader(applicationContext, store)
        downloader = active
        pausingForWifi = false
        OfflineDownloadManager.setCancelHandler { cancelDownload() }
        active.start(
            activeArea ?: return,
            listener = object : OfflineDownloader.Listener {
                override fun onProgress(done: Int, total: Int, bytes: Long) {
                    if (downloader !== active || pausingForWifi) return
                    OfflineDownloadManager.onProgress(done, total, bytes)
                    updateProgressNotification(done, total, bytes)
                }

                override fun onPaused() {
                    if (downloader !== active) return
                    downloader = null
                    pausingForWifi = false
                    OfflineDownloadManager.setCancelHandler(null)
                    enterWaitingForWifi()
                }

                override fun onDone(zone: OfflineZone?) {
                    if (downloader !== active) return
                    val wasUpdate = activeUpdateZoneId != null
                    downloader = null
                    activeUpdateZoneId = null
                    pausingForWifi = false
                    waitingForWifi = false
                    monitorWifi = false
                    unregisterNetworkMonitor()
                    OfflineDownloadManager.setCancelHandler(null)
                    store.clearPendingDownload()
                    if (zone != null) {
                        OfflineDownloadManager.onSuccess(zone, wasUpdate)
                        showResultNotification(
                            getString(
                                if (wasUpdate) R.string.offline_notification_update_done_title
                                else R.string.offline_notification_done_title,
                            ),
                            getString(
                                if (wasUpdate) R.string.offline_notification_update_done_body
                                else R.string.offline_notification_done_body,
                                formatOfflineMegabytes(zone.sizeBytes),
                            ),
                        )
                    } else {
                        OfflineDownloadManager.onCancelled()
                    }
                    stopAsForeground()
                    stopSelf()
                }

                override fun onError(message: String) {
                    if (downloader !== active) return
                    if (monitorWifi && !OfflineDownloadManager.snapshot.cancelling &&
                        !isOnWifiNetwork(this@OfflineDownloadService)
                    ) {
                        // Se perdió la WiFi: la descarga vuelve a esperar en vez de fallar.
                        downloader = null
                        pausingForWifi = false
                        OfflineDownloadManager.setCancelHandler(null)
                        OfflineDownloadManager.onWaitingForWifi()
                        enterWaitingForWifi()
                        return
                    }
                    finishWithError(message)
                }
            },
            updateZoneId = activeUpdateZoneId,
        )
        if (OfflineDownloadManager.snapshot.cancelling) {
            // La cancelaron antes de que el servicio terminara de arrancar.
            cancelDownload()
        }
    }

    /** Pausa la descarga en curso cuando se pierde la WiFi. */
    private fun pauseForWifi() {
        val active = downloader ?: return
        if (pausingForWifi) return
        if (OfflineDownloadManager.snapshot.cancelling) return
        pausingForWifi = true
        active.pause()
    }

    /** Deja la descarga en espera hasta que haya una red WiFi. */
    private fun enterWaitingForWifi() {
        waitingForWifi = true
        OfflineDownloadManager.onWaitingForWifi()
        if (OfflineDownloadManager.snapshot.cancelling) {
            finishCancelled()
            return
        }
        OfflineDownloadManager.setCancelHandler { cancelDownload() }
        registerNetworkMonitor()
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildWaitingNotification(),
        )
        // Por si la WiFi ya está disponible en este momento.
        mainHandler.post { checkNetworkState() }
    }

    private fun startAfterWifi() {
        waitingForWifi = false
        if (OfflineDownloadManager.snapshot.cancelling) {
            finishCancelled()
            return
        }
        OfflineDownloadManager.onWifiConnected()
        lastNotifyAt = 0L
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildProgressNotification(0, 0, 0L, cancelling = false),
        )
        startDownloader()
    }

    private fun checkNetworkState() {
        val wifi = isOnWifiNetwork(this)
        if (waitingForWifi) {
            if (wifi) startAfterWifi()
        } else if (downloader != null && monitorWifi && !wifi) {
            pauseForWifi()
        }
    }

    private fun registerNetworkMonitor() {
        if (networkCallback != null) return
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post { checkNetworkState() }
            }

            override fun onLost(network: Network) {
                mainHandler.post { checkNetworkState() }
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                mainHandler.post { checkNetworkState() }
            }

            override fun onUnavailable() {
                mainHandler.post { checkNetworkState() }
            }
        }
        val registered = runCatching {
            manager.registerDefaultNetworkCallback(callback, mainHandler)
        }.isSuccess
        if (registered) networkCallback = callback
    }

    private fun unregisterNetworkMonitor() {
        val callback = networkCallback ?: return
        networkCallback = null
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (manager != null) {
            try {
                manager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // El callback ya no estaba registrado.
            }
        }
    }

    private fun finishWithError(message: String) {
        val wasUpdate = activeUpdateZoneId != null
        unregisterNetworkMonitor()
        downloader = null
        activeUpdateZoneId = null
        waitingForWifi = false
        pausingForWifi = false
        monitorWifi = false
        OfflineDownloadManager.setCancelHandler(null)
        store.clearPendingDownload()
        OfflineDownloadManager.onError(message)
        showResultNotification(
            getString(
                if (wasUpdate) R.string.offline_update_error_title
                else R.string.offline_notification_error_title,
            ),
            message,
        )
        stopAsForeground()
        stopSelf()
    }

    /** Error mientras se esperaba WiFi: se conserva pending.json para poder retomar. */
    private fun finishWaitingWithError(message: String) {
        unregisterNetworkMonitor()
        downloader = null
        activeUpdateZoneId = null
        waitingForWifi = false
        pausingForWifi = false
        monitorWifi = false
        OfflineDownloadManager.setCancelHandler(null)
        OfflineDownloadManager.onError(message)
        showResultNotification(getString(R.string.offline_notification_error_title), message)
        stopAsForeground()
        stopSelf()
    }

    private fun finishCancelled() {
        unregisterNetworkMonitor()
        downloader = null
        activeUpdateZoneId = null
        waitingForWifi = false
        pausingForWifi = false
        monitorWifi = false
        OfflineDownloadManager.setCancelHandler(null)
        store.clearPendingDownload()
        OfflineDownloadManager.onCancelled()
        stopAsForeground()
        stopSelf()
    }

    private fun cancelDownload() {
        if (waitingForWifi) {
            OfflineDownloadManager.onCancelRequested()
            finishCancelled()
            return
        }
        val active = downloader ?: return
        OfflineDownloadManager.onCancelRequested()
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildProgressNotification(0, 0, 0L, cancelling = true),
        )
        active.cancel()
    }

    private fun updateProgressNotification(done: Int, total: Int, bytes: Long) {
        if (OfflineDownloadManager.snapshot.cancelling || pausingForWifi) return
        val now = SystemClock.elapsedRealtime()
        if (total > 0 && done < total && now - lastNotifyAt < NOTIFICATION_INTERVAL_MS) return
        lastNotifyAt = now
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildProgressNotification(done, total, bytes, cancelling = false),
        )
    }

    private fun buildProgressNotification(
        done: Int,
        total: Int,
        bytes: Long,
        cancelling: Boolean,
    ): Notification {
        val isUpdate = activeUpdateZoneId != null
        val text = when {
            cancelling -> getString(R.string.offline_notification_cancelling)
            total <= 0 -> getString(
                if (isUpdate) R.string.offline_updating_prepare
                else R.string.offline_notification_prepare,
            )
            else -> getString(
                R.string.offline_notification_progress,
                done,
                total,
                formatOfflineMegabytes(bytes),
            )
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_offline)
            .setContentTitle(
                getString(
                    if (isUpdate) R.string.offline_notification_updating_title
                    else R.string.offline_notification_title,
                ),
            )
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (!cancelling) {
            builder.addAction(
                R.drawable.ic_close,
                getString(R.string.offline_notification_cancel),
                cancelPendingIntent(),
            )
        }
        if (!cancelling && total > 0) {
            val percent = (done.toLong() * 100 / total).coerceIn(0L, 100L).toInt()
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun buildWaitingNotification(): Notification {
        val isUpdate = activeUpdateZoneId != null
        val body = getString(
            if (isUpdate) R.string.offline_update_waiting_body
            else R.string.offline_notification_waiting_body,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_offline)
            .setContentTitle(
                getString(
                    if (isUpdate) R.string.offline_update_waiting_title
                    else R.string.offline_notification_waiting_title,
                ),
            )
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                R.drawable.ic_close,
                getString(R.string.offline_notification_cancel),
                cancelPendingIntent(),
            )
            .build()
    }

    private fun showResultNotification(title: String, text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_offline)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(RESULT_NOTIFICATION_ID, notification)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelPendingIntent(): PendingIntent {
        val intent = Intent(this, OfflineDownloadService::class.java).setAction(ACTION_CANCEL)
        return PendingIntent.getService(
            this,
            REQUEST_CANCEL,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun startAsForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun stopAsForeground() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.offline_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.offline_notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "com.nvgps.app.offline.action.START"
        const val ACTION_CANCEL = "com.nvgps.app.offline.action.CANCEL"
        const val EXTRA_WIFI_ONLY = "wifiOnly"

        private const val CHANNEL_ID = "offline_downloads"
        private const val NOTIFICATION_ID = 4101
        private const val RESULT_NOTIFICATION_ID = 4102
        private const val REQUEST_OPEN = 1
        private const val REQUEST_CANCEL = 2
        private const val NOTIFICATION_INTERVAL_MS = 400L
    }
}
