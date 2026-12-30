package com.nvgps.app.offline

import android.util.Log
import com.nvgps.app.navigation.OsmOverpass
import com.nvgps.app.navigation.OsmRoadData

/** Consulta los límites de velocidad y radares OSM de un área. */
object OfflineOsmFetcher {
    private const val TAG = "NvGpsOffline"
    private const val ZONE_OSM_BUDGET_MS = 20_000L
    private const val OSM_READ_TIMEOUT_MS = 10_000

    /**
     * Devuelve los datos OSM del área, o una lista vacía si la consulta funcionó
     * pero no había límites ni radares. Devuelve null si falló la red o la respuesta.
     */
    fun fetch(area: OfflineArea): OfflineOsmData? {
        val bounds = OfflinePlanner.boundsFor(area) ?: return null
        val query = OsmRoadData.buildRoadQueryForBounds(
            south = bounds.south,
            west = bounds.west,
            north = bounds.north,
            east = bounds.east,
        )
        val body = try {
            OsmOverpass.query(query, ZONE_OSM_BUDGET_MS, OSM_READ_TIMEOUT_MS)
        } catch (error: Exception) {
            Log.w(TAG, "No se pudieron descargar los límites y radares OSM de la zona: ${error.message}")
            return null
        }
        val response = runCatching { OsmRoadData.parseResponse(body) }.getOrElse { error ->
            Log.w(TAG, "Respuesta OSM de la zona no válida: ${error.message}")
            return null
        }
        return OfflineOsmData.fromOsmResponse(response)
    }
}
