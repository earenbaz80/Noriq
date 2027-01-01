package com.nvgps.app.offline

import android.content.Context
import com.nvgps.app.navigation.LatLng
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Guarda las zonas descargadas y los recursos comunes (estilo, fuentes, sprites)
 * en el almacenamiento interno de la app, sin necesidad de permisos.
 */
class OfflineStore(context: Context) {
    private val appContext = context.applicationContext
    private val rootDir = File(appContext.filesDir, "offline")
    private val metaFile = File(rootDir, "zones.json")
    private val pendingFile = File(rootDir, "pending.json")

    fun rootDir(): File = rootDir

    /** Espacio libre en el almacenamiento donde se guardan las zonas descargadas. */
    fun freeSpaceBytes(): Long = appContext.filesDir.usableSpace.coerceAtLeast(0L)

    fun fileFor(relativePath: String): File {
        val cleaned = relativePath.removePrefix("/")
        require(cleaned.isNotEmpty() && !cleaned.contains("..")) { "Ruta no válida" }
        val rootCanonical = rootDir.canonicalFile
        val target = File(rootCanonical, cleaned).canonicalFile
        val separator = File.separator
        require(
            target.path == rootCanonical.path ||
                target.path.startsWith(rootCanonical.path + separator),
        ) { "Ruta fuera del almacén sin conexión" }
        return target
    }

    fun writeBytes(relativePath: String, bytes: ByteArray) {
        synchronized(lock) {
            val target = fileFor(relativePath)
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, target.name + ".tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
    }

    fun isForceOffline(): Boolean = synchronized(lock) {
        readMeta().optBoolean(KEY_FORCE_OFFLINE, false)
    }

    fun setForceOffline(enabled: Boolean) {
        synchronized(lock) {
            val meta = readMeta()
            meta.put(KEY_FORCE_OFFLINE, enabled)
            writeMeta(meta)
        }
    }

    /** Indica si las descargas de zonas deben esperar a tener WiFi. */
    fun isWifiOnly(): Boolean = synchronized(lock) {
        readMeta().optBoolean(KEY_WIFI_ONLY, false)
    }

    fun setWifiOnly(enabled: Boolean) {
        synchronized(lock) {
            val meta = readMeta()
            meta.put(KEY_WIFI_ONLY, enabled)
            writeMeta(meta)
        }
    }

    fun loadZones(): List<OfflineZone> = synchronized(lock) {
        val array = readMeta().optJSONArray(KEY_ZONES) ?: return emptyList()
        val result = ArrayList<OfflineZone>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString(KEY_ID).isBlank()) continue
            result.add(zoneFromJson(item))
        }
        return result
    }

    fun addZone(zone: OfflineZone): List<OfflineZone> = synchronized(lock) {
        val meta = readMeta()
        val array = meta.optJSONArray(KEY_ZONES) ?: JSONArray()
        val next = JSONArray()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString(KEY_ID) != zone.id) next.put(item)
        }
        next.put(zoneToJson(zone))
        meta.put(KEY_ZONES, next)
        writeMeta(meta)
        loadZones()
    }

    /** Reemplaza una zona existente sin moverla de posición ni borrar sus archivos previos. */
    fun updateZone(zone: OfflineZone): List<OfflineZone> = synchronized(lock) {
        val meta = readMeta()
        val array = meta.optJSONArray(KEY_ZONES) ?: JSONArray()
        val next = JSONArray()
        var replaced = false
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (!replaced && item.optString(KEY_ID) == zone.id) {
                next.put(zoneToJson(zone))
                replaced = true
            } else {
                next.put(item)
            }
        }
        if (!replaced) next.put(zoneToJson(zone))
        meta.put(KEY_ZONES, next)
        writeMeta(meta)
        loadZones()
    }

    /** Mueve los archivos preparados de una actualización a sus rutas definitivas. */
    fun commitStagedFiles(prefix: String) {
        synchronized(lock) {
            val stageDir = fileFor(prefix)
            require(stageDir.isDirectory) { "No hay archivos preparados para actualizar" }
            val files = stageDir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".tmp") }
                .toList()
            for (source in files) {
                val relative = source.relativeTo(stageDir).path.replace(File.separatorChar, '/')
                val target = fileFor(relative)
                target.parentFile?.mkdirs()
                if (!source.renameTo(target)) {
                    source.copyTo(target, overwrite = true)
                    source.delete()
                }
            }
            stageDir.deleteRecursively()
            deleteEmptyParents(stageDir.parentFile)
        }
    }

    fun deleteZone(zoneId: String): List<OfflineZone> = synchronized(lock) {
        val meta = readMeta()
        val array = meta.optJSONArray(KEY_ZONES) ?: JSONArray()
        var removed: OfflineZone? = null
        val remaining = JSONArray()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString(KEY_ID) == zoneId) {
                removed = zoneFromJson(item)
            } else {
                remaining.put(item)
            }
        }
        meta.put(KEY_ZONES, remaining)
        writeMeta(meta)
        deletePlaceIndex(zoneId)
        deleteOsmData(zoneId)

        val remainingZones = loadZones()
        val usedByOthers = HashSet<String>()
        remainingZones.forEach { usedByOthers.addAll(it.tiles) }
        val usedSegments = HashSet<String>()
        remainingZones.forEach { usedSegments.addAll(it.routingSegments) }
        removed?.routingSegments?.forEach { name ->
            if (name !in usedSegments) {
                val file = runCatching { fileFor("$ROUTING_DIR/$name") }.getOrNull()
                    ?: return@forEach
                if (file.exists()) {
                    file.delete()
                    deleteEmptyParents(file.parentFile)
                }
            }
        }
        removed?.tiles?.forEach { relativePath ->
            if (relativePath !in usedByOthers) {
                val file = runCatching { fileFor(relativePath) }.getOrNull() ?: return@forEach
                if (file.exists()) {
                    file.delete()
                    deleteEmptyParents(file.parentFile)
                }
            }
        }
        if (remainingZones.isEmpty()) {
            // Sin zonas no hace falta conservar estilo, fuentes ni sprites,
            // pero se mantienen los ajustes (por ejemplo, descargar solo con WiFi).
            deleteResourcesKeepingSettings()
        }
        remainingZones
    }

    fun totalZoneBytes(): Long = loadZones().sumOf { it.sizeBytes }

    /** Guarda el índice de lugares de una zona para buscar sin conexión. */
    fun savePlaceIndex(zoneId: String, places: List<OfflinePlace>) {
        if (places.isEmpty()) return
        synchronized(lock) {
            writeBytes("places/$zoneId.json", OfflinePlaceCodec.encode(places).toByteArray(Charsets.UTF_8))
        }
    }

    fun deletePlaceIndex(zoneId: String) {
        synchronized(lock) {
            listOf("places/$zoneId.json", "places/$zoneId.checked").forEach { path ->
                val file = runCatching { fileFor(path) }.getOrNull() ?: return@forEach
                if (file.exists()) {
                    file.delete()
                    deleteEmptyParents(file.parentFile)
                }
            }
        }
    }

    /** Indica si la zona ya tiene índice de lugares o se comprobó que no tenía lugares. */
    fun hasPlaceRecord(zoneId: String): Boolean = synchronized(lock) {
        val dataFile = runCatching { fileFor("places/$zoneId.json") }.getOrNull()
        if (dataFile != null && dataFile.isFile && dataFile.length() > 0L) return@synchronized true
        val checkedFile = runCatching { fileFor("places/$zoneId.checked") }.getOrNull()
        checkedFile != null && checkedFile.isFile
    }

    /** Marca que la zona ya se indexó y no tenía lugares guardables. */
    fun markPlaceChecked(zoneId: String) {
        synchronized(lock) {
            val oldFile = runCatching { fileFor("places/$zoneId.json") }.getOrNull()
            if (oldFile != null && oldFile.exists()) oldFile.delete()
            writeBytes("places/$zoneId.checked", ByteArray(0))
        }
    }

    /** Actualiza la cantidad de lugares indexados de una zona descargada. */
    fun updatePlaceCount(zoneId: String, placeCount: Int) {
        synchronized(lock) {
            val meta = readMeta()
            val array = meta.optJSONArray(KEY_ZONES) ?: return
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                if (item.optString(KEY_ID) != zoneId) continue
                item.put(KEY_PLACE_COUNT, placeCount)
                writeMeta(meta)
                return
            }
        }
    }

    /** Guarda límites de velocidad y radares OSM de una zona para los avisos sin conexión. */
    fun saveOsmData(zoneId: String, data: OfflineOsmData) {
        if (data.isEmpty) {
            deleteOsmData(zoneId)
            return
        }
        writeBytes(
            "osm/$zoneId.dat",
            OfflineOsmCodec.encode(data).toByteArray(Charsets.UTF_8),
        )
    }

    fun deleteOsmData(zoneId: String) {
        synchronized(lock) {
            listOf("osm/$zoneId.dat", "osm/$zoneId.checked").forEach { path ->
                val file = runCatching { fileFor(path) }.getOrNull() ?: return@forEach
                if (file.exists()) {
                    file.delete()
                    deleteEmptyParents(file.parentFile)
                }
            }
        }
    }

    /** Indica si la zona ya tiene datos OSM o una consulta completada sin resultados. */
    fun hasOsmRecord(zoneId: String): Boolean = synchronized(lock) {
        val dataFile = runCatching { fileFor("osm/$zoneId.dat") }.getOrNull()
        if (dataFile != null && dataFile.isFile && dataFile.length() > 0L) return@synchronized true
        val checkedFile = runCatching { fileFor("osm/$zoneId.checked") }.getOrNull()
        checkedFile != null && checkedFile.isFile
    }

    /** Marca que la zona ya se consultó y no tenía límites ni radares OSM. */
    fun markOsmChecked(zoneId: String) {
        synchronized(lock) {
            val oldFile = runCatching { fileFor("osm/$zoneId.dat") }.getOrNull()
            if (oldFile != null && oldFile.exists()) oldFile.delete()
            writeBytes("osm/$zoneId.checked", ByteArray(0))
        }
    }

    /** Carga los datos OSM guardados de las zonas que cubren una ruta, sin usar Internet. */
    fun loadOsmDataForGeometry(
        geometry: List<LatLng>,
        zones: List<OfflineZone>,
    ): OfflineOsmData? {
        val relevant = OfflineOsmData.zonesForGeometry(zones, geometry)
        if (relevant.isEmpty()) return null
        synchronized(lock) {
            val parts = ArrayList<OfflineOsmData>(relevant.size)
            for (zone in relevant) {
                val text = runCatching {
                    val file = fileFor("osm/${zone.id}.dat")
                    if (!file.isFile) null else file.readText(Charsets.UTF_8)
                }.getOrNull() ?: continue
                val decoded = OfflineOsmCodec.decode(text) ?: continue
                if (!decoded.isEmpty) parts.add(decoded)
            }
            if (parts.isEmpty()) return null
            return OfflineOsmData.merge(parts)
        }
    }

    /** Indica si la zona tiene todos sus segmentos de ruteo BRouter descargados. */
    private fun hasRoutingSegments(zone: OfflineZone): Boolean {
        if (zone.routingSegments.isEmpty()) return false
        return zone.routingSegments.all { name ->
            val file = runCatching { fileFor("$ROUTING_DIR/$name") }.getOrNull()
                ?: return@all false
            file.isFile && file.length() > 0L
        }
    }

    /**
     * Indica si alguna zona con datos de ruteo descargados cubre el inicio y el
     * destino. En otro caso no se intenta calcular la ruta sin conexión.
     */
    fun hasRoutingDataForPoints(
        zones: List<OfflineZone>,
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double,
    ): Boolean = synchronized(lock) {
        OfflineRouting.routingAvailableFor(
            zones = zones,
            hasData = ::hasRoutingSegments,
            startLatitude = startLatitude,
            startLongitude = startLongitude,
            endLatitude = endLatitude,
            endLongitude = endLongitude,
        )
    }

    /** Carpeta de segmentos BRouter que lee el motor de rutas. */
    fun routingSegmentsDir(): File = fileFor(ROUTING_DIR).apply { mkdirs() }

    /**
     * Copia los perfiles BRouter incluidos en la app a la carpeta de perfiles
     * y devuelve el archivo del perfil pedido, o null si no existe.
     */
    fun prepareRoutingProfile(name: String): File? {
        synchronized(lock) {
            val dir = runCatching { fileFor(ROUTING_PROFILES_DIR) }.getOrNull() ?: return null
            if (!dir.isDirectory && !dir.mkdirs()) return null
            val names = runCatching { appContext.assets.list(ROUTING_ASSET_DIR) }
                .getOrNull()
                ?.filter { it.endsWith(".brf") || it.endsWith(".dat") }
                .orEmpty()
            for (assetName in names) {
                val target = File(dir, assetName)
                runCatching {
                    val bytes = appContext.assets
                        .open("$ROUTING_ASSET_DIR/$assetName")
                        .use { it.readBytes() }
                    if (!target.isFile || target.length() != bytes.size.toLong()) {
                        target.writeBytes(bytes)
                    }
                }
            }
            val profile = File(dir, name)
            return profile.takeIf { it.isFile && it.length() > 0L }
        }
    }

    /** Busca lugares en los índices de las zonas descargadas, sin usar Internet. */
    fun searchPlaces(
        query: String,
        zones: List<OfflineZone>,
        limit: Int = 30,
    ): List<com.nvgps.app.navigation.PlaceResult> {
        val places = ArrayList<OfflinePlace>()
        for (zone in zones) {
            if (zone.placeCount <= 0) continue
            val text = runCatching {
                val file = fileFor("places/${zone.id}.json")
                if (!file.isFile) null else file.readText(Charsets.UTF_8)
            }.getOrNull() ?: continue
            places.addAll(OfflinePlaceCodec.decode(text))
        }
        return OfflineSearch.search(places, query, limit)
    }

    /** Guarda la descarga en curso para poder retomarla si la app se cierra. */
    fun savePendingDownload(request: OfflineArea, updateZoneId: String? = null) {
        synchronized(lock) {
            rootDir.mkdirs()
            val json = JSONObject()
                .put(KEY_KIND, request.kind.name)
                .put(KEY_NAME, request.name)
                .put(KEY_PENDING_LATITUDE, request.centerLat)
                .put(KEY_PENDING_LONGITUDE, request.centerLon)
                .put(KEY_PENDING_RADIUS_KM, request.radiusKm)
            request.bounds?.let { box -> json.put(KEY_BOUNDS, boundsToJson(box)) }
            if (request.rings.isNotEmpty()) json.put(KEY_RINGS, ringsToJson(request.rings))
            if (!updateZoneId.isNullOrBlank()) json.put(KEY_PENDING_UPDATE_ZONE_ID, updateZoneId)
            val temp = File(rootDir, "pending.json.tmp")
            temp.writeText(json.toString(), Charsets.UTF_8)
            if (!temp.renameTo(pendingFile)) {
                temp.copyTo(pendingFile, overwrite = true)
                temp.delete()
            }
        }
    }

    fun loadPendingDownload(): OfflinePendingDownload? = synchronized(lock) {
        if (!pendingFile.isFile) return@synchronized null
        val json = runCatching { JSONObject(pendingFile.readText(Charsets.UTF_8)) }.getOrNull()
            ?: return@synchronized null
        val kind = runCatching {
            OfflineAreaKind.valueOf(
                json.optString(KEY_KIND, OfflineAreaKind.CIRCLE.name),
            )
        }.getOrDefault(OfflineAreaKind.CIRCLE)
        val bounds = parseBounds(json.optJSONObject(KEY_BOUNDS))
        val rings = parseRings(json.optJSONArray(KEY_RINGS))
        val hasPolygon = bounds != null && rings.any { it.size >= 3 }
        val rawLatitude = json.optDouble(KEY_PENDING_LATITUDE, Double.NaN)
        val rawLongitude = json.optDouble(KEY_PENDING_LONGITUDE, Double.NaN)
        val radiusKm = json.optDouble(KEY_PENDING_RADIUS_KM, Double.NaN)
        val area = OfflineArea(
            kind = kind,
            name = json.optString(KEY_NAME),
            centerLat = if (rawLatitude.isFinite()) rawLatitude else (bounds?.centerLat ?: Double.NaN),
            centerLon = if (rawLongitude.isFinite()) rawLongitude else (bounds?.centerLon ?: Double.NaN),
            radiusKm = when {
                radiusKm.isFinite() && radiusKm > 0.0 -> radiusKm
                hasPolygon -> 0.0
                else -> Double.NaN
            },
            bounds = bounds,
            rings = rings,
        )
        if (!area.isValid) {
            pendingFile.delete()
            return@synchronized null
        }
        val zoneId = json.optString(KEY_PENDING_UPDATE_ZONE_ID)
            .takeIf { it.isNotBlank() }
        OfflinePendingDownload(area = area, zoneId = zoneId)
    }

    fun clearPendingDownload() {
        synchronized(lock) {
            pendingFile.delete()
        }
    }

    /** Borra los archivos temporales (.part y .tmp) de una descarga interrumpida. */
    fun cleanupTempFiles() {
        synchronized(lock) {
            if (!rootDir.isDirectory) return
            val leftovers = rootDir.walkTopDown()
                .filter { it.isFile && (it.name.endsWith(".part") || it.name.endsWith(".tmp")) }
                .toList()
            leftovers.forEach { file ->
                if (file.delete()) deleteEmptyParents(file.parentFile)
            }
            val staging = File(rootDir, UPDATE_TEMP_DIR)
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    /**
     * Borra las teselas de una descarga fallida o cancelada que ninguna zona guardada
     * usa. Incluye las que dejó una descarga anterior interrumpida y se reutilizaron.
     */
    fun cleanupFailedDownload(relativePaths: Collection<String>) {
        synchronized(lock) {
            val usedByZones = HashSet<String>()
            loadZones().forEach { zone -> usedByZones.addAll(zone.tiles) }
            relativePaths.forEach { path ->
                if (path in usedByZones) return@forEach
                val file = runCatching { fileFor(path) }.getOrNull() ?: return@forEach
                if (file.exists()) {
                    file.delete()
                    deleteEmptyParents(file.parentFile)
                }
            }
        }
    }

    /** Si no queda ninguna zona, elimina también los recursos comunes descargados. */
    fun cleanupIfNoZones() {
        synchronized(lock) {
            deleteResourcesKeepingSettings()
        }
    }

    /** Borra teselas, estilo y fuentes si no quedan zonas, sin tocar ajustes ni pendientes. */
    private fun deleteResourcesKeepingSettings() {
        if (loadZones().isNotEmpty()) return
        rootDir.listFiles()?.forEach { file ->
            if (file.name != META_FILE_NAME && file.name != PENDING_FILE_NAME) {
                file.deleteRecursively()
            }
        }
    }

    private fun deleteEmptyParents(start: File?) {
        var directory = start
        val root = rootDir.canonicalFile
        while (directory != null) {
            val canonical = runCatching { directory.canonicalFile }.getOrNull() ?: break
            if (canonical.path == root.path || !canonical.path.startsWith(root.path + File.separator)) break
            val children = directory.list()
            if (children == null || children.isNotEmpty()) break
            if (!directory.delete()) break
            directory = directory.parentFile
        }
    }

    private fun readMeta(): JSONObject {
        if (!metaFile.isFile) return JSONObject()
        return runCatching { JSONObject(metaFile.readText(Charsets.UTF_8)) }
            .getOrElse { JSONObject() }
    }

    private fun writeMeta(meta: JSONObject) {
        rootDir.mkdirs()
        val temp = File(rootDir, "zones.json.tmp")
        temp.writeText(meta.toString(2), Charsets.UTF_8)
        if (!temp.renameTo(metaFile)) {
            temp.copyTo(metaFile, overwrite = true)
            temp.delete()
        }
    }

    private fun zoneFromJson(item: JSONObject): OfflineZone {
        val tilesArray = item.optJSONArray(KEY_TILES) ?: JSONArray()
        val tiles = ArrayList<String>(tilesArray.length())
        for (index in 0 until tilesArray.length()) {
            val path = tilesArray.optString(index)
            if (path.isNotBlank()) tiles.add(path)
        }
        val kind = runCatching {
            OfflineAreaKind.valueOf(
                item.optString(KEY_KIND, OfflineAreaKind.CIRCLE.name),
            )
        }.getOrDefault(OfflineAreaKind.CIRCLE)
        val createdAt = item.optLong(KEY_CREATED_AT, 0L)
        return OfflineZone(
            id = item.optString(KEY_ID),
            name = item.optString(KEY_NAME),
            centerLat = item.optDouble(KEY_CENTER_LAT, computedCenterLat(item)),
            centerLon = item.optDouble(KEY_CENTER_LON, computedCenterLon(item)),
            radiusKm = item.optDouble(KEY_RADIUS_KM, 5.0),
            createdAt = createdAt,
            updatedAt = item.optLong(KEY_UPDATED_AT, createdAt),
            sizeBytes = item.optLong(KEY_SIZE_BYTES, 0L),
            tileCount = item.optInt(KEY_TILE_COUNT, tiles.size),
            tiles = tiles,
            placeCount = item.optInt(KEY_PLACE_COUNT, 0),
            routingSegments = parseStringList(item.optJSONArray(KEY_ROUTING_SEGMENTS)),
            kind = kind,
            bounds = parseBounds(item.optJSONObject(KEY_BOUNDS)),
            rings = parseRings(item.optJSONArray(KEY_RINGS)),
        )
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            val value = array.optString(index)
            if (value.isNotBlank()) result.add(value)
        }
        return result
    }

    private fun computedCenterLat(item: JSONObject): Double =
        parseBounds(item.optJSONObject(KEY_BOUNDS))?.centerLat ?: 0.0

    private fun computedCenterLon(item: JSONObject): Double =
        parseBounds(item.optJSONObject(KEY_BOUNDS))?.centerLon ?: 0.0

    private fun zoneToJson(zone: OfflineZone): JSONObject = JSONObject().apply {
        put(KEY_ID, zone.id)
        put(KEY_NAME, zone.name)
        put(KEY_CENTER_LAT, zone.centerLat)
        put(KEY_CENTER_LON, zone.centerLon)
        put(KEY_RADIUS_KM, zone.radiusKm)
        put(KEY_CREATED_AT, zone.createdAt)
        put(KEY_UPDATED_AT, zone.updatedAt)
        put(KEY_SIZE_BYTES, zone.sizeBytes)
        put(KEY_TILE_COUNT, zone.tileCount)
        put(KEY_TILES, JSONArray(zone.tiles))
        put(KEY_PLACE_COUNT, zone.placeCount)
        put(KEY_KIND, zone.kind.name)
        if (zone.routingSegments.isNotEmpty()) {
            put(KEY_ROUTING_SEGMENTS, JSONArray(zone.routingSegments))
        }
        zone.bounds?.let { box -> put(KEY_BOUNDS, boundsToJson(box)) }
        if (zone.rings.isNotEmpty()) put(KEY_RINGS, ringsToJson(zone.rings))
    }

    private fun boundsToJson(bounds: OfflineBounds): JSONObject = JSONObject()
        .put(KEY_SOUTH, bounds.south)
        .put(KEY_WEST, bounds.west)
        .put(KEY_NORTH, bounds.north)
        .put(KEY_EAST, bounds.east)

    private fun parseBounds(box: JSONObject?): OfflineBounds? {
        if (box == null) return null
        val south = box.optDouble(KEY_SOUTH, Double.NaN)
        val west = box.optDouble(KEY_WEST, Double.NaN)
        val north = box.optDouble(KEY_NORTH, Double.NaN)
        val east = box.optDouble(KEY_EAST, Double.NaN)
        if (!south.isFinite() || !west.isFinite() || !north.isFinite() || !east.isFinite()) {
            return null
        }
        if (north <= south) return null
        return OfflineBounds(south = south, west = west, north = north, east = east)
    }

    private fun ringsToJson(rings: List<List<OfflineCoord>>): JSONArray {
        val outer = JSONArray()
        rings.forEach { ring ->
            val coordinates = JSONArray()
            ring.forEach { point ->
                coordinates.put(JSONArray().put(point.longitude).put(point.latitude))
            }
            outer.put(coordinates)
        }
        return outer
    }

    private fun parseRings(array: JSONArray?): List<List<OfflineCoord>> {
        if (array == null) return emptyList()
        val rings = ArrayList<List<OfflineCoord>>(array.length())
        for (ringIndex in 0 until array.length()) {
            val ringArray = array.optJSONArray(ringIndex) ?: continue
            val ring = ArrayList<OfflineCoord>(ringArray.length())
            for (pointIndex in 0 until ringArray.length()) {
                val pair = ringArray.optJSONArray(pointIndex) ?: continue
                val longitude = pair.optDouble(0, Double.NaN)
                val latitude = pair.optDouble(1, Double.NaN)
                if (longitude.isFinite() && latitude.isFinite()) {
                    ring.add(OfflineCoord(longitude, latitude))
                }
            }
            if (ring.size >= 3) rings.add(ring)
        }
        return rings
    }

    companion object {
        private val lock = Any()

        private const val META_FILE_NAME = "zones.json"
        private const val PENDING_FILE_NAME = "pending.json"
        private const val KEY_FORCE_OFFLINE = "forceOffline"
        private const val KEY_WIFI_ONLY = "wifiOnly"
        private const val KEY_ZONES = "zones"
        private const val KEY_ID = "id"
        private const val KEY_NAME = "name"
        private const val KEY_CENTER_LAT = "centerLat"
        private const val KEY_CENTER_LON = "centerLon"
        private const val KEY_RADIUS_KM = "radiusKm"
        private const val KEY_CREATED_AT = "createdAt"
        private const val KEY_UPDATED_AT = "updatedAt"
        private const val KEY_SIZE_BYTES = "sizeBytes"
        private const val KEY_TILE_COUNT = "tileCount"
        private const val KEY_TILES = "tiles"
        private const val KEY_PLACE_COUNT = "placeCount"
        private const val KEY_KIND = "kind"
        private const val KEY_ROUTING_SEGMENTS = "routingSegments"
        private const val KEY_BOUNDS = "bounds"
        private const val KEY_RINGS = "rings"
        private const val KEY_SOUTH = "south"
        private const val KEY_WEST = "west"
        private const val KEY_NORTH = "north"
        private const val KEY_EAST = "east"
        private const val KEY_PENDING_LATITUDE = "latitude"
        private const val KEY_PENDING_LONGITUDE = "longitude"
        private const val KEY_PENDING_RADIUS_KM = "radiusKm"
        private const val KEY_PENDING_UPDATE_ZONE_ID = "updateZoneId"
        const val UPDATE_TEMP_DIR = "update-tmp"
        const val ROUTING_DIR = "brouter/segments4"
        const val ROUTING_PROFILES_DIR = "brouter/profiles2"
        private const val ROUTING_ASSET_DIR = "brouter"
    }
}
