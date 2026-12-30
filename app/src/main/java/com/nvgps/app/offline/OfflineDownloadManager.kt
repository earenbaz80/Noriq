package com.nvgps.app.offline

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nvgps.app.R

sealed interface OfflineDownloadUiState {
    data object Idle : OfflineDownloadUiState
    data object WaitingForWifi : OfflineDownloadUiState
    data class Running(val done: Int, val total: Int, val bytes: Long) : OfflineDownloadUiState
    data class Failed(val message: String) : OfflineDownloadUiState
}

data class OfflineDownloadSnapshot(
    val state: OfflineDownloadUiState = OfflineDownloadUiState.Idle,
    val cancelling: Boolean = false,
    val request: OfflineArea? = null,
    val updateZoneId: String? = null,
)

sealed interface OfflineDownloadOutcome {
    val id: Long
    data class Completed(
        override val id: Long,
        val zone: OfflineZone,
        val updated: Boolean = false,
    ) : OfflineDownloadOutcome
    data class Cancelled(override val id: Long) : OfflineDownloadOutcome
}

/**
 * Estado de la descarga de zonas sin conexión, compartido entre la interfaz y
 * [OfflineDownloadService]. La descarga vive en el servicio, así que sigue en
 * segundo plano y al girar la pantalla.
 */
object OfflineDownloadManager {
    var snapshot by mutableStateOf(OfflineDownloadSnapshot())
        private set

    var outcome by mutableStateOf<OfflineDownloadOutcome?>(null)
        private set

    private var nextOutcomeId = 1L
    private var cancelHandler: (() -> Unit)? = null

    fun start(
        context: Context,
        area: OfflineArea,
        wifiOnly: Boolean = false,
        updateZoneId: String? = null,
    ): Boolean {
        val currentState = snapshot.state
        if (currentState is OfflineDownloadUiState.Running ||
            currentState is OfflineDownloadUiState.WaitingForWifi
        ) {
            return false
        }
        if (!area.isValid) return false
        val appContext = context.applicationContext
        val request = area
        val waiting = wifiOnly && !isOnWifiNetwork(appContext)
        snapshot = OfflineDownloadSnapshot(
            state = if (waiting) {
                OfflineDownloadUiState.WaitingForWifi
            } else {
                OfflineDownloadUiState.Running(0, 0, 0L)
            },
            cancelling = false,
            request = request,
            updateZoneId = updateZoneId,
        )
        outcome = null
        val intent = Intent(appContext, OfflineDownloadService::class.java)
            .setAction(OfflineDownloadService.ACTION_START)
            .putExtra(OfflineDownloadService.EXTRA_WIFI_ONLY, wifiOnly)
        val store = OfflineStore(appContext)
        return try {
            // Se guarda antes de arrancar para poder retomar la descarga si la app se cierra.
            store.savePendingDownload(request, updateZoneId)
            appContext.startForegroundService(intent)
            true
        } catch (_: Exception) {
            // También cubre un fallo al guardar el pendiente (por ejemplo, sin espacio).
            store.clearPendingDownload()
            snapshot = OfflineDownloadSnapshot(
                state = OfflineDownloadUiState.Failed(
                    appContext.getString(R.string.offline_error_start),
                ),
                request = request,
                updateZoneId = updateZoneId,
            )
            false
        }
    }

    fun cancel() {
        val current = snapshot
        val active = current.state is OfflineDownloadUiState.Running ||
            current.state is OfflineDownloadUiState.WaitingForWifi
        if (!active || current.cancelling) return
        snapshot = current.copy(cancelling = true)
        cancelHandler?.invoke()
    }

    fun dismissFailure() {
        if (snapshot.state is OfflineDownloadUiState.Failed) {
            snapshot = OfflineDownloadSnapshot()
        }
    }

    fun consumeOutcome(id: Long) {
        if (outcome?.id == id) outcome = null
    }

    internal fun setCancelHandler(handler: (() -> Unit)?) {
        cancelHandler = handler
    }

    internal fun onCancelRequested() {
        val current = snapshot
        val active = current.state is OfflineDownloadUiState.Running ||
            current.state is OfflineDownloadUiState.WaitingForWifi
        if (active && !current.cancelling) {
            snapshot = current.copy(cancelling = true)
        }
    }

    internal fun onWaitingForWifi() {
        val current = snapshot
        if (current.state is OfflineDownloadUiState.Running ||
            current.state is OfflineDownloadUiState.WaitingForWifi
        ) {
            snapshot = current.copy(state = OfflineDownloadUiState.WaitingForWifi)
        }
    }

    internal fun onWifiConnected() {
        val current = snapshot
        if (current.state is OfflineDownloadUiState.WaitingForWifi) {
            snapshot = current.copy(state = OfflineDownloadUiState.Running(0, 0, 0L))
        }
    }

    internal fun onProgress(done: Int, total: Int, bytes: Long) {
        val current = snapshot
        if (current.state !is OfflineDownloadUiState.Running) return
        snapshot = current.copy(state = OfflineDownloadUiState.Running(done, total, bytes))
    }

    internal fun onSuccess(zone: OfflineZone, updated: Boolean = false) {
        snapshot = OfflineDownloadSnapshot()
        outcome = OfflineDownloadOutcome.Completed(nextOutcomeId++, zone, updated)
    }

    internal fun onCancelled() {
        snapshot = OfflineDownloadSnapshot()
        outcome = OfflineDownloadOutcome.Cancelled(nextOutcomeId++)
    }

    internal fun onError(message: String) {
        snapshot = OfflineDownloadSnapshot(
            state = OfflineDownloadUiState.Failed(message),
            request = snapshot.request,
            updateZoneId = snapshot.updateZoneId,
        )
    }
}
