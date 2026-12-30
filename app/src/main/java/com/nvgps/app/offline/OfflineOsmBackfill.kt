package com.nvgps.app.offline

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicBoolean

/** Estado visible de los límites y radares OSM de una zona descargada. */
enum class OfflineOsmStatus {
    PENDING,
    UPDATING,
    UPDATED,
}

/**
 * Completa los límites y radares OSM de zonas descargadas antes de que la app
 * guardara estos datos. No borra ni vuelve a descargar el mapa de la zona.
 */
object OfflineOsmBackfill {
    private const val TAG = "NvGpsOffline"
    private val running = AtomicBoolean(false)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** Estado visible de cada zona, para el panel de mapas sin conexión. */
    var statuses by mutableStateOf<Map<String, OfflineOsmStatus>>(emptyMap())
        private set

    /** Actualiza el estado según los archivos guardados, sin iniciar consultas. */
    fun refresh(store: OfflineStore) {
        val current = statuses
        val active = running.get()
        val next = LinkedHashMap<String, OfflineOsmStatus>()
        for (zone in store.loadZones()) {
            next[zone.id] = when {
                store.hasOsmRecord(zone.id) -> OfflineOsmStatus.UPDATED
                active && current[zone.id] == OfflineOsmStatus.UPDATING -> OfflineOsmStatus.UPDATING
                else -> OfflineOsmStatus.PENDING
            }
        }
        statuses = next
    }

    /** Inicia la actualización en segundo plano; ignora llamadas si ya está en curso. */
    fun start(store: OfflineStore) {
        if (!running.compareAndSet(false, true)) return
        val zones = store.loadZones()
        val missing = zones.filterNot { store.hasOsmRecord(it.id) }
        val next = LinkedHashMap<String, OfflineOsmStatus>(zones.size)
        for (zone in zones) {
            next[zone.id] = if (store.hasOsmRecord(zone.id)) {
                OfflineOsmStatus.UPDATED
            } else {
                OfflineOsmStatus.UPDATING
            }
        }
        statuses = next
        if (missing.isEmpty()) {
            running.set(false)
            return
        }
        Thread({
            try {
                sync(
                    zones = missing,
                    hasOsmRecord = store::hasOsmRecord,
                    fetch = { zone -> OfflineOsmFetcher.fetch(zone.toArea()) },
                    save = { zone, data -> store.saveOsmData(zone.id, data) },
                    markEmpty = { zone -> store.markOsmChecked(zone.id) },
                    onZoneFinished = { zone, success ->
                        val status = if (success) {
                            OfflineOsmStatus.UPDATED
                        } else {
                            OfflineOsmStatus.PENDING
                        }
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

    private fun setStatus(zoneId: String, status: OfflineOsmStatus) {
        val next = LinkedHashMap(statuses)
        next[zoneId] = status
        statuses = next
    }

    /**
     * Recorre las zonas sin registro OSM. Las que fallan por red se dejan sin
     * marcar para reintentarlas después. Devuelve los IDs actualizados.
     */
    internal fun sync(
        zones: List<OfflineZone>,
        hasOsmRecord: (String) -> Boolean,
        fetch: (OfflineZone) -> OfflineOsmData?,
        save: (OfflineZone, OfflineOsmData) -> Unit,
        markEmpty: (OfflineZone) -> Unit,
        onZoneFinished: (OfflineZone, Boolean) -> Unit = { _, _ -> },
    ): List<String> {
        val updated = ArrayList<String>()
        for (zone in zones) {
            if (hasOsmRecord(zone.id)) continue
            val data = fetch(zone)
            if (data == null) {
                onZoneFinished(zone, false)
                continue
            }
            if (data.isEmpty) {
                markEmpty(zone)
            } else {
                save(zone, data)
            }
            updated.add(zone.id)
            onZoneFinished(zone, true)
        }
        return updated
    }
}
