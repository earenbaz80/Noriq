package com.nvgps.app.offline

import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Completa los límites y radares OSM de zonas descargadas antes de que la app
 * guardara estos datos. No borra ni vuelve a descargar el mapa de la zona.
 */
object OfflineOsmBackfill {
    private const val TAG = "NvGpsOffline"
    private val running = AtomicBoolean(false)

    /** Inicia la actualización en segundo plano; ignora llamadas si ya está en curso. */
    fun start(store: OfflineStore) {
        if (!running.compareAndSet(false, true)) return
        Thread({
            try {
                syncMissing(store)
            } catch (error: Throwable) {
                Log.w(TAG, "No se pudieron completar los datos OSM de las zonas descargadas", error)
            } finally {
                running.set(false)
            }
        }, "NvGpsOsmBackfill").apply { isDaemon = true }.start()
    }

    internal fun syncMissing(store: OfflineStore): List<String> {
        return sync(
            zones = store.loadZones(),
            hasOsmRecord = store::hasOsmRecord,
            fetch = { zone -> OfflineOsmFetcher.fetch(zone.toArea()) },
            save = { zone, data -> store.saveOsmData(zone.id, data) },
            markEmpty = { zone -> store.markOsmChecked(zone.id) },
        )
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
    ): List<String> {
        val updated = ArrayList<String>()
        for (zone in zones) {
            if (hasOsmRecord(zone.id)) continue
            val data = fetch(zone) ?: continue
            if (data.isEmpty) {
                markEmpty(zone)
            } else {
                save(zone, data)
            }
            updated.add(zone.id)
        }
        return updated
    }
}
