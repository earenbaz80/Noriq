package com.nvgps.app.offline

/** Estado visible de los datos derivados de una zona descargada. */
enum class OfflineBackfillStatus {
    PENDING,
    UPDATING,
    UPDATED,
}

/** Calcula el estado de cada zona según su registro guardado y las que siguen en curso. */
internal fun buildBackfillStatuses(
    zones: List<OfflineZone>,
    hasRecord: (String) -> Boolean,
    updatingIds: Set<String>,
): Map<String, OfflineBackfillStatus> {
    val result = LinkedHashMap<String, OfflineBackfillStatus>(zones.size)
    for (zone in zones) {
        result[zone.id] = when {
            hasRecord(zone.id) -> OfflineBackfillStatus.UPDATED
            zone.id in updatingIds -> OfflineBackfillStatus.UPDATING
            else -> OfflineBackfillStatus.PENDING
        }
    }
    return result
}
