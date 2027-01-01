package com.nvgps.app.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLException

/**
 * Descarga una zona circular de mapa + relieve al almacén local.
 *
 * - Estilo Liberty de OpenFreeMap reescrito con URLs locales.
 * - Teselas vectoriales OpenFreeMap (z0..14).
 * - Relieve Copernicus/Mapterhorn en formato terrarium (z0..12).
 * - Fondo Natural Earth del estilo (z0..6).
 * - Fuentes y sprites del estilo.
 *
 * Las teselas ya descargadas por otra zona no se vuelven a pedir.
 */
class OfflineDownloader(context: Context, private val store: OfflineStore) {
    interface Listener {
        fun onProgress(done: Int, total: Int, bytes: Long)
        fun onDone(zone: OfflineZone?)
        fun onError(message: String)
        fun onPaused() {}
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cancelled = false

    @Volatile
    private var paused = false

    @Volatile
    private var running = false

    @Volatile
    private var lastProgressAt = 0L

    fun start(
        area: OfflineArea,
        listener: Listener,
        updateZoneId: String? = null,
    ) {
        if (running) {
            listener.onError("Ya hay una descarga en curso.")
            return
        }
        running = true
        cancelled = false
        paused = false
        lastProgressAt = 0L
        Thread({
            try {
                // Limpia temporales de descargas interrumpidas antes de empezar.
                store.cleanupTempFiles()
                val zone = downloadZone(area, listener, updateZoneId)
                mainHandler.post { listener.onDone(zone) }
            } catch (_: DownloadCancelledException) {
                mainHandler.post { listener.onDone(null) }
            } catch (_: DownloadPausedException) {
                mainHandler.post { listener.onPaused() }
            } catch (error: Throwable) {
                Log.w(TAG, "No se pudo descargar la zona sin conexión", error)
                val message = friendlyMessage(error)
                mainHandler.post { listener.onError(message) }
            } finally {
                running = false
            }
        }, "NvGpsOfflineControl").apply { isDaemon = true }.start()
    }

    fun cancel() {
        cancelled = true
    }

    /** Detiene la descarga sin borrar las teselas ya guardadas, para reanudarla después. */
    fun pause() {
        paused = true
    }

    private fun downloadZone(
        area: OfflineArea,
        listener: Listener,
        updateZoneId: String?,
    ): OfflineZone {
        throwIfCancelled()
        postProgress(listener, 0, 0, 0L)
        val updatingZone = updateZoneId?.let { id ->
            store.loadZones().firstOrNull { it.id == id }
                ?: throw DownloadException("La zona ya no está descargada. No se puede actualizar.")
        }
        val updating = updatingZone != null
        val updatePrefix = updatingZone?.let { "${OfflineStore.UPDATE_TEMP_DIR}/${it.id}/" }

        val styleText = fetchText(ONLINE_STYLE_URL)
        val tileJsonText = fetchText(PLANET_TILEJSON_URL)
        throwIfCancelled()

        val style = runCatching { JSONObject(styleText) }.getOrElse {
            throw DownloadException("El servidor de mapas envió un estilo no válido. Inténtalo más tarde.")
        }
        val tileJson = runCatching { JSONObject(tileJsonText) }.getOrElse {
            throw DownloadException("El servidor de mapas envió datos no válidos. Inténtalo más tarde.")
        }
        val vectorTemplate = tileJson
            .optJSONArray("tiles")
            ?.optString(0)
            .orEmpty()
            .ifBlank {
                throw DownloadException("El servidor de mapas no envió la información necesaria. Inténtalo más tarde.")
            }

        val sources = style.optJSONObject("sources")
        val ne2Template = sources
            ?.optJSONObject("ne2_shaded")
            ?.optJSONArray("tiles")
            ?.optString(0)
            .orEmpty()
            .ifBlank { DEFAULT_NE2_TEMPLATE }
        val spriteBase = style.optString("sprite")
            .takeIf { it.startsWith("http") }
            ?: DEFAULT_SPRITE_BASE
        val glyphsTemplate = style.optString("glyphs")
            .takeIf { it.contains("{fontstack}") && it.contains("{range}") }
            ?: DEFAULT_GLYPHS_TEMPLATE
        val fonts = collectFonts(style)
        val plan = OfflinePlanner.plan(area)

        val items = ArrayList<DownloadItem>()
        fun enqueue(url: String, relativePath: String, required: Boolean) {
            if (!updating) {
                val target = store.fileFor(relativePath)
                if (target.isFile && target.length() > 0L) return
            }
            items.add(DownloadItem(url, relativePath, required))
        }

        listOf(".json", ".png", "@2x.json", "@2x.png").forEach { suffix ->
            enqueue(spriteBase + suffix, "sprite/ofm$suffix", required = true)
        }
        fonts.forEach { font ->
            val encodedFont = URLEncoder.encode(font, "UTF-8").replace("+", "%20")
            OfflinePlanner.GLYPH_RANGES.forEach { range ->
                val url = glyphsTemplate
                    .replace("{fontstack}", encodedFont)
                    .replace("{range}", range)
                enqueue(url, "fonts/$font/$range.pbf", required = false)
            }
        }
        plan.tiles.forEach { tile ->
            val template = when (tile.layer) {
                OfflineTileLayer.VECTOR -> vectorTemplate
                OfflineTileLayer.DEM -> DEM_TEMPLATE
                OfflineTileLayer.NE2 -> ne2Template
            }
            val url = template
                .replace("{z}", tile.z.toString())
                .replace("{x}", tile.x.toString())
                .replace("{y}", tile.y.toString())
            enqueue(url, tile.relativePath, required = true)
        }
        // Segmentos BRouter para calcular rutas sin conexión dentro de la zona.
        val routingSegments = OfflineRouting.segmentNames(area)
        routingSegments.forEach { name ->
            val relativePath = "${OfflineStore.ROUTING_DIR}/$name"
            val target = store.fileFor(relativePath)
            if (updating || !target.isFile || target.length() <= 0L) {
                items.add(
                    DownloadItem(
                        url = OfflineRouting.segmentUrl(name),
                        relativePath = relativePath,
                        required = false,
                        shared = true,
                    ),
                )
            }
        }

        val localStyle = buildLocalStyle(style)
        val createdFiles = Collections.synchronizedList(ArrayList<File>())
        var savedPlaceIndexId: String? = null
        var savedOsmZoneId: String? = null
        try {
            val stylePath = updatePrefix?.let { "${it}style.json" } ?: "style.json"
            store.writeBytes(stylePath, localStyle.toString(2).toByteArray(Charsets.UTF_8))
            val total = items.size
            postProgress(listener, 0, total, 0L)
            if (items.isNotEmpty()) {
                runDownloads(items, listener, createdFiles, updatePrefix)
            }
            throwIfCancelled()

            // Límites de velocidad y radares OSM para que los avisos sigan funcionando sin conexión.
            val osmData = fetchZoneOsmData(area)
            throwIfCancelled()
            if (updating && osmData == null) {
                throw DownloadException("No se pudieron actualizar los límites y radares OSM. Inténtalo de nuevo.")
            }

            val savedRoutingSegments = ArrayList<String>()
            var routingBytes = 0L
            routingSegments.forEach { name ->
                val file = runCatching {
                    store.fileFor("${OfflineStore.ROUTING_DIR}/$name")
                }.getOrNull() ?: return@forEach
                if (file.isFile && file.length() > 0L) {
                    savedRoutingSegments.add(name)
                    routingBytes += file.length()
                }
            }
            val existingZones = if (updating) emptyList() else store.loadZones()
            val now = System.currentTimeMillis()
            val zoneId = updatingZone?.id ?: "zone-$now"
            val zoneName = updatingZone?.name ?: area.name.ifBlank { nextZoneName(existingZones) }
            // El índice de lugares se crea con las teselas vectoriales ya descargadas.
            val indexedPlaces = runCatching {
                OfflineTileIndex.build(store, plan, zoneName, updatePrefix.orEmpty())
            }.getOrElse { error ->
                Log.w(TAG, "No se pudo crear el índice de lugares sin conexión", error)
                emptyList()
            }
            throwIfCancelled()
            if (updatingZone != null && osmData != null) {
                store.commitStagedFiles(updatePrefix.orEmpty())
                if (indexedPlaces.isEmpty()) {
                    store.markPlaceChecked(zoneId)
                } else {
                    store.savePlaceIndex(zoneId, indexedPlaces)
                }
                if (osmData.isEmpty) {
                    store.markOsmChecked(zoneId)
                } else {
                    store.saveOsmData(zoneId, osmData)
                }
                val newTiles = plan.tiles.map { it.relativePath }
                val sizeBytes = plan.tiles.sumOf { tile ->
                    runCatching { store.fileFor(tile.relativePath).length() }.getOrDefault(0L)
                } + routingBytes
                val zone = updatingZone.copy(
                    updatedAt = now,
                    sizeBytes = sizeBytes,
                    tileCount = plan.tileCount,
                    tiles = newTiles,
                    placeCount = indexedPlaces.size,
                    routingSegments = savedRoutingSegments,
                )
                store.updateZone(zone)
                store.cleanupFailedDownload(updatingZone.tiles.filter { it !in newTiles })
                return zone
            }
            val sizeBytes = plan.tiles.sumOf { tile ->
                runCatching { store.fileFor(tile.relativePath).length() }.getOrDefault(0L)
            } + routingBytes
            if (indexedPlaces.isEmpty()) {
                store.markPlaceChecked(zoneId)
            } else {
                store.savePlaceIndex(zoneId, indexedPlaces)
            }
            savedPlaceIndexId = zoneId
            if (osmData != null) {
                if (osmData.isEmpty) {
                    store.markOsmChecked(zoneId)
                } else {
                    store.saveOsmData(zoneId, osmData)
                }
                savedOsmZoneId = zoneId
            }
            val zone = OfflineZone(
                id = zoneId,
                name = zoneName,
                centerLat = area.centerLat,
                centerLon = area.centerLon,
                radiusKm = area.radiusKm,
                createdAt = now,
                updatedAt = now,
                sizeBytes = sizeBytes,
                tileCount = plan.tileCount,
                tiles = plan.tiles.map { it.relativePath },
                placeCount = indexedPlaces.size,
                kind = area.kind,
                bounds = area.bounds,
                rings = area.rings,
                routingSegments = savedRoutingSegments,
            )
            store.addZone(zone)
            savedPlaceIndexId = null
            savedOsmZoneId = null
            return zone
        } catch (error: Throwable) {
            if (updating) {
                // La zona existente y sus archivos no se tocan si la actualización no termina.
                store.cleanupTempFiles()
                throw error
            }
            savedPlaceIndexId?.let { zoneId -> store.deletePlaceIndex(zoneId) }
            savedOsmZoneId?.let { zoneId -> store.deleteOsmData(zoneId) }
            if (error is DownloadPausedException) {
                // Pausa (por ejemplo, al perder la WiFi): se conservan las teselas ya descargadas.
                store.cleanupTempFiles()
                throw error
            }
            createdFiles.forEach { file -> file.delete() }
            store.cleanupFailedDownload(plan.tiles.map { it.relativePath })
            store.cleanupTempFiles()
            store.cleanupIfNoZones()
            throw error
        }
    }

    /** Descarga los límites de velocidad y radares OSM de la zona. Si falla, la descarga sigue. */
    private fun fetchZoneOsmData(area: OfflineArea): OfflineOsmData? {
        throwIfCancelled()
        throwIfPaused()
        val data = OfflineOsmFetcher.fetch(area) ?: return null
        throwIfCancelled()
        throwIfPaused()
        return data
    }

    private fun runDownloads(
        items: List<DownloadItem>,
        listener: Listener,
        createdFiles: MutableList<File>,
        stagingPrefix: String?,
    ) {
        val total = items.size
        val nextIndex = AtomicInteger(0)
        val done = AtomicInteger(0)
        val bytes = AtomicLong(0L)
        val failure = AtomicReference<Throwable?>(null)
        val pool = Executors.newFixedThreadPool(WORKER_THREADS) { runnable ->
            Thread(runnable, "NvGpsOffline").apply { isDaemon = true }
        }
        val worker = Runnable {
            while (failure.get() == null && !cancelled && !paused) {
                val index = nextIndex.getAndIncrement()
                if (index >= total) break
                val item = items[index]
                try {
                    throwIfCancelled()
                    val written = downloadItem(item, stagingPrefix)
                    if (written != null) {
                        // Los segmentos compartidos no se borran si falla la zona nueva.
                        if (!item.shared) createdFiles.add(written.first)
                        bytes.addAndGet(written.second)
                    }
                    val doneNow = done.incrementAndGet()
                    postProgress(listener, doneNow, total, bytes.get())
                } catch (error: Throwable) {
                    when {
                        !item.required && error is HttpStatusException && error.code == 404 -> {
                            val doneNow = done.incrementAndGet()
                            postProgress(listener, doneNow, total, bytes.get())
                        }
                        error is DownloadCancelledException -> break
                        error is DownloadPausedException -> break
                        else -> {
                            failure.compareAndSet(null, error)
                            break
                        }
                    }
                }
            }
        }
        repeat(WORKER_THREADS) { pool.execute(worker) }
        pool.shutdown()
        try {
            while (!pool.awaitTermination(200, TimeUnit.MILLISECONDS)) {
                // Los trabajadores terminan la petición en curso y salen.
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            pool.shutdownNow()
            throw DownloadCancelledException()
        }
        throwIfCancelled()
        if (paused) throw DownloadPausedException()
        failure.get()?.let { throw it }
    }

    private fun downloadItem(
        item: DownloadItem,
        stagingPrefix: String?,
    ): Pair<File, Long>? {
        throwIfCancelled()
        throwIfPaused()
        // Los segmentos de ruteo se comparten entre zonas: se guardan directamente en su ruta final.
        val stagePrefix = if (item.shared) null else stagingPrefix
        val target = store.fileFor((stagePrefix ?: "") + item.relativePath)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".part")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(item.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "*/*")
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw HttpStatusException(code)
            }
            var written = 0L
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        throwIfCancelled()
                        throwIfPaused()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                    }
                }
            }
            if (written <= 0L) {
                throw DownloadException("El servidor de mapas envió un archivo vacío. Inténtalo de nuevo.")
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            return target to written
        } catch (error: Throwable) {
            temp.delete()
            throw error
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchText(url: String): String {
        throwIfCancelled()
        throwIfPaused()
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json,*/*")
            }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw HttpStatusException(code)
            }
            val text = connection.inputStream.use {
                it.readBytes().toString(Charsets.UTF_8)
            }
            if (text.isBlank()) {
                throw DownloadException("El servidor de mapas envió una respuesta vacía. Inténtalo de nuevo.")
            }
            return text
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildLocalStyle(style: JSONObject): JSONObject {
        val copy = JSONObject(style.toString())
        copy.put("glyphs", LOCAL_GLYPHS_TEMPLATE)
        copy.put("sprite", LOCAL_SPRITE_BASE)
        val sources = copy.optJSONObject("sources") ?: JSONObject().also {
            copy.put("sources", it)
        }
        sources.optJSONObject("openmaptiles")?.let { source ->
            source.remove("url")
            source.put("type", "vector")
            source.put("tiles", JSONArray().put(LOCAL_VECTOR_TEMPLATE))
            source.put("minzoom", OfflinePlanner.VECTOR_MIN_ZOOM)
            source.put("maxzoom", OfflinePlanner.VECTOR_MAX_ZOOM)
            source.put("tileSize", 512)
        }
        sources.optJSONObject("ne2_shaded")?.let { source ->
            source.remove("url")
            source.put("tiles", JSONArray().put(LOCAL_NE2_TEMPLATE))
        }
        return copy
    }

    private fun collectFonts(style: JSONObject): List<String> {
        val fonts = LinkedHashSet<String>()
        val layers = style.optJSONArray("layers") ?: JSONArray()
        for (index in 0 until layers.length()) {
            val layout = layers.optJSONObject(index)?.optJSONObject("layout") ?: continue
            val textFont = layout.optJSONArray("text-font") ?: continue
            for (fontIndex in 0 until textFont.length()) {
                val font = textFont.optString(fontIndex)
                if (font.isNotBlank()) fonts.add(font)
            }
        }
        if (fonts.isEmpty()) {
            fonts.add("Noto Sans Regular")
            fonts.add("Noto Sans Bold")
            fonts.add("Noto Sans Italic")
        }
        return fonts.toList()
    }

    private fun nextZoneName(zones: List<OfflineZone>): String {
        val pattern = Regex("Zona (\\d+)")
        val highest = zones
            .mapNotNull { pattern.find(it.name)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .maxOrNull()
            ?: 0
        return "Zona ${highest + 1}"
    }

    private fun postProgress(listener: Listener, done: Int, total: Int, bytes: Long) {
        val now = SystemClock.elapsedRealtime()
        if (done in 1 until total && now - lastProgressAt < PROGRESS_THROTTLE_MS) return
        lastProgressAt = now
        mainHandler.post { listener.onProgress(done, total, bytes) }
    }

    private fun throwIfCancelled() {
        if (cancelled) throw DownloadCancelledException()
    }

    private fun throwIfPaused() {
        if (paused) throw DownloadPausedException()
    }

    /**
     * Traduce cualquier fallo a un mensaje claro en español, sin textos técnicos.
     * Revisa también las causas encadenadas de la excepción.
     */
    private fun friendlyMessage(error: Throwable): String {
        val causes = ArrayList<Throwable>()
        var current: Throwable? = error
        while (current != null && causes.size < MAX_CAUSE_DEPTH && current !in causes) {
            causes.add(current)
            current = current.cause
        }
        causes.filterIsInstance<DownloadException>().firstOrNull()?.let { friendly ->
            return friendly.message ?: GENERIC_ERROR
        }
        causes.filterIsInstance<HttpStatusException>().firstOrNull()?.let { http ->
            return httpStatusMessage(http.code)
        }
        return when {
            causes.any {
                it is UnknownHostException || it is ConnectException || it is NoRouteToHostException
            } -> "Sin conexión a Internet. Conéctate para descargar la zona."
            causes.any { it is SocketTimeoutException } ->
                "El servidor de mapas tardó demasiado en responder. Comprueba tu conexión e inténtalo de nuevo."
            causes.any { it is SSLException } ->
                "No se pudo conectar de forma segura con el servidor de mapas. Comprueba la fecha y la hora del dispositivo e inténtalo de nuevo."
            causes.any { isStorageFull(it) } ->
                "No hay espacio suficiente en el dispositivo. Libera espacio e inténtalo de nuevo."
            causes.any { it is MalformedURLException } ->
                "El servidor de mapas envió una dirección no válida. Inténtalo más tarde."
            causes.any { it is SocketException || it is EOFException || it is IOException } ->
                "Se interrumpió la conexión con el servidor de mapas. Comprueba tu conexión e inténtalo de nuevo."
            else -> GENERIC_ERROR
        }
    }

    private fun httpStatusMessage(code: Int): String = when (code) {
        404 -> "El servidor de mapas no encontró algún archivo necesario. Inténtalo más tarde."
        429 -> "El servidor de mapas está ocupado. Espera un momento e inténtalo de nuevo."
        in 500..599 -> "El servidor de mapas no está disponible en este momento. Inténtalo más tarde."
        else -> "El servidor de mapas rechazó la descarga. Inténtalo más tarde."
    }

    private fun isStorageFull(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        return message.contains("ENOSPC", ignoreCase = true) ||
            message.contains("No space left", ignoreCase = true) ||
            message.contains("EDQUOT", ignoreCase = true)
    }

    private data class DownloadItem(
        val url: String,
        val relativePath: String,
        val required: Boolean,
        val shared: Boolean = false,
    )

    /** Fallo con un mensaje ya redactado para el usuario. */
    private class DownloadException(message: String) : IOException(message)

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    private class DownloadCancelledException : Exception()

    private class DownloadPausedException : Exception()

    companion object {
        private const val TAG = "NvGpsOffline"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val WORKER_THREADS = 4
        private const val PROGRESS_THROTTLE_MS = 70L
        private const val MAX_CAUSE_DEPTH = 8
        private const val GENERIC_ERROR = "No se pudo descargar la zona. Inténtalo de nuevo."
        private const val USER_AGENT = "Noriq/0.9.2 (Android navigation app)"

        private const val ONLINE_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
        private const val PLANET_TILEJSON_URL = "https://tiles.openfreemap.org/planet"
        private const val DEM_TEMPLATE = "https://tiles.mapterhorn.com/{z}/{x}/{y}.webp"
        private const val DEFAULT_NE2_TEMPLATE =
            "https://tiles.openfreemap.org/natural_earth/ne2sr/{z}/{x}/{y}.png"
        private const val DEFAULT_SPRITE_BASE =
            "https://tiles.openfreemap.org/sprites/ofm_f384/ofm"
        private const val DEFAULT_GLYPHS_TEMPLATE =
            "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"

        private const val LOCAL_BASE = "https://appassets.androidplatform.net/offline"
        private const val LOCAL_GLYPHS_TEMPLATE = "$LOCAL_BASE/fonts/{fontstack}/{range}.pbf"
        private const val LOCAL_SPRITE_BASE = "$LOCAL_BASE/sprite/ofm"
        private const val LOCAL_VECTOR_TEMPLATE = "$LOCAL_BASE/tiles/vector/{z}/{x}/{y}.pbf"
        private const val LOCAL_NE2_TEMPLATE = "$LOCAL_BASE/tiles/ne2/{z}/{x}/{y}.png"
    }
}
