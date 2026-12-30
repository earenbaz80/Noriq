package com.nvgps.app.offline

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Crea el índice de lugares de zonas descargadas antes de que la app guardara
 * ese índice. Usa solo las teselas vectoriales ya presentes en la zona.
 */
object OfflinePlaceBackfill {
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
        statuses = buildBackfillStatuses(store.loadZones(), store::hasPlaceRecord, updating)
    }

    /**
     * Inicia la indexación en segundo plano y avisa en el hilo principal si
     * alguna zona cambió su cantidad de lugares. Ignora llamadas simultáneas.
     */
    fun start(
        store: OfflineStore,
        onZonesChanged: (List<OfflineZone>) -> Unit = {},
    ) {
        if (!running.compareAndSet(false, true)) return
        val zones = store.loadZones()
        val next = buildBackfillStatuses(
            zones = zones,
            hasRecord = store::hasPlaceRecord,
            updatingIds = zones.mapTo(HashSet()) { it.id },
        )
        statuses = next
        val missing = zones.filter { next[it.id] == OfflineBackfillStatus.UPDATING }
        if (missing.isEmpty()) {
            running.set(false)
            return
        }
        Thread({
            var updated = emptyList<String>()
            try {
                updated = sync(
                    zones = missing,
                    hasPlaceRecord = store::hasPlaceRecord,
                    build = { zone ->
                        val plan = OfflinePlanner.plan(zone.toArea())
                        OfflineTileIndex.build(store, plan, zone.name)
                    },
                    save = { zone, places ->
                        if (places.isEmpty()) {
                            store.markPlaceChecked(zone.id)
                        } else {
                            store.savePlaceIndex(zone.id, places)
                            store.updatePlaceCount(zone.id, places.size)
                        }
                    },
                    onZoneFinished = { zone, status ->
                        mainHandler.post { setStatus(zone.id, status) }
                    },
                )
            } catch (error: Throwable) {
                Log.w(TAG, "No se pudo completar el índice de lugares de las zonas descargadas", error)
            } finally {
                running.set(false)
                mainHandler.post { refresh(store) }
            }
            if (updated.isNotEmpty()) {
                val changedZones = store.loadZones()
                mainHandler.post { onZonesChanged(changedZones) }
            }
        }, "NvGpsPlaceBackfill").apply { isDaemon = true }.start()
    }

    private fun setStatus(zoneId: String, status: OfflineBackfillStatus) {
        val next = LinkedHashMap(statuses)
        next[zoneId] = status
        statuses = next
    }

    /**
     * Recorre las zonas sin índice de lugares. Si una zona falla, se deja sin
     * marcar para reintentarla después y se informa como pendiente.
     * Devuelve los IDs indexados.
     */
    internal fun sync(
        zones: List<OfflineZone>,
        hasPlaceRecord: (String) -> Boolean,
        build: (OfflineZone) -> List<OfflinePlace>,
        save: (OfflineZone, List<OfflinePlace>) -> Unit,
        onZoneFinished: (OfflineZone, OfflineBackfillStatus) -> Unit,
    ): List<String> {
        val updated = ArrayList<String>()
        for (zone in zones) {
            if (hasPlaceRecord(zone.id)) continue
            val places = runCatching { build(zone) }.getOrNull()
            if (places == null) {
                onZoneFinished(zone, OfflineBackfillStatus.PENDING)
                continue
            }
            val saved = runCatching { save(zone, places) }.isSuccess
            onZoneFinished(
                zone,
                if (saved) OfflineBackfillStatus.UPDATED else OfflineBackfillStatus.PENDING,
            )
            if (saved) updated.add(zone.id)
        }
        return updated
    }
}
