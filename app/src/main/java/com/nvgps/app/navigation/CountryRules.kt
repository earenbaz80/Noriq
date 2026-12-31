package com.nvgps.app.navigation

import kotlin.math.roundToInt

/**
 * Datos básicos de conducción por país: unidades, sentido de circulación,
 * límites de velocidad generales, teléfono de emergencias, límite de alcohol,
 * husos horarios (el primero es el de la capital), horario de verano y prefijo telefónico.
 * Es una tabla propia, reducida a países habituales; el resto usa valores
 * métricos sin límites concretos.
 */
data class CountryRules(
    val code: String,
    val name: String,
    val metric: Boolean,
    val rightHandTraffic: Boolean,
    val urbanLimit: Int?,
    val ruralLimit: Int?,
    val motorwayLimit: Int?,
    val emergency: String,
    val alcoholLimitGramsPerLiter: Double? = null,
    val timeZones: List<String> = emptyList(),
    val daylightSaving: Boolean = false,
    val phonePrefix: String? = null,
    /**
     * Si se permiten avisos de radares o cámaras de velocidad por GPS/base de datos
     * (no detectores físicos ni inhibidores). Solo se bloquea con una norma vigente
     * que alcance la función de aviso; [radarAlertsSource] guarda la fuente:
     * - `de`: §23 Abs. 1c StVO prohíbe operar o llevar listo un dispositivo que
     *   indique controles de tráfico; incluye esas funciones en otros equipos
     *   (teléfono/navegador). https://www.gesetze-im-internet.de/stvo_2013/__23.html
     * - `fr`: art. R413-15 Code de la route prohíbe usar «avertisseurs de radar» y
     *   llevar dispositivos que detecten o perturben controles; incluye GPS y
     *   móviles con avisos de radar. Por eso se bloquea el aviso exacto y solo se
     *   muestra una zona de peligro aproximada (`radarZoneAlerts = true`), como
     *   las «zones de danger» que sustituyen a los radares en Francia.
     *   https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000006842737
     * - `ch`: art. 57b LCR prohíbe dispositivos que dificulten o perturben los
     *   controles; la guía de la OFROU/ASTRA incluye GPS y móviles con POI de
     *   radares.
     *   https://fedlex.data.admin.ch/filestore/fedlex.data.admin.ch/eli/cc/1959/679_705_685/20120101/fr/pdf-a/fedlex-data-admin-ch-eli-cc-1959-679_705_685-20120101-fr-pdf-a.pdf
     * - `ie`: S.I. No. 50/1991 define «speed meter detector» como cualquier
     *   dispositivo capaz de indicar la existencia de aparatos de control de
     *   velocidad y prohíbe llevarlo en el vehículo; el texto no excluye avisos
     *   por GPS. https://www.irishstatutebook.ie/eli/1991/si/50/made/en/print
     * Austria queda permitida: §98a KFG solo prohíbe equipos que influyan o
     * perturben los controles (bloqueadores activos); ORF/ÖAMTC confirman que las
     * apps pasivas de aviso son legales.
     *   https://www.jusline.at/gesetz/kfg/paragraf/98a
     *   https://help.orf.at/stories/3216960
     * Resto: no se verificó una norma nacional que prohíba la app en sí. Las
     * restricciones conocidas son sobre detectores/inhibidores físicos o
     * excepciones subnacionales (EE. UU.: Virginia, DC y vehículos comerciales;
     * Canadá: provincias; Australia: detectores). IETL (18-08-2022) confirma GPS
     * con POI permitido en BE, DK, GB, IT, NL, NO, PT, SE y ES, entre otros:
     * https://www.ietl.net/news-details/radar-warning-apps-in-road-traffic-ban-with-backdoors.html
     * Esto no es asesoría legal; revisar la norma local antes de conducir.
     */
    val radarAlertsAllowed: Boolean = true,
    /**
     * Si es true y [radarAlertsAllowed] es false, se avisa de una zona de peligro
     * aproximada: sin punto exacto, tipo ni límite de la cámara.
     */
    val radarZoneAlerts: Boolean = false,
    /** Norma oficial que limita los avisos por GPS; obligatoria si [radarAlertsAllowed] es false. */
    val radarAlertsSource: String? = null,
) {
    init {
        require(radarAlertsAllowed || radarZoneAlerts || !radarAlertsSource.isNullOrBlank()) {
            "radarAlertsAllowed=false requiere radarAlertsSource en $code"
        }
    }

    /** Forma de aviso vigente en el país. */
    val radarAlertMode: RadarAlertMode
        get() = when {
            radarAlertsAllowed -> RadarAlertMode.FULL
            radarZoneAlerts -> RadarAlertMode.ZONE
            else -> RadarAlertMode.OFF
        }
    val speedUnit: String get() = if (metric) "km/h" else "mph"

    /** Huso de la capital; los demás del país están en [timeZones]. */
    val timeZone: String? get() = timeZones.firstOrNull()

    /** Cantidad de husos del país además del de la capital. */
    val extraTimeZoneCount: Int get() = (timeZones.size - 1).coerceAtLeast(0)

    /** Límite de alcohol en sangre, por ejemplo "0,5 g/l". */
    fun alcoholLabel(): String? {
        val value = alcoholLimitGramsPerLiter ?: return null
        val tenths = (value * 10.0).roundToInt()
        return "${tenths / 10},${tenths % 10} g/l"
    }

    fun speedInUnit(kmPerHour: Float): Int =
        if (metric) kmPerHour.roundToInt() else (kmPerHour / 1.609344f).roundToInt()

    fun limitInUnit(kmPerHour: Int): Int =
        if (metric) kmPerHour else (kmPerHour / 1.609344f).roundToInt()

    /** Texto breve, por ejemplo "50/90/120 km/h" o "25/45/70 mph". */
    fun limitsSummary(): String {
        val values = listOfNotNull(urbanLimit, ruralLimit, motorwayLimit).map { limitInUnit(it) }
        if (values.isEmpty()) return "sin datos"
        return values.joinToString("/") + " " + speedUnit
    }

    val circulationLabel: String
        get() = if (rightHandTraffic) "por la derecha" else "por la izquierda"

    companion object {
        private fun limits(
            code: String,
            name: String,
            metric: Boolean = true,
            right: Boolean = true,
            urban: Int? = 50,
            rural: Int? = 90,
            motorway: Int? = 120,
            emergency: String = "112",
            alcohol: Double? = 0.5,
            timeZones: List<String> = emptyList(),
            dst: Boolean = true,
            prefix: String? = null,
            radarAlerts: Boolean = true,
            radarZone: Boolean = false,
            radarSource: String? = null,
        ) = CountryRules(
            code = code,
            name = name,
            metric = metric,
            rightHandTraffic = right,
            urbanLimit = urban,
            ruralLimit = rural,
            motorwayLimit = motorway,
            emergency = emergency,
            alcoholLimitGramsPerLiter = alcohol,
            timeZones = timeZones,
            daylightSaving = dst,
            phonePrefix = prefix,
            radarAlertsAllowed = radarAlerts,
            radarZoneAlerts = radarZone,
            radarAlertsSource = radarSource,
        )

        val WORLD = CountryRules(
            code = "XX",
            name = "Internacional",
            metric = true,
            rightHandTraffic = true,
            urbanLimit = null,
            ruralLimit = null,
            motorwayLimit = null,
            emergency = "112",
            alcoholLimitGramsPerLiter = null,
            timeZones = emptyList(),
            daylightSaving = false,
            phonePrefix = null,
            radarAlertsAllowed = true,
        )

        private val BY_CODE: Map<String, CountryRules> = listOf(
            limits("es", "España", urban = 50, rural = 90, motorway = 120, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Madrid", "Atlantic/Canary"), prefix = "+34"),
            limits("us", "Estados Unidos", metric = false, urban = 40, rural = 72, motorway = 113, emergency = "911", alcohol = 0.8, timeZones = listOf("America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "America/Anchorage", "Pacific/Honolulu"), prefix = "+1"),
            limits("gb", "Reino Unido", metric = false, urban = 48, rural = 97, motorway = 113, emergency = "999", alcohol = 0.8, timeZones = listOf("Europe/London"), prefix = "+44"),
            limits("fr", "Francia", urban = 50, rural = 80, motorway = 130, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Paris", "America/Martinique", "Indian/Reunion", "Pacific/Tahiti"), prefix = "+33", radarAlerts = false, radarZone = true, radarSource = "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000006842737"),
            limits("de", "Alemania", urban = 50, rural = 100, motorway = 130, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Berlin"), prefix = "+49", radarAlerts = false, radarSource = "https://www.gesetze-im-internet.de/stvo_2013/__23.html"),
            limits("it", "Italia", urban = 50, rural = 90, motorway = 130, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Rome"), prefix = "+39"),
            limits("pt", "Portugal", urban = 50, rural = 90, motorway = 120, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Lisbon", "Atlantic/Azores"), prefix = "+351"),
            limits("mx", "México", urban = 40, rural = 80, motorway = 110, emergency = "911", alcohol = 0.8, timeZones = listOf("America/Mexico_City", "America/Cancun", "America/Chihuahua", "America/Mazatlan", "America/Tijuana"), dst = false, prefix = "+52"),
            limits("ar", "Argentina", urban = 40, rural = 80, motorway = 130, emergency = "911", alcohol = 0.5, timeZones = listOf("America/Argentina/Buenos_Aires", "America/Argentina/Cordoba", "America/Argentina/Mendoza", "America/Argentina/Salta", "America/Argentina/Ushuaia"), dst = false, prefix = "+54"),
            limits("ca", "Canadá", urban = 50, rural = 80, motorway = 100, emergency = "911", alcohol = 0.8, timeZones = listOf("America/Toronto", "America/Winnipeg", "America/Edmonton", "America/Vancouver", "America/Halifax", "America/St_Johns"), prefix = "+1"),
            limits("au", "Australia", urban = 50, rural = 100, motorway = 110, emergency = "000", alcohol = 0.5, timeZones = listOf("Australia/Sydney", "Australia/Brisbane", "Australia/Adelaide", "Australia/Darwin", "Australia/Perth"), prefix = "+61"),
            limits("br", "Brasil", urban = 40, rural = 70, motorway = 110, emergency = "190", alcohol = 0.0, timeZones = listOf("America/Sao_Paulo", "America/Manaus", "America/Cuiaba", "America/Rio_Branco", "America/Noronha"), dst = false, prefix = "+55"),
            limits("nl", "Países Bajos", urban = 50, rural = 80, motorway = 100, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Amsterdam"), prefix = "+31"),
            limits("be", "Bélgica", urban = 50, rural = 70, motorway = 120, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Brussels"), prefix = "+32"),
            limits("ch", "Suiza", urban = 50, rural = 80, motorway = 120, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Zurich"), prefix = "+41", radarAlerts = false, radarSource = "https://fedlex.data.admin.ch/filestore/fedlex.data.admin.ch/eli/cc/1959/679_705_685/20120101/fr/pdf-a/fedlex-data-admin-ch-eli-cc-1959-679_705_685-20120101-fr-pdf-a.pdf"),
            limits("at", "Austria", urban = 50, rural = 100, motorway = 130, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Vienna"), prefix = "+43"),
            limits("ie", "Irlanda", urban = 50, rural = 80, motorway = 120, emergency = "999", alcohol = 0.5, timeZones = listOf("Europe/Dublin"), prefix = "+353", radarAlerts = false, radarSource = "https://www.irishstatutebook.ie/eli/1991/si/50/made/en/print"),
            limits("se", "Suecia", urban = 50, rural = 70, motorway = 110, emergency = "112", alcohol = 0.2, timeZones = listOf("Europe/Stockholm"), prefix = "+46"),
            limits("no", "Noruega", urban = 50, rural = 80, motorway = 110, emergency = "112", alcohol = 0.2, timeZones = listOf("Europe/Oslo"), prefix = "+47"),
            limits("dk", "Dinamarca", urban = 50, rural = 80, motorway = 130, emergency = "112", alcohol = 0.5, timeZones = listOf("Europe/Copenhagen"), prefix = "+45"),
            limits("pl", "Polonia", urban = 50, rural = 90, motorway = 140, emergency = "112", alcohol = 0.2, timeZones = listOf("Europe/Warsaw"), prefix = "+48"),
            limits("jp", "Japón", right = false, urban = 40, rural = 60, motorway = 100, emergency = "110", alcohol = 0.3, timeZones = listOf("Asia/Tokyo"), dst = false, prefix = "+81"),
        ).associateBy { it.code }

        fun forCode(code: String?): CountryRules {
            val key = code?.trim()?.lowercase().orEmpty()
            return BY_CODE[key] ?: WORLD
        }

        fun supportedCodes(): Set<String> = BY_CODE.keys
    }
}
