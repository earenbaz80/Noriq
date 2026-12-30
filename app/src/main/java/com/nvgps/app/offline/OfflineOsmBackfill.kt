package com.nvgps.app.offline

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Completa los límites y radares OSM de zonas descargadas antes de que la app
 * guardara estos datos. No borra ni vuelve a descargar el mapa de la zona.
 */
object OfflineOsmBackfill {
    private const val TAG = "NvGpsOffline"
    private val running = AtomicBoolean(false)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** Estado visible de cada zona, para el panel de mapas sin conexión. */
    var statuses by mutableStateOf<Map<String, OfflineBackfillStatus>>(emptyMap())
        private set

    /** Actualiza el estado según los archivos guardados, sin iniciar consultas. */
    fun refresh(store: OfflineStore) {
        val updating = if (running.get()) {
            statuses.filterValues { it == OfflineBackfillStatus.UPDATING }.keys
        } else {
            emptySet()
        }
        statuses = buildBackfillStatuses(store.loadZones(), store::hasOsmRecord, updating)
    }

    /** Inicia la actualización en segundo plano; ignora llamadas si ya está en curso. */
    fun start(store: OfflineStore) {
        if (!running.compareAndSet(false, true)) return
        val zones = store.loadZones()
        val next = buildBackfillStatuses(
            zones = zones,
            hasRecord = store::hasOsmRecord,
            updatingIds = zones.mapTo(HashSet()) { it.id },
        )
        statuses = next
        val missing = zones.filter { next[it.id] == OfflineBackfillStatus.UPDATING }
        if (missing.isEmpty()) {
            running.set(false)
            return
        }
        Thread({
            try {
                sync(
                    zones = missing,
                    fetch = { zone -> OfflineOsmFetcher.fetch(zone.toArea()) },
                    save = { zone, data -> store.saveOsmData(zone.id, data) },
                    markEmpty = { zone -> store.markOsmChecked(zone.id) },
                    onZoneFinished = { zone, status ->
                        mainHandler.post { setStatus(zone.id, status) }
                    },
                )
            } catch (error: Throwable) {
                Log.w(TAG, "No se pudieron completar los datos OSM de las zonas descargadas", error)
            } finally {
                running.set(false)
                mainHandler.post { refresh(store) }
            }
        }, "NvGpsOsmBackfill").apply { isDaemon = true }.start()
    }

    private fun setStatus(zoneId: String, status: OfflineBackfillStatus) {
        val next = LinkedHashMap(statuses)
        next[zoneId] = status
        statuses = next
    }

    /**
     * Recorre las zonas sin registro OSM. Las que fallan por red se dejan sin
     * marcar para reintentarlas después y se informan como pendientes.
     */
    internal fun sync(
        zones: List<OfflineZone>,
        fetch: (OfflineZone) -> OfflineOsmData?,
        save: (OfflineZone, OfflineOsmData) -> Unit,
        markEmpty: (OfflineZone) -> Unit,
        onZoneFinished: (OfflineZone, OfflineBackfillStatus) -> Unit,
    ) {
        for (zone in zones) {
            val data = fetch(zone)
            if (data == null) {
                onZoneFinished(zone, OfflineBackfillStatus.PENDING)
                continue
            }
            if (data.isEmpty) {
                markEmpty(zone)
            } else {
                save(zone, data)
            }
            onZoneFinished(zone, OfflineBackfillStatus.UPDATED)
        }
    }
}
