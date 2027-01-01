package com.nvgps.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.nvgps.app.AppSettings
import com.nvgps.app.R
import com.nvgps.app.dashcam.DashcamRecorder
import com.nvgps.app.location.LocationTracker
import com.nvgps.app.location.UserLocation
import com.nvgps.app.navigation.CountryRules
import com.nvgps.app.navigation.RadarAlertMode
import com.nvgps.app.navigation.CruiseGuidance
import com.nvgps.app.navigation.CruiseService
import com.nvgps.app.navigation.CruiseSession
import com.nvgps.app.navigation.GpxCodec
import com.nvgps.app.navigation.GpxTrack
import com.nvgps.app.navigation.LatLng
import com.nvgps.app.navigation.LiveAlternative
import com.nvgps.app.navigation.ModeEstimate
import com.nvgps.app.navigation.ModeEstimateRequest
import com.nvgps.app.navigation.NavigationApi
import com.nvgps.app.navigation.NavigationGuidance
import com.nvgps.app.navigation.OfflineOsmProvider
import com.nvgps.app.navigation.OsmCrossing
import com.nvgps.app.navigation.OsmLimitsState
import com.nvgps.app.navigation.OsmNotesApi
import com.nvgps.app.navigation.OsmRoadData
import com.nvgps.app.navigation.OsmRoadEvent
import com.nvgps.app.navigation.OsmRoadEvents
import com.nvgps.app.navigation.OsmPlacesAlongRoute
import com.nvgps.app.navigation.OsmRoadRepository
import com.nvgps.app.navigation.OsmRoadResponse
import com.nvgps.app.navigation.RouteElevationApi
import com.nvgps.app.navigation.RouteElevationProfile
import com.nvgps.app.navigation.RoutePlace
import com.nvgps.app.navigation.OsmWay
import com.nvgps.app.navigation.SpeedCamera
import com.nvgps.app.navigation.TrafficSign
import com.nvgps.app.navigation.TrafficSignal
import com.nvgps.app.navigation.TransitApi
import com.nvgps.app.navigation.TransitItinerary
import com.nvgps.app.navigation.TransitStopRef
import com.nvgps.app.navigation.TransitStopUiState
import com.nvgps.app.navigation.buildRouteBarEvents
import com.nvgps.app.navigation.NavigationSession
import com.nvgps.app.navigation.PlaceResult
import com.nvgps.app.navigation.RouteOptions
import com.nvgps.app.navigation.RouteResponse
import com.nvgps.app.navigation.RouteResult
import com.nvgps.app.navigation.RouteVariant
import com.nvgps.app.navigation.RouteVariantKind
import com.nvgps.app.navigation.TripStats
import com.nvgps.app.navigation.VehicleProfile
import com.nvgps.app.navigation.VoiceGuidance
import com.nvgps.app.navigation.VoiceTemplates
import com.nvgps.app.navigation.VoicePhase
import com.nvgps.app.navigation.bearingDegrees
import com.nvgps.app.navigation.bestLiveAlternative
import com.nvgps.app.navigation.labelPrimaryVariant
import com.nvgps.app.navigation.routePointAtDistance
import com.nvgps.app.navigation.routeVariantsFor
import com.nvgps.app.navigation.selectTransitItineraries
import com.nvgps.app.navigation.toRouteResult
import com.nvgps.app.navigation.forVehicleProfile
import com.nvgps.app.navigation.hasSpeedLimits
import com.nvgps.app.navigation.haversineMeters
import com.nvgps.app.offline.OfflineArea
import com.nvgps.app.offline.OfflineAreaKind
import com.nvgps.app.offline.OfflineDownloadManager
import com.nvgps.app.offline.OfflineDownloadOutcome
import com.nvgps.app.offline.OfflineDownloadUiState
import com.nvgps.app.offline.OfflineOsmBackfill
import com.nvgps.app.offline.OfflinePathHandler
import com.nvgps.app.offline.OfflinePlaceApi
import com.nvgps.app.offline.OfflinePlaceBackfill
import com.nvgps.app.offline.OfflinePlaceResult
import com.nvgps.app.offline.OfflinePlan
import com.nvgps.app.offline.OfflineRouting
import com.nvgps.app.offline.OfflinePlanner
import com.nvgps.app.offline.OfflineStore
import com.nvgps.app.offline.OfflineZone
import com.nvgps.app.offline.formatOfflineMegabytes
import com.nvgps.app.offline.formatOfflineStorage
import com.nvgps.app.offline.hasEnoughOfflineSpace
import com.nvgps.app.offline.interiorPointFor
import com.nvgps.app.offline.isOnWifiNetwork
import com.nvgps.app.offline.nearestOfflineZoneOutside
import com.nvgps.app.ui.theme.RetroCoral
import com.nvgps.app.ui.theme.RetroCream
import com.nvgps.app.ui.theme.RetroInk
import com.nvgps.app.ui.theme.RetroMapBackground
import java.util.Locale
import com.nvgps.app.ui.theme.RetroMuted
import com.nvgps.app.ui.theme.RetroNavy
import com.nvgps.app.ui.theme.RetroOnAccent
import com.nvgps.app.ui.theme.RetroPlum
import com.nvgps.app.ui.theme.RetroRose
import com.nvgps.app.ui.theme.RetroSky
import com.nvgps.app.ui.theme.RetroSoft
import com.nvgps.app.ui.theme.OverlayTextShadow
import com.nvgps.app.ui.theme.RetroTeal
import com.nvgps.app.ui.theme.RetroTealSoft
import com.nvgps.app.ui.theme.ShadowedIcon
import com.nvgps.app.ui.theme.plainClickable
import com.nvgps.app.ui.theme.pressSink
import com.nvgps.app.widget.NoriqWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "NvGps"
private const val MAP_URL = "https://appassets.androidplatform.net/assets/map/index.html"
private const val MAP_HOST = "appassets.androidplatform.net"
private val MAP_BACKGROUND = RetroMapBackground
private const val REROUTE_COOLDOWN_MS = 10_000L
private const val REROUTE_RETRY_DELAY_MS = 8_000L
private const val MAX_ROUTE_POINTS = 2500

private val BrandBlue = RetroTeal
private val BrandAccent = RetroCoral
private val SoftBlue = RetroTealSoft
private val TextPrimary = RetroInk
private val TextSecondary = RetroMuted
private val Navy = RetroNavy

@Composable
fun NvGpsApp(
    openSearchRequest: Int = 0,
    language: String = AppSettings.LANGUAGE_SPANISH,
    onLanguageChange: (String) -> Unit = {},
    pipActive: Boolean = false,
    onEnterPip: (() -> Unit)? = null,
    onPipAllowedChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val offlineStore = remember(context) { OfflineStore(context.applicationContext) }
    val settingsStore = remember { AppSettings(context.applicationContext) }
    var favorites by remember { mutableStateOf(settingsStore.loadFavorites()) }
    var favoritesOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var weatherOpen by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(settingsStore.voiceEnabled) }
    var dashcamEnabled by remember { mutableStateOf(settingsStore.dashcamEnabled) }
    var dashcamRecording by remember { mutableStateOf(false) }
    var keepScreenOn by remember { mutableStateOf(settingsStore.keepScreenOn) }
    var buildings3D by remember { mutableStateOf(settingsStore.buildings3D) }
    var reliefEnabled by remember { mutableStateOf(settingsStore.reliefEnabled) }
    // El mapa topográfico es automático de Senderismo: no debe quedar activo
    // al abrir la app con otro perfil (por ejemplo, Coche).
    var topoMap by remember {
        mutableStateOf(
            settingsStore.topoMap &&
                VehicleProfile.fromKey(settingsStore.vehicleProfile) == VehicleProfile.HIKING,
        )
    }
    LaunchedEffect(Unit) {
        if (settingsStore.topoMap && !topoMap) settingsStore.topoMap = false
    }
    var radarWarnings by remember { mutableStateOf(settingsStore.radarWarnings) }
    var routeBarEnabled by remember { mutableStateOf(settingsStore.routeBarEnabled) }
    var laneWarnings by remember { mutableStateOf(settingsStore.laneWarnings) }
    var autoReroute by remember { mutableStateOf(settingsStore.autoReroute) }
    var avoidTolls by remember { mutableStateOf(settingsStore.avoidTolls) }
    var avoidHighways by remember { mutableStateOf(settingsStore.avoidHighways) }
    var avoidFerries by remember { mutableStateOf(settingsStore.avoidFerries) }
    var avoidUnpaved by remember { mutableStateOf(settingsStore.avoidUnpaved) }
    var avoidTunnels by remember { mutableStateOf(settingsStore.avoidTunnels) }
    var routeType by remember { mutableStateOf(settingsStore.routeType) }
    var autozoomEnabled by remember { mutableStateOf(settingsStore.autozoomEnabled) }
    var liveAlternativesEnabled by remember { mutableStateOf(settingsStore.liveAlternativesEnabled) }
    var showPlacesOnRoute by remember { mutableStateOf(settingsStore.showPlacesOnRoute) }
    var signColorByCountry by remember { mutableStateOf(settingsStore.signColorByCountry) }
    var vehicleProfile by remember { mutableStateOf(settingsStore.vehicleProfile) }
    var timeFormat24h by remember { mutableStateOf(settingsStore.timeFormat24h) }
    var unitsMode by remember { mutableStateOf(settingsStore.unitsMode) }
    var mapTheme by remember { mutableStateOf(settingsStore.mapTheme) }
    var mapOrientation by remember { mutableStateOf(settingsStore.mapOrientation) }
    var locationMarker by remember {
        mutableStateOf(
            AppSettings.syncMarkerWithProfile(settingsStore.locationMarker, settingsStore.vehicleProfile),
        )
    }
    LaunchedEffect(Unit) {
        if (settingsStore.locationMarker != locationMarker) settingsStore.locationMarker = locationMarker
    }
    val initialMapCenter = remember {
        val lat = settingsStore.lastLocationLatitude
        val lon = settingsStore.lastLocationLongitude
        if (lat.isFinite() && lon.isFinite()) LatLng(lat, lon) else null
    }
    var showZoomButtons by remember { mutableStateOf(settingsStore.showZoomButtons) }
    var showPois by remember { mutableStateOf(settingsStore.showPois) }
    var poiCategories by remember { mutableStateOf(settingsStore.poiCategories) }
    var showHouseNumbers by remember { mutableStateOf(settingsStore.showHouseNumbers) }
    var showRadarsOnMap by remember { mutableStateOf(settingsStore.showRadarsOnMap) }
    var showSpeedLimitsOnMap by remember { mutableStateOf(settingsStore.showSpeedLimitsOnMap) }
    var showTrafficSignals by remember { mutableStateOf(settingsStore.showTrafficSignals) }
    var showRoadEvents by remember { mutableStateOf(settingsStore.showRoadEvents) }
    var showTachometer by remember { mutableStateOf(settingsStore.showTachometer) }
    var overspeedAlert by remember { mutableStateOf(settingsStore.overspeedAlert) }
    var overspeedMargin by remember { mutableStateOf(settingsStore.overspeedMargin) }
    var overspeedVoice by remember { mutableStateOf(settingsStore.overspeedVoice) }
    var showCompass by remember { mutableStateOf(settingsStore.showCompass) }
    var showScale by remember { mutableStateOf(settingsStore.showScale) }
    var startView by remember { mutableStateOf(settingsStore.startView) }
    var showStreetNames by remember { mutableStateOf(settingsStore.showStreetNames) }
    var showPlaceNames by remember { mutableStateOf(settingsStore.showPlaceNames) }
    val networkState = rememberNetworkState()
    val isOnline = networkState.online
    val isOnWifi = networkState.onWifi
    val osmStatuses = OfflineOsmBackfill.statuses
    val placeStatuses = OfflinePlaceBackfill.statuses
    var offlineZones by remember { mutableStateOf(offlineStore.loadZones()) }
    var forceOffline by remember {
        mutableStateOf(offlineStore.isForceOffline() && offlineZones.isNotEmpty())
    }
    var offlinePanelOpen by remember { mutableStateOf(false) }
    var zoneSelecting by remember { mutableStateOf(false) }
    var zoneRadiusKm by remember { mutableStateOf(5.0) }
    var offlineNotice by remember { mutableStateOf<String?>(null) }
    var offlineNoticeIsWarning by remember { mutableStateOf(false) }
    var freeSpaceBytes by remember { mutableStateOf(offlineStore.freeSpaceBytes()) }
    var wifiOnly by remember { mutableStateOf(offlineStore.isWifiOnly()) }
    var placePickerOpen by remember { mutableStateOf(false) }
    var placeKind by remember { mutableStateOf(OfflineAreaKind.COUNTRY) }
    var placeQuery by remember { mutableStateOf("") }
    var placeResults by remember { mutableStateOf<List<OfflinePlaceResult>>(emptyList()) }
    var placeState by remember { mutableStateOf<PlacePickerState>(PlacePickerState.Idle) }
    var placeRequestId by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val downloadSnapshot = OfflineDownloadManager.snapshot
    val downloadState = downloadSnapshot.state
    val downloadCancelling = downloadSnapshot.cancelling
    val offlineActive = offlineZones.isNotEmpty() && (forceOffline || !isOnline)

    var hasLocationPermission by remember { mutableStateOf(hasLocationPermission(context)) }
    var permissionRequested by remember { mutableStateOf(settingsStore.locationPermissionRequested) }
    var userLocation by remember { mutableStateOf<UserLocation?>(null) }

    var webView by remember { mutableStateOf<WebView?>(null) }
    var mapReady by remember { mutableStateOf(false) }
    var mapError by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var is3D by remember { mutableStateOf(settingsStore.startView != AppSettings.START_VIEW_2D) }
    var isFollowing by remember { mutableStateOf(true) }
    var mapCenter by remember { mutableStateOf<LatLng?>(null) }
    var mapOsmFeatures by remember { mutableStateOf<OsmRoadResponse?>(null) }
    var mapBearing by remember { mutableStateOf(0f) }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchState by remember { mutableStateOf<SearchUiState>(SearchUiState.Idle) }
    var searchRequestId by remember { mutableIntStateOf(0) }
    var lastSubmittedQuery by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf<PlaceResult?>(null) }
    var route by remember { mutableStateOf<RouteResult?>(null) }
    var routeVariants by remember { mutableStateOf<List<RouteVariant>>(emptyList()) }
    var selectedRouteVariant by remember { mutableStateOf<RouteVariantKind?>(null) }
    var selectedVariantIndex by remember { mutableIntStateOf(-1) }
    var modeEstimates by remember { mutableStateOf<Map<String, ModeEstimate>>(emptyMap()) }
    var modeEstimatesRequestId by remember { mutableIntStateOf(0) }
    var modeEstimateRequest by remember { mutableStateOf<ModeEstimateRequest?>(null) }
    var transitItineraries by remember { mutableStateOf<List<TransitItinerary>>(emptyList()) }
    var selectedTransitIndex by remember { mutableIntStateOf(-1) }
    var transitStopState by remember { mutableStateOf<TransitStopUiState?>(null) }
    var transitStopRequestId by remember { mutableIntStateOf(0) }

    fun resetTransitPlanner() {
        modeEstimateRequest?.cancel()
        modeEstimateRequest = null
        modeEstimatesRequestId += 1
        modeEstimates = emptyMap()
        transitItineraries = emptyList()
        selectedTransitIndex = -1
        transitStopRequestId += 1
        transitStopState = null
    }

    var routeLoading by remember { mutableStateOf(false) }
    var routeError by remember { mutableStateOf<String?>(null) }
    var routeRequestId by remember { mutableIntStateOf(0) }
    var osmLimitsState by remember { mutableStateOf(OsmLimitsState.AVAILABLE) }
    var navigationSession by remember { mutableStateOf<NavigationSession?>(null) }
    var navigationSimulation by remember { mutableStateOf(false) }
    var overspeedSpoken by remember(navigationSession) { mutableStateOf(false) }
    var guidance by remember { mutableStateOf<NavigationGuidance?>(null) }
    var liveAlternative by remember { mutableStateOf<LiveAlternative?>(null) }
    var elevationProfile by remember { mutableStateOf<RouteElevationProfile?>(null) }
    var elevationLoading by remember { mutableStateOf(false) }
    var placesOnRoute by remember { mutableStateOf<List<RoutePlace>>(emptyList()) }
    var placesLoading by remember { mutableStateOf(false) }
    var routeExtrasKey by remember { mutableStateOf<String?>(null) }
    var isRerouting by remember { mutableStateOf(false) }
    var rerouteMessage by remember { mutableStateOf<String?>(null) }
    var lastRerouteAt by remember { mutableLongStateOf(0L) }
    var countryRules by remember { mutableStateOf<CountryRules?>(null) }
    var hudMode by remember { mutableStateOf(false) }
    var tripStats by remember { mutableStateOf(TripStats()) }
    var lastStatsPosition by remember { mutableStateOf<LatLng?>(null) }
    var pendingGpxExport by remember { mutableStateOf<String?>(null) }
    var cruiseActive by remember { mutableStateOf(false) }
    var cruiseGuidance by remember { mutableStateOf<CruiseGuidance?>(null) }
    val cruiseSession = remember { CruiseSession() }
    val cruiseLocationFlow = remember { MutableStateFlow<UserLocation?>(null) }
    var cruiseDataVersion by remember { mutableIntStateOf(0) }
    var cruiseDataLoading by remember { mutableStateOf(false) }
    var cruiseHasData by remember { mutableStateOf(false) }
    var cruiseAnchor by remember { mutableStateOf<LatLng?>(null) }
    var cruiseCountry by remember { mutableStateOf<CountryRules?>(null) }
    var cruiseCountryAnchor by remember { mutableStateOf<LatLng?>(null) }
    var navCountryAnchor by remember { mutableStateOf<LatLng?>(null) }
    var speedLimitReport by remember { mutableStateOf<SpeedLimitReport?>(null) }
    var speedLimitReportText by remember { mutableStateOf("") }
    var speedLimitReportSending by remember { mutableStateOf(false) }

    val isNavigating = navigationSession != null
    val activeProfile = VehicleProfile.fromKey(vehicleProfile)
    val motorizedVehicle = activeProfile.motorized
    val cardinalLabels = remember(language) {
        when (language) {
            AppSettings.LANGUAGE_ENGLISH -> listOf("N", "E", "S", "W")
            AppSettings.LANGUAGE_GERMAN -> listOf("N", "O", "S", "W")
            AppSettings.LANGUAGE_FRENCH,
            AppSettings.LANGUAGE_ITALIAN,
            -> listOf("N", "E", "S", "O")
            AppSettings.LANGUAGE_RUSSIAN -> listOf("С", "В", "Ю", "З")
            AppSettings.LANGUAGE_JAPANESE -> listOf("北", "東", "南", "西")
            else -> listOf("N", "E", "S", "O")
        }
    }
    val activeCountry = if (cruiseActive) cruiseCountry else countryRules
    val useMetric = AppSettings.useMetric(unitsMode, activeCountry?.metric)
    val previewActive = destination != null && !isNavigating
    val offlineOverlayActive = offlinePanelOpen || zoneSelecting || placePickerOpen ||
        downloadState is OfflineDownloadUiState.WaitingForWifi ||
        downloadState is OfflineDownloadUiState.Running ||
        downloadState is OfflineDownloadUiState.Failed
    val panelOverlayActive = offlineOverlayActive || favoritesOpen || settingsOpen || weatherOpen
    val destinationName = destination?.name.orEmpty()
    // La navegación usa siempre datos online si hay conexión, aunque el mapa sin
    // conexión esté activado. Sin conexión se usa el mapa descargado o el de respaldo.
    val navigationOnline = isOnline && (isNavigating || destination != null)
    val useOfflineMap = !isOnline ||
        (offlineZones.isNotEmpty() && forceOffline && !navigationOnline)
    val offlineMissingMap = !isOnline && mapReady && mapError == null &&
        offlineZones.isEmpty() && !panelOverlayActive && !searchOpen

    fun openSpeedLimitReport(latitude: Double, longitude: Double, limitKmh: Int) {
        speedLimitReport = SpeedLimitReport(latitude, longitude, limitKmh)
        speedLimitReportText = resources.getString(
            R.string.report_limit_default_text,
            formatSpeedLimit(limitKmh, useMetric),
        )
    }
    val mapFeatureAnchor = mapCenter ?: userLocation?.let { LatLng(it.latitude, it.longitude) }
        ?: LatLng(0.0, 0.0)
    val mapFeatureLatCell = (mapFeatureAnchor.latitude * 100.0).roundToInt()
    val mapFeatureLonCell = (mapFeatureAnchor.longitude * 100.0).roundToInt()
    val latestLocation = rememberUpdatedState(userLocation)
    val offlineOutside = if (
        useOfflineMap && mapReady && mapError == null && !panelOverlayActive && !searchOpen
    ) {
        mapCenter?.let { nearestOfflineZoneOutside(it.latitude, it.longitude, offlineZones) }
    } else {
        null
    }
    val offlineZoomLimit: Pair<Int, Int>? = if (useOfflineMap && mapCenter != null) {
        val center = mapCenter!!
        var vectorLimit = 0
        var demLimit = 0
        var insideAny = false
        for (zone in offlineZones) {
            if (!zone.contains(center.latitude, center.longitude)) continue
            insideAny = true
            val vector = if (zone.detailMaxVectorZoom < 14) zone.detailMaxVectorZoom else 19
            if (vector > vectorLimit) vectorLimit = vector
            if (zone.detailMaxDemZoom > demLimit) demLimit = zone.detailMaxDemZoom
        }
        if (insideAny) vectorLimit to demLimit.coerceAtMost(12) else null
    } else {
        null
    }

    val voice = remember { VoiceGuidance(context.applicationContext) }
    DisposableEffect(voice) {
        onDispose { voice.shutdown() }
    }

    val dashcam = remember { DashcamRecorder(context.applicationContext) }
    DisposableEffect(dashcam) {
        onDispose { dashcam.release() }
    }

    DisposableEffect(isNavigating, cruiseActive, keepScreenOn, activity) {
        val window = activity?.window
        if (window != null && (isNavigating || cruiseActive) && keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = hasLocationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionRequested = true
        settingsStore.locationPermissionRequested = true
        hasLocationPermission = hasLocationPermission(context)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            dashcamEnabled = true
            settingsStore.dashcamEnabled = true
        } else {
            dashcamEnabled = false
            settingsStore.dashcamEnabled = false
            Toast.makeText(context, R.string.dashcam_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(isNavigating, dashcamEnabled) {
        if (isNavigating && dashcamEnabled) {
            dashcam.start { recording -> dashcamRecording = recording }
        } else {
            dashcam.stop()
            dashcamRecording = false
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        // Si se deniega, la descarga sigue en segundo plano sin notificación visible.
    }

    fun importGpxTrack(track: GpxTrack) {
        val importedRoute = GpxCodec.toRoute(track)
        val last = importedRoute.geometry.lastOrNull() ?: return
        val name = track.name?.takeIf { it.isNotBlank() }
            ?: resources.getString(R.string.gpx_default_name)
        val place = PlaceResult(
            name = name,
            displayName = resources.getString(R.string.gpx_imported_subtitle),
            latitude = last.latitude,
            longitude = last.longitude,
        )
        routeRequestId += 1
        val requestId = routeRequestId
        routeLoading = false
        routeError = null
        val wasNavigating = navigationSession != null
        navigationSession = null
        guidance = null
        hudMode = false
        isRerouting = false
        rerouteMessage = null
        voice.stop()
        searchOpen = false
        searchRequestId += 1
        searchState = SearchUiState.Idle
        resetTransitPlanner()
        route = importedRoute
        routeVariants = emptyList()
        selectedRouteVariant = null
        selectedVariantIndex = -1
        destination = place
        val profile = VehicleProfile.fromKey(vehicleProfile)
        osmLimitsState = if (!profile.motorized || importedRoute.hasSpeedLimits()) {
            OsmLimitsState.AVAILABLE
        } else {
            OsmLimitsState.UNAVAILABLE
        }
        if (mapReady && mapError == null) {
            val stopNavigationJs = if (wasNavigating) {
                "window.NvGps && window.NvGps.stopNavigation(); "
            } else {
                ""
            }
            webView?.evaluateJavascript(
                "${stopNavigationJs}window.NvGps && window.NvGps.showRoute(${buildRouteJson(importedRoute, place, useMetric)}, true);",
                null,
            )
        }
        NavigationApi.reverseCountry(last.latitude, last.longitude) { rules ->
            countryRules = rules
        }
        Toast.makeText(context, R.string.gpx_imported_toast, Toast.LENGTH_SHORT).show()
        if (VehicleProfile.fromKey(vehicleProfile).motorized) {
            val geometry = importedRoute.geometry
            scope.launch {
                val offlineOsm = withContext(Dispatchers.IO) {
                    offlineStore.loadOsmDataForGeometry(geometry, offlineZones)
                }
                if (requestId != routeRequestId) return@launch
                if (offlineOsm == null || offlineOsm.isEmpty) return@launch
                val enriched = OsmRoadData.apply(importedRoute, offlineOsm.toOsmRoadResponse())
                route = enriched
                osmLimitsState = if (enriched.hasSpeedLimits()) {
                    OsmLimitsState.AVAILABLE
                } else {
                    OsmLimitsState.UNAVAILABLE
                }
                if (mapReady && mapError == null) {
                    webView?.evaluateJavascript(
                        "window.NvGps && window.NvGps.showRoute(${buildRouteJson(enriched, place, useMetric)}, true);",
                        null,
                    )
                }
            }
        }
    }

    val gpxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gpx+xml"),
    ) { uri ->
        val content = pendingGpxExport
        pendingGpxExport = null
        if (uri != null && content != null) {
            val ok = runCatching {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: error("No hay salida para el archivo")
                stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            Toast.makeText(
                context,
                if (ok) R.string.gpx_export_done else R.string.gpx_export_error,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val gpxImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val reader = input.bufferedReader(Charsets.UTF_8)
                    val builder = StringBuilder()
                    val buffer = CharArray(8192)
                    while (true) {
                        val read = reader.read(buffer)
                        if (read <= 0) break
                        builder.append(buffer, 0, read)
                        if (builder.length > 5_000_000) break
                    }
                    builder.toString()
                }
            }.getOrNull()
            val track = text?.takeIf { it.length <= 5_000_000 }?.let { GpxCodec.parse(it) }
            if (track == null) {
                Toast.makeText(context, R.string.gpx_import_error, Toast.LENGTH_SHORT).show()
            } else {
                importGpxTrack(track)
            }
        }
    }

    val openSettings = permissionRequested && activity != null &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

    val requestLocation: () -> Unit = {
        if (!hasLocationPermission(context)) {
            if (openSettings) {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            } else {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        }
    }

    DisposableEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            userLocation = null
            onDispose { }
        } else {
            val tracker = LocationTracker(context.applicationContext) { location ->
                if (!navigationSimulation) {
                    userLocation = location
                    cruiseLocationFlow.value = location
                }
            }
            tracker.start()
            onDispose { tracker.stop() }
        }
    }

    RequestLocationOnLaunch(
        hasPermission = hasLocationPermission,
        permissionRequested = permissionRequested,
        settingsStore = settingsStore,
        permissionLauncher = permissionLauncher,
    )
    SaveLastKnownLocation(
        userLocation = userLocation,
        navigationSimulation = navigationSimulation,
        settingsStore = settingsStore,
    )

    val toggle3D: () -> Unit = {
        val next = !is3D
        is3D = next
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.set3D($next);",
                null,
            )
        }
    }

    val recenter: () -> Unit = {
        isFollowing = true
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.followUser();",
                null,
            )
        }
    }

    val resetNorth: () -> Unit = {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.resetNorth();",
                null,
            )
        }
    }

    fun updateVariantRoute(index: Int, updated: RouteResult) {
        if (index !in routeVariants.indices) return
        val variant = routeVariants[index]
        routeVariants = routeVariants.toMutableList().also { list ->
            list[index] = variant.copy(route = updated)
        }
    }

    fun startModeEstimates(fromLatitude: Double, fromLongitude: Double, target: PlaceResult) {
        modeEstimateRequest?.cancel()
        modeEstimatesRequestId += 1
        val estimateRequestId = modeEstimatesRequestId
        val request = ModeEstimateRequest(fromLatitude, fromLongitude, target) { updated ->
            if (estimateRequestId == modeEstimatesRequestId) modeEstimates = updated
        }
        modeEstimateRequest = request
        request.start()
    }

    fun openTransitStop(stopId: String?, name: String, latitude: Double, longitude: Double) {
        if (stopId.isNullOrBlank()) return
        transitStopRequestId += 1
        val stopRequestId = transitStopRequestId
        transitStopState = TransitStopUiState(stopId, name, latitude, longitude, loading = true)
        TransitApi.stopInfo(stopId) { result ->
            if (stopRequestId != transitStopRequestId) return@stopInfo
            val current = transitStopState ?: return@stopInfo
            if (current.stopId != stopId) return@stopInfo
            result.onSuccess { info ->
                transitStopState = current.copy(loading = false, info = info)
            }.onFailure { error ->
                transitStopState = current.copy(
                    loading = false,
                    error = error.message ?: resources.getString(R.string.transit_stop_error),
                )
            }
        }
    }

    fun requestTransitRoute(
        fromLatitude: Double,
        fromLongitude: Double,
        target: PlaceResult,
        fit: Boolean,
        isReroute: Boolean,
        requestId: Int,
    ) {
        transitStopRequestId += 1
        transitStopState = null
        TransitApi.plan(fromLatitude, fromLongitude, target.latitude, target.longitude) { result ->
            if (requestId != routeRequestId) return@plan
            result.onSuccess { raw ->
                val itineraries = selectTransitItineraries(raw)
                if (itineraries.isEmpty()) {
                    if (isReroute) {
                        isRerouting = false
                        lastRerouteAt = SystemClock.elapsedRealtime()
                        rerouteMessage = resources.getString(R.string.route_reroute_failed)
                    } else {
                        routeLoading = false
                        routeError = resources.getString(R.string.route_transit_empty)
                        transitItineraries = emptyList()
                        selectedTransitIndex = -1
                    }
                    return@onSuccess
                }
                val chosen = itineraries.first()
                val chosenRoute = chosen.toRouteResult(
                    resources.getString(R.string.transit_step_walk),
                    resources.getString(R.string.transit_step_transit),
                    resources.getString(R.string.transit_arrival),
                )
                transitItineraries = itineraries
                selectedTransitIndex = 0
                selectedRouteVariant = RouteVariantKind.FASTEST
                selectedVariantIndex = -1
                routeVariants = emptyList()
                osmLimitsState = OsmLimitsState.AVAILABLE
                countryRules = null
                if (isReroute) {
                    isRerouting = false
                    rerouteMessage = null
                    route = chosenRoute
                    destination = target
                    guidance = null
                    navigationSession = NavigationSession(
                        route = chosenRoute,
                        openingMessage = "Ruta recalculada.",
                    )
                    navCountryAnchor = null
                    if (mapReady && mapError == null) {
                        webView?.evaluateJavascript(
                            "window.NvGps && window.NvGps.showRoute(${buildRouteJson(chosenRoute, target, useMetric)}, false); " +
                                "window.NvGps && window.NvGps.showTransitStops(${buildTransitStopsJson(chosen)});",
                            null,
                        )
                    }
                } else {
                    routeLoading = false
                    routeError = null
                    destination = target
                    route = chosenRoute
                    if (mapReady && mapError == null) {
                        webView?.evaluateJavascript(
                            "window.NvGps && window.NvGps.showRoute(${buildRouteJson(chosenRoute, target, useMetric)}, $fit); " +
                                "window.NvGps && window.NvGps.showTransitStops(${buildTransitStopsJson(chosen)});",
                            null,
                        )
                    }
                }
            }.onFailure { error ->
                if (isReroute) {
                    Log.w(TAG, "No se pudo recalcular la ruta de transporte", error)
                    isRerouting = false
                    lastRerouteAt = SystemClock.elapsedRealtime()
                    rerouteMessage = resources.getString(R.string.route_reroute_failed)
                } else {
                    routeLoading = false
                    routeError = error.message ?: resources.getString(R.string.route_error_generic)
                    transitItineraries = emptyList()
                    selectedTransitIndex = -1
                }
            }
        }
    }

    fun requestRoute(
        fromLatitude: Double,
        fromLongitude: Double,
        target: PlaceResult,
        fit: Boolean,
        isReroute: Boolean,
    ) {
        val profile = VehicleProfile.fromKey(vehicleProfile)
        val activeVariantKind = selectedRouteVariant
        routeRequestId += 1
        val requestId = routeRequestId
        osmLimitsState = if (profile.motorized) {
            OsmLimitsState.LOADING
        } else {
            OsmLimitsState.AVAILABLE
        }
        if (isReroute) {
            isRerouting = true
            rerouteMessage = null
        } else {
            routeLoading = true
            routeError = null
            routeVariants = emptyList()
            selectedVariantIndex = -1
            selectedRouteVariant = null
            liveAlternative = null
        }
        if (profile == VehicleProfile.TRANSIT) {
            if (!isOnline) {
                routeLoading = false
                routeError = resources.getString(R.string.route_transit_offline)
                return
            }
            requestTransitRoute(
                fromLatitude = fromLatitude,
                fromLongitude = fromLongitude,
                target = target,
                fit = fit,
                isReroute = isReroute,
                requestId = requestId,
            )
            return
        }
        transitItineraries = emptyList()
        selectedTransitIndex = -1
        transitStopRequestId += 1
        transitStopState = null
        val localZones = offlineZones

        fun applyOsmUpdate(enriched: RouteResult) {
            val enrichedRoute = enriched.forVehicleProfile(profile)
            val current = route
            // Los datos OSM deben corresponder a la ruta activa; si no, se ignoran.
            if (current == null ||
                current.geometry.size != enrichedRoute.geometry.size ||
                current.distanceMeters != enrichedRoute.distanceMeters
            ) {
                return
            }
            route = enrichedRoute
            updateVariantRoute(selectedVariantIndex, enrichedRoute)
            navigationSession?.let { session ->
                val navRadarMode = when {
                    !radarWarnings || !profile.motorized -> RadarAlertMode.OFF
                    else -> countryRules?.radarAlertMode ?: RadarAlertMode.FULL
                }
                val update = session.applyEnrichedRoute(enrichedRoute, navRadarMode) ?: return@let
                val effectiveRadarWarnings = navRadarMode == RadarAlertMode.FULL
                val effectiveLaneWarnings = laneWarnings && profile.motorized
                guidance = update.guidance.withWarningPolicy(
                    motorized = profile.motorized,
                    radarAllowed = effectiveRadarWarnings,
                    laneAllowed = effectiveLaneWarnings,
                    dangerZoneAllowed = navRadarMode == RadarAlertMode.ZONE,
                )
            }
            if (mapReady && mapError == null) {
                webView?.evaluateJavascript(
                    "window.NvGps && window.NvGps.showRoute(${buildRouteJson(enrichedRoute, target, useMetric)}, false);",
                    null,
                )
            }
        }

        val routeOptions = RouteOptions(
            avoidTolls = avoidTolls || activeVariantKind == RouteVariantKind.ECONOMICAL,
            avoidHighways = avoidHighways,
            avoidFerries = avoidFerries,
            avoidUnpaved = avoidUnpaved,
            avoidTunnels = avoidTunnels,
            shortest = when (activeVariantKind) {
                RouteVariantKind.SHORTEST -> true
                RouteVariantKind.FASTEST,
                RouteVariantKind.ECONOMICAL,
                RouteVariantKind.SCENIC,
                RouteVariantKind.ALTERNATIVE,
                -> false
                null -> routeType == AppSettings.ROUTE_SHORTEST
            },
            economical = activeVariantKind == RouteVariantKind.ECONOMICAL ||
                (activeVariantKind == null && routeType == AppSettings.ROUTE_ECONOMICAL),
            scenic = activeVariantKind == RouteVariantKind.SCENIC ||
                (activeVariantKind == null && routeType == AppSettings.ROUTE_SCENIC),
            profile = profile,
            alternates = if (isReroute) 0 else 3,
        )
        val offlineRouteProvider: (() -> RouteResponse?)? = if (!isOnline) {
            offlineRouteRequest(
                store = offlineStore,
                zones = localZones,
                options = routeOptions,
                fromLatitude = fromLatitude,
                fromLongitude = fromLongitude,
                target = target,
                preferred = activeVariantKind,
                noRouteMessage = resources.getString(R.string.route_need_internet_offline),
            )
        } else {
            null
        }
        NavigationApi.route(
            fromLatitude = fromLatitude,
            fromLongitude = fromLongitude,
            toLatitude = target.latitude,
            toLongitude = target.longitude,
            options = routeOptions,
            offlineRoute = offlineRouteProvider,
            offlineOsm = OfflineOsmProvider { computed ->
                offlineStore.loadOsmDataForGeometry(computed.geometry, localZones)
                    ?.toOsmRoadResponse()
            },
            onOsmLimits = { limitsRoute, available ->
                if (requestId != routeRequestId || destination != target) return@route
                if (limitsRoute != null) applyOsmUpdate(limitsRoute)
                osmLimitsState = when {
                    available -> OsmLimitsState.AVAILABLE
                    route?.hasSpeedLimits() == true -> OsmLimitsState.AVAILABLE
                    else -> OsmLimitsState.UNAVAILABLE
                }
            },
            onOsmDetails = { enriched ->
                if (requestId != routeRequestId || destination != target) return@route
                applyOsmUpdate(enriched)
                if (enriched.hasSpeedLimits()) osmLimitsState = OsmLimitsState.AVAILABLE
            },
        ) { result ->
            if (requestId == routeRequestId) {
                result.onSuccess { computed ->
                    val profileRoute = computed.route.forVehicleProfile(profile)
                    if (!profile.motorized || profileRoute.hasSpeedLimits()) {
                        osmLimitsState = OsmLimitsState.AVAILABLE
                    }
                    if (isOnline) {
                        NavigationApi.reverseCountry(fromLatitude, fromLongitude) { rules ->
                            countryRules = rules
                        }
                    }
                    if (isReroute) {
                        isRerouting = false
                        rerouteMessage = null
                        route = profileRoute
                        routeVariants = emptyList()
                        selectedVariantIndex = -1
                        destination = target
                        guidance = null
                        navigationSession = NavigationSession(
                            route = profileRoute,
                            openingMessage = "Ruta recalculada.",
                        )
                        navCountryAnchor = null
                        if (mapReady && mapError == null) {
                            webView?.evaluateJavascript(
                                "window.NvGps && window.NvGps.showRoute(${buildRouteJson(profileRoute, target, useMetric)}, false);",
                                null,
                            )
                        }
                    } else {
                        routeLoading = false
                        routeError = null
                        destination = target
                        val modeKind = when {
                            activeVariantKind == RouteVariantKind.ECONOMICAL ||
                                (activeVariantKind == null && routeType == AppSettings.ROUTE_ECONOMICAL) ->
                                RouteVariantKind.ECONOMICAL
                            activeVariantKind == RouteVariantKind.SCENIC ||
                                (activeVariantKind == null && routeType == AppSettings.ROUTE_SCENIC) ->
                                RouteVariantKind.SCENIC
                            else -> null
                        }
                        val variants = labelPrimaryVariant(
                            routeVariantsFor(computed, profileRoute, profile),
                            profileRoute,
                            modeKind,
                        )
                        routeVariants = variants
                        val primaryIndex = variants.indexOfFirst { it.route === profileRoute }
                        val preferredIndex = if (activeVariantKind != null) {
                            variants.indexOfFirst { it.kind == activeVariantKind }
                        } else {
                            -1
                        }
                        val chosenIndex = when {
                            preferredIndex >= 0 -> preferredIndex
                            primaryIndex >= 0 -> primaryIndex
                            else -> 0
                        }
                        selectedVariantIndex = chosenIndex
                        selectedRouteVariant = variants.getOrNull(chosenIndex)?.kind
                            ?: RouteVariantKind.FASTEST
                        val chosenRoute = variants.getOrNull(chosenIndex)?.route ?: profileRoute
                        route = chosenRoute
                        if (mapReady && mapError == null) {
                            webView?.evaluateJavascript(
                                "window.NvGps && window.NvGps.showRoute(${buildRouteJson(chosenRoute, target, useMetric)}, $fit);",
                                null,
                            )
                        }
                    }
                }.onFailure { error ->
                    if (isReroute) {
                        Log.w(TAG, "No se pudo recalcular la ruta", error)
                        isRerouting = false
                        lastRerouteAt = SystemClock.elapsedRealtime()
                        rerouteMessage = resources.getString(R.string.route_reroute_failed)
                        osmLimitsState = if (route?.hasSpeedLimits() == true) {
                            OsmLimitsState.AVAILABLE
                        } else {
                            OsmLimitsState.UNAVAILABLE
                        }
                    } else {
                        routeLoading = false
                        routeError = error.message
                            ?: resources.getString(R.string.route_error_generic)
                        osmLimitsState = OsmLimitsState.AVAILABLE
                    }
                }
            }
        }
    }

    fun selectTransitItinerary(index: Int) {
        val itinerary = transitItineraries.getOrNull(index) ?: return
        val target = destination ?: return
        selectedTransitIndex = index
        routeError = null
        val transitRoute = itinerary.toRouteResult(
            resources.getString(R.string.transit_step_walk),
            resources.getString(R.string.transit_step_transit),
            resources.getString(R.string.transit_arrival),
        )
        route = transitRoute
        selectedRouteVariant = RouteVariantKind.FASTEST
        transitStopRequestId += 1
        transitStopState = null
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.showRoute(${buildRouteJson(transitRoute, target, useMetric)}, true); " +
                    "window.NvGps && window.NvGps.showTransitStops(${buildTransitStopsJson(itinerary)});",
                null,
            )
        }
    }

    fun selectVariant(index: Int) {
        val variant = routeVariants.getOrNull(index) ?: return
        val target = destination ?: return
        val profile = VehicleProfile.fromKey(vehicleProfile)
        routeRequestId += 1
        val requestId = routeRequestId
        val profileRoute = variant.route.forVehicleProfile(profile)
        selectedVariantIndex = index
        selectedRouteVariant = variant.kind
        routeError = null
        route = profileRoute
        osmLimitsState = if (!profile.motorized) {
            OsmLimitsState.AVAILABLE
        } else if (profileRoute.hasSpeedLimits()) {
            OsmLimitsState.AVAILABLE
        } else if (isOnline) {
            OsmLimitsState.LOADING
        } else {
            OsmLimitsState.UNAVAILABLE
        }
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.showRoute(${buildRouteJson(profileRoute, target, useMetric)}, true);",
                null,
            )
        }
        if (!profile.motorized || !isOnline) return
        val localZones = offlineZones
        fun applyEnriched(enriched: RouteResult) {
            if (requestId != routeRequestId) return
            val enrichedRoute = enriched.forVehicleProfile(profile)
            route = enrichedRoute
            updateVariantRoute(index, enrichedRoute)
            if (mapReady && mapError == null) {
                webView?.evaluateJavascript(
                    "window.NvGps && window.NvGps.showRoute(${buildRouteJson(enrichedRoute, target, useMetric)}, false);",
                    null,
                )
            }
        }
        NavigationApi.enrichRoute(
            route = profileRoute,
            options = RouteOptions(profile = profile),
            offlineOsm = OfflineOsmProvider { computed ->
                offlineStore.loadOsmDataForGeometry(computed.geometry, localZones)
                    ?.toOsmRoadResponse()
            },
            onOsmLimits = { limitsRoute, available ->
                if (requestId != routeRequestId) return@enrichRoute
                if (limitsRoute != null) applyEnriched(limitsRoute)
                osmLimitsState = when {
                    available -> OsmLimitsState.AVAILABLE
                    route?.hasSpeedLimits() == true -> OsmLimitsState.AVAILABLE
                    else -> OsmLimitsState.UNAVAILABLE
                }
            },
            onOsmDetails = { enriched ->
                if (requestId != routeRequestId) return@enrichRoute
                applyEnriched(enriched)
                if (enriched.hasSpeedLimits()) osmLimitsState = OsmLimitsState.AVAILABLE
            },
        )
    }

    fun maybeReroute(session: NavigationSession, location: UserLocation, force: Boolean = false) {
        if (!autoReroute) return
        if (navigationSession !== session || isRerouting) return
        val target = destination ?: return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastRerouteAt < REROUTE_COOLDOWN_MS) return
        lastRerouteAt = now
        if (voiceEnabled) voice.speak("Recalculando ruta.", flush = true)
        requestRoute(
            fromLatitude = location.latitude,
            fromLongitude = location.longitude,
            target = target,
            fit = false,
            isReroute = true,
        )
    }

    fun submitSearch(queryOverride: String? = null) {
        val query = (queryOverride ?: searchQuery).trim()
        if (query.isEmpty()) return
        lastSubmittedQuery = query
        searchRequestId += 1
        val requestId = searchRequestId
        searchState = SearchUiState.Loading
        val localZones = offlineZones
        val hasOfflineIndex = localZones.any { it.placeCount > 0 }

        if (offlineActive || !isOnline) {
            scope.launch {
                val places = withContext(Dispatchers.IO) {
                    offlineStore.searchPlaces(query, localZones)
                }
                if (requestId != searchRequestId) return@launch
                searchState = if (places.isNotEmpty()) {
                    SearchUiState.Results(places, offline = true)
                } else {
                    SearchUiState.Empty(offline = true, hasIndex = hasOfflineIndex)
                }
            }
            return
        }
        NavigationApi.search(query) { result ->
            if (requestId != searchRequestId) return@search
            result.onSuccess { places ->
                searchState = if (places.isEmpty()) {
                    SearchUiState.Empty()
                } else {
                    SearchUiState.Results(places)
                }
            }.onFailure { error ->
                // Si falla Internet, se intenta responder con las zonas descargadas.
                scope.launch {
                    val places = withContext(Dispatchers.IO) {
                        offlineStore.searchPlaces(query, localZones)
                    }
                    if (requestId != searchRequestId) return@launch
                    searchState = if (places.isNotEmpty()) {
                        SearchUiState.Results(places, offline = true)
                    } else {
                        SearchUiState.Error(
                            error.message ?: resources.getString(R.string.search_error_generic),
                        )
                    }
                }
            }
        }
    }

    val voiceSearch = rememberVoiceSearch(
        localeTag = when (language) {
            AppSettings.LANGUAGE_ENGLISH -> "en-US"
            AppSettings.LANGUAGE_GERMAN -> "de-DE"
            AppSettings.LANGUAGE_FRENCH -> "fr-FR"
            AppSettings.LANGUAGE_ITALIAN -> "it-IT"
            AppSettings.LANGUAGE_RUSSIAN -> "ru-RU"
            AppSettings.LANGUAGE_JAPANESE -> "ja-JP"
            else -> "es-ES"
        },
        onResult = { text ->
            searchQuery = text
            submitSearch(text)
        },
        onError = { code ->
            Toast.makeText(context, voiceSearchErrorMessage(code), Toast.LENGTH_SHORT).show()
        },
    )

    fun resetCruiseState() {
        cruiseSession.reset()
        cruiseGuidance = null
        cruiseDataLoading = false
        cruiseHasData = false
        cruiseAnchor = null
        cruiseCountry = null
        cruiseCountryAnchor = null
        overspeedSpoken = false
    }

    fun stopCruise() {
        if (!cruiseActive) return
        cruiseActive = false
        CruiseService.stop(context)
        resetCruiseState()
        voice.stop()
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setCruiseMarkers([]);",
                null,
            )
        }
    }

    fun startCruise() {
        if (!hasLocationPermission(context)) {
            requestLocation()
            return
        }
        val profile = VehicleProfile.fromKey(vehicleProfile)
        if (!profile.motorized) {
            Toast.makeText(context, R.string.cruise_motorized_only, Toast.LENGTH_SHORT).show()
            return
        }
        if (isNavigating || destination != null) {
            routeRequestId += 1
            val wasNavigating = navigationSession != null
            navigationSession = null
            guidance = null
            isRerouting = false
            rerouteMessage = null
            routeLoading = false
            routeError = null
            route = null
            routeVariants = emptyList()
            selectedRouteVariant = null
            selectedVariantIndex = -1
            resetTransitPlanner()
            destination = null
            countryRules = null
            osmLimitsState = OsmLimitsState.AVAILABLE
            hudMode = false
            if (mapReady && mapError == null) {
                val stopNavigationJs = if (wasNavigating) {
                    "window.NvGps && window.NvGps.stopNavigation(); "
                } else {
                    ""
                }
                webView?.evaluateJavascript(
                    "${stopNavigationJs}window.NvGps && window.NvGps.clearRoute(); window.NvGps && window.NvGps.followUser();",
                    null,
                )
            }
        }
        resetCruiseState()
        val location = userLocation
        cruiseAnchor = location?.let { LatLng(it.latitude, it.longitude) }
        cruiseActive = true
        CruiseService.start(context)
        if (voiceEnabled) voice.speak("Modo crucero iniciado.", flush = true)
        recenter()
    }

    fun offlineRouteBlockMessage(place: PlaceResult, location: UserLocation): String? {
        if (isOnline) return null
        if (VehicleProfile.fromKey(vehicleProfile) == VehicleProfile.TRANSIT) {
            return resources.getString(R.string.route_transit_offline)
        }
        if (!offlineStore.hasRoutingDataForPoints(
                offlineZones,
                location.latitude,
                location.longitude,
                place.latitude,
                place.longitude,
            )
        ) {
            return resources.getString(R.string.route_need_internet_offline)
        }
        return null
    }

    fun selectPlace(place: PlaceResult) {
        if (cruiseActive) stopCruise()
        voiceSearch.stop()
        searchOpen = false
        searchRequestId += 1
        searchState = SearchUiState.Idle
        resetTransitPlanner()
        destination = place
        route = null
        routeVariants = emptyList()
        selectedRouteVariant = null
        selectedVariantIndex = -1
        osmLimitsState = OsmLimitsState.AVAILABLE
        routeError = null
        routeLoading = false
        val location = userLocation
        if (location == null) {
            routeError = resources.getString(R.string.route_need_location)
            if (mapReady && mapError == null) {
                webView?.evaluateJavascript("window.NvGps && window.NvGps.clearRoute();", null)
            }
            return
        }
        offlineRouteBlockMessage(place, location)?.let { message ->
            routeError = message
            if (mapReady && mapError == null) {
                webView?.evaluateJavascript("window.NvGps && window.NvGps.clearRoute();", null)
            }
            return
        }
        requestRoute(
            fromLatitude = location.latitude,
            fromLongitude = location.longitude,
            target = place,
            fit = true,
            isReroute = false,
        )
        startModeEstimates(location.latitude, location.longitude, place)
    }

    fun retryRoute() {
        val target = destination ?: return
        val location = userLocation
        if (location == null) {
            routeError = resources.getString(R.string.route_need_location)
            return
        }
        offlineRouteBlockMessage(target, location)?.let { message ->
            routeError = message
            return
        }
        requestRoute(
            fromLatitude = location.latitude,
            fromLongitude = location.longitude,
            target = target,
            fit = route == null,
            isReroute = false,
        )
        if (modeEstimates.isEmpty()) {
            startModeEstimates(location.latitude, location.longitude, target)
        }
    }

    fun cancelRoute() {
        routeRequestId += 1
        resetTransitPlanner()
        routeLoading = false
        routeError = null
        route = null
        routeVariants = emptyList()
        selectedRouteVariant = null
        selectedVariantIndex = -1
        destination = null
        countryRules = null
        osmLimitsState = OsmLimitsState.AVAILABLE
        hudMode = false
        tripStats = TripStats()
        lastStatsPosition = null
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.clearRoute(); window.NvGps && window.NvGps.followUser();",
                null,
            )
        }
    }

    fun startNavigation(simulated: Boolean = false) {
        val activeRoute = route ?: return
        val target = destination ?: return
        navigationSimulation = simulated
        routeError = null
        isRerouting = false
        rerouteMessage = null
        lastRerouteAt = 0L
        guidance = null
        tripStats = TripStats()
        lastStatsPosition = null
        hudMode = false
        liveAlternative = null
        navigationSession = NavigationSession(activeRoute)
        navCountryAnchor = null
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.startNavigation();",
                null,
            )
        }
        if (simulated) {
            val geometry = activeRoute.geometry
            if (geometry.size >= 2) {
                val start = geometry.first()
                userLocation = UserLocation(
                    latitude = start.latitude,
                    longitude = start.longitude,
                    accuracy = 5f,
                    speed = if (activeProfile.motorized) 12f else 4f,
                    bearing = bearingDegrees(start, geometry[1]).toFloat(),
                    altitude = 0.0,
                )
            }
            Toast.makeText(context, R.string.nav_simulated_started, Toast.LENGTH_SHORT).show()
        } else {
            // Al comenzar, recalcula desde la posición actual si el coche ya se movió.
            val location = userLocation
            if (location != null && isOnline &&
                selectedRouteVariant != RouteVariantKind.ALTERNATIVE &&
                activeRoute.geometry.isNotEmpty()
            ) {
                val from = LatLng(location.latitude, location.longitude)
                if (haversineMeters(from, activeRoute.geometry.first()) > 40.0) {
                    requestRoute(
                        fromLatitude = location.latitude,
                        fromLongitude = location.longitude,
                        target = target,
                        fit = false,
                        isReroute = true,
                    )
                }
            }
        }
    }

    fun finishNavigation() {
        routeRequestId += 1
        resetTransitPlanner()
        navigationSimulation = false
        navigationSession = null
        navCountryAnchor = null
        guidance = null
        isRerouting = false
        rerouteMessage = null
        routeLoading = false
        routeError = null
        route = null
        routeVariants = emptyList()
        selectedRouteVariant = null
        selectedVariantIndex = -1
        destination = null
        countryRules = null
        osmLimitsState = OsmLimitsState.AVAILABLE
        hudMode = false
        liveAlternative = null
        tripStats = TripStats()
        lastStatsPosition = null
        voice.stop()
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.stopNavigation(); window.NvGps && window.NvGps.clearRoute();",
                null,
            )
        }
    }

    fun acceptLiveAlternative() {
        val alternative = liveAlternative ?: return
        val target = destination ?: return
        val profile = VehicleProfile.fromKey(vehicleProfile)
        val altRoute = alternative.route.forVehicleProfile(profile)
        liveAlternative = null
        routeRequestId += 1
        isRerouting = false
        rerouteMessage = null
        lastRerouteAt = SystemClock.elapsedRealtime()
        route = altRoute
        routeVariants = emptyList()
        selectedVariantIndex = -1
        selectedRouteVariant = RouteVariantKind.ALTERNATIVE
        guidance = null
        navigationSession = NavigationSession(route = altRoute, openingMessage = "Ruta alternativa.")
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.showRoute(${buildRouteJson(altRoute, target, useMetric)}, true);",
                null,
            )
        }
    }

    val openSearch: () -> Unit = {
        voiceSearch.stop()
        searchRequestId += 1
        searchQuery = ""
        lastSubmittedQuery = ""
        searchState = SearchUiState.Idle
        searchOpen = true
    }

    LaunchedEffect(openSearchRequest, mapReady) {
        if (openSearchRequest > 0 && mapReady) {
            offlinePanelOpen = false
            offlineNotice = null
            openSearch()
        }
    }

    val closeSearch: () -> Unit = {
        voiceSearch.stop()
        searchRequestId += 1
        searchQuery = ""
        lastSubmittedQuery = ""
        searchState = SearchUiState.Idle
        searchOpen = false
    }

    val clearSearch: () -> Unit = {
        searchRequestId += 1
        searchQuery = ""
        lastSubmittedQuery = ""
        searchState = SearchUiState.Idle
    }

    val updateSearchQuery: (String) -> Unit = { value ->
        searchQuery = value
        searchRequestId += 1
        searchState = SearchUiState.Idle
    }

    LaunchedEffect(searchOpen, searchQuery) {
        if (!searchOpen) return@LaunchedEffect
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            if (searchState != SearchUiState.Idle) searchState = SearchUiState.Idle
            return@LaunchedEffect
        }
        fun alreadyHandled(): Boolean =
            query == lastSubmittedQuery && searchState !is SearchUiState.Idle
        if (alreadyHandled()) return@LaunchedEffect
        delay(350L)
        if (searchQuery.trim() == query && !alreadyHandled()) submitSearch(query)
    }

    fun toggleFavorite(place: PlaceResult) {
        val key = AppSettings.favoriteKey(place)
        val updated = if (favorites.any { AppSettings.favoriteKey(it) == key }) {
            favorites.filterNot { AppSettings.favoriteKey(it) == key }
        } else {
            favorites + place
        }
        favorites = updated
        settingsStore.saveFavorites(updated)
    }

    val showFavorites: () -> Unit = {
        searchOpen = false
        searchState = SearchUiState.Idle
        settingsOpen = false
        weatherOpen = false
        favoritesOpen = true
    }

    val showSettings: () -> Unit = {
        searchOpen = false
        searchState = SearchUiState.Idle
        favoritesOpen = false
        weatherOpen = false
        settingsOpen = true
    }

    val showWeather: () -> Unit = {
        searchOpen = false
        searchState = SearchUiState.Idle
        favoritesOpen = false
        settingsOpen = false
        weatherOpen = true
    }

    val selectVehicleProfile: (String) -> Unit = { mode ->
        val next = AppSettings.normalizeProfile(mode)
        if (next != vehicleProfile) {
            // El icono del mapa sigue al modo activo salvo que sea un marcador fijo.
            if (AppSettings.markerFollowsProfile(locationMarker)) {
                locationMarker = AppSettings.MARKER_AUTO
                settingsStore.locationMarker = AppSettings.MARKER_AUTO
            }
            val wasHiking = VehicleProfile.fromKey(vehicleProfile) == VehicleProfile.HIKING
            val isHiking = VehicleProfile.fromKey(next) == VehicleProfile.HIKING
            vehicleProfile = next
            settingsStore.vehicleProfile = next
            if (isHiking && !wasHiking) {
                if (!topoMap) {
                    topoMap = true
                    settingsStore.topoMap = true
                }
                if (!is3D) is3D = true
                if (!reliefEnabled) {
                    reliefEnabled = true
                    settingsStore.reliefEnabled = true
                }
            } else if (!isHiking && wasHiking) {
                topoMap = false
                settingsStore.topoMap = false
            }
            val target = destination
            val location = userLocation
            if (target != null && location != null && isOnline) {
                if (isNavigating) {
                    requestRoute(
                        fromLatitude = location.latitude,
                        fromLongitude = location.longitude,
                        target = target,
                        fit = false,
                        isReroute = true,
                    )
                } else if (route != null) {
                    requestRoute(
                        fromLatitude = location.latitude,
                        fromLongitude = location.longitude,
                        target = target,
                        fit = true,
                        isReroute = false,
                    )
                }
            }
        }
    }

    fun requestDownloadNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun startZoneDownload(area: OfflineArea, plan: OfflinePlan? = null): Boolean {
        offlineNotice = null
        offlineNoticeIsWarning = false
        val resolvedPlan = plan ?: OfflinePlanner.plan(area)
        val freeBytes = offlineStore.freeSpaceBytes()
        freeSpaceBytes = freeBytes
        if (!hasEnoughOfflineSpace(resolvedPlan.estimatedBytes, freeBytes)) {
            offlineNoticeIsWarning = true
            offlineNotice = resources.getString(
                R.string.offline_error_no_space,
                formatOfflineStorage(resolvedPlan.estimatedBytes),
                formatOfflineStorage(freeBytes),
            )
            return false
        }
        val started = OfflineDownloadManager.start(
            context.applicationContext,
            area,
            wifiOnly = wifiOnly,
        )
        if (started) requestDownloadNotificationPermission()
        return started
    }

    fun startZoneUpdate(area: OfflineArea, zoneId: String): Boolean {
        offlineNotice = null
        offlineNoticeIsWarning = false
        val plan = OfflinePlanner.plan(area)
        val freeBytes = offlineStore.freeSpaceBytes()
        freeSpaceBytes = freeBytes
        if (!hasEnoughOfflineSpace(plan.estimatedBytes, freeBytes)) {
            offlineNoticeIsWarning = true
            offlineNotice = resources.getString(
                R.string.offline_error_update_no_space,
                formatOfflineStorage(plan.estimatedBytes),
                formatOfflineStorage(freeBytes),
            )
            return false
        }
        val started = OfflineDownloadManager.start(
            context.applicationContext,
            area,
            wifiOnly = wifiOnly,
            updateZoneId = zoneId,
        )
        if (started) requestDownloadNotificationPermission()
        return started
    }

    val openOfflinePanel: () -> Unit = {
        searchOpen = false
        searchState = SearchUiState.Idle
        offlineNotice = null
        offlineNoticeIsWarning = false
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        offlinePanelOpen = true
    }

    val closeOfflinePanel: () -> Unit = {
        offlinePanelOpen = false
    }

    val closePlacePicker: () -> Unit = {
        placeRequestId += 1
        placePickerOpen = false
        placeState = PlacePickerState.Idle
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        offlinePanelOpen = true
    }

    val openPlacePicker: () -> Unit = {
        offlinePanelOpen = false
        offlineNotice = null
        offlineNoticeIsWarning = false
        searchOpen = false
        searchState = SearchUiState.Idle
        placeKind = OfflineAreaKind.COUNTRY
        placeQuery = ""
        placeResults = emptyList()
        placeRequestId += 1
        placeState = PlacePickerState.Idle
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        placePickerOpen = true
    }

    val selectPlaceKind: (OfflineAreaKind) -> Unit = { kind ->
        placeKind = kind
        placeRequestId += 1
        placeQuery = ""
        placeResults = emptyList()
        placeState = PlacePickerState.Idle
    }

    val searchPlaceAreas: () -> Unit = {
        val query = placeQuery.trim()
        if (query.isNotEmpty() && isOnline) {
            placeRequestId += 1
            val requestId = placeRequestId
            placeState = PlacePickerState.Searching
            OfflinePlaceApi.search(query, placeKind) { result ->
                if (requestId != placeRequestId) return@search
                placeState = result.fold(
                    onSuccess = { places ->
                        placeResults = places
                        PlacePickerState.Results(places)
                    },
                    onFailure = { error ->
                        PlacePickerState.SearchError(
                            error.message ?: resources.getString(R.string.search_error_generic),
                        )
                    },
                )
            }
        }
    }

    val preparePlaceArea: (OfflinePlaceResult) -> Unit = { place ->
        placeRequestId += 1
        val requestId = placeRequestId
        val kind = placeKind
        placeState = PlacePickerState.Preparing(place)
        OfflinePlaceApi.fetchArea(place, kind) { result ->
            if (requestId != placeRequestId) return@fetchArea
            result.onSuccess { area ->
                scope.launch {
                    val prepared = runCatching {
                        withContext(Dispatchers.Default) {
                            val plan = OfflinePlanner.plan(area)
                            val freeBytes = offlineStore.freeSpaceBytes()
                            plan to freeBytes
                        }
                    }
                    if (requestId != placeRequestId) return@launch
                    prepared.onSuccess { (plan, freeBytes) ->
                        freeSpaceBytes = freeBytes
                        placeState = PlacePickerState.Ready(place, area, plan)
                    }.onFailure { error ->
                        placeState = PlacePickerState.PrepareError(
                            place,
                            error.message ?: resources.getString(R.string.offline_place_prepare_error),
                        )
                    }
                }
            }.onFailure { error ->
                placeState = PlacePickerState.PrepareError(
                    place,
                    error.message ?: resources.getString(R.string.offline_place_prepare_error),
                )
            }
        }
    }

    val confirmPlaceArea: (OfflinePlaceResult, OfflineArea, OfflinePlan) -> Unit = { _, area, plan ->
        val started = startZoneDownload(area, plan)
        if (started) {
            placeRequestId += 1
            placePickerOpen = false
            placeState = PlacePickerState.Idle
        } else if (offlineNoticeIsWarning) {
            placeRequestId += 1
            placePickerOpen = false
            offlinePanelOpen = true
        }
    }

    val beginZoneSelection: () -> Unit = {
        offlinePanelOpen = false
        offlineNotice = null
        offlineNoticeIsWarning = false
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        searchOpen = false
        zoneSelecting = true
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.showZoneSelection($zoneRadiusKm);",
                null,
            )
        }
    }

    val cancelZoneSelection: () -> Unit = {
        zoneSelecting = false
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.clearZoneSelection();",
                null,
            )
        }
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        offlinePanelOpen = true
    }

    val selectZoneRadius: (Double) -> Unit = { radius ->
        zoneRadiusKm = radius
        if (zoneSelecting && mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setZoneSelectionRadius($radius);",
                null,
            )
        }
    }

    val confirmZoneDownload: () -> Unit = {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript("window.NvGps && window.NvGps.getCenter()") { raw ->
                val center = runCatching { JSONObject(raw ?: "") }.getOrNull()
                val latitude = center?.optDouble("latitude", Double.NaN) ?: Double.NaN
                val longitude = center?.optDouble("longitude", Double.NaN) ?: Double.NaN
                if (!latitude.isFinite() || !longitude.isFinite()) {
                    zoneSelecting = false
                    offlinePanelOpen = true
                    offlineNoticeIsWarning = true
                    offlineNotice = resources.getString(R.string.offline_error_center)
                    webView?.evaluateJavascript(
                        "window.NvGps && window.NvGps.clearZoneSelection();",
                        null,
                    )
                } else {
                    zoneSelecting = false
                    val started = startZoneDownload(
                        OfflineArea(
                            kind = OfflineAreaKind.CIRCLE,
                            centerLat = latitude,
                            centerLon = longitude,
                            radiusKm = zoneRadiusKm,
                        ),
                    )
                    if (!started && offlineNoticeIsWarning) {
                        offlinePanelOpen = true
                        webView?.evaluateJavascript(
                            "window.NvGps && window.NvGps.clearZoneSelection();",
                            null,
                        )
                    }
                }
            }
        }
    }

    val cancelDownload: () -> Unit = {
        OfflineDownloadManager.cancel()
    }

    val closeDownloadError: () -> Unit = {
        OfflineDownloadManager.dismissFailure()
        offlineNotice = null
        offlineNoticeIsWarning = false
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        offlinePanelOpen = true
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.clearZoneSelection();",
                null,
            )
        }
    }

    val viewOfflineZone: (OfflineZone) -> Unit = { zone ->
        offlinePanelOpen = false
        offlineNotice = null
        if (mapReady && mapError == null) {
            val box = zone.bounds
            val script = if (zone.kind != OfflineAreaKind.CIRCLE && box != null) {
                val center = if (zone.contains(zone.centerLat, zone.centerLon)) {
                    zone.centerLat to zone.centerLon
                } else {
                    val interior = interiorPointFor(zone.rings, box)
                    interior.latitude to interior.longitude
                }
                "window.NvGps && window.NvGps.goToBounds(${box.south},${box.west},${box.north},${box.east},${center.first},${center.second});"
            } else {
                "window.NvGps && window.NvGps.goToZone(${zone.centerLat},${zone.centerLon},${zone.radiusKm});"
            }
            webView?.evaluateJavascript(script, null)
        }
    }

    val deleteOfflineZone: (OfflineZone) -> Unit = { zone ->
        offlineZones = offlineStore.deleteZone(zone.id)
        offlineNotice = null
        offlineNoticeIsWarning = false
        freeSpaceBytes = offlineStore.freeSpaceBytes()
        if (offlineZones.isEmpty() && forceOffline) {
            forceOffline = false
            offlineStore.setForceOffline(false)
        }
    }

    val updateOfflineZone: (OfflineZone) -> Unit = { zone ->
        startZoneUpdate(zone.toArea(), zone.id)
    }

    val toggleForceOffline: (Boolean) -> Unit = { enabled ->
        forceOffline = enabled
        offlineStore.setForceOffline(enabled)
        offlineNotice = null
    }

    val toggleWifiOnly: (Boolean) -> Unit = { enabled ->
        offlineStore.setWifiOnly(enabled)
        wifiOnly = offlineStore.isWifiOnly()
    }

    val retry: () -> Unit = {
        searchRequestId += 1
        routeRequestId += 1
        mapError = null
        mapReady = false
        webView = null
        is3D = settingsStore.startView != AppSettings.START_VIEW_2D
        isFollowing = true
        searchOpen = false
        searchQuery = ""
        searchState = SearchUiState.Idle
        destination = null
        route = null
        routeLoading = false
        routeError = null
        navigationSession = null
        guidance = null
        cruiseActive = false
        CruiseService.stop(context)
        resetCruiseState()
        isRerouting = false
        rerouteMessage = null
        offlinePanelOpen = false
        zoneSelecting = false
        offlineNotice = null
        mapCenter = null
        voice.stop()
        reloadKey += 1
    }

    LaunchedEffect(isOnline) {
        if (!isOnline) return@LaunchedEffect
        val pending = offlineStore.loadPendingDownload() ?: return@LaunchedEffect
        val pendingArea = pending.area
        if (OfflineDownloadManager.snapshot.state !is OfflineDownloadUiState.Idle) {
            return@LaunchedEffect
        }
        val pendingPlan = withContext(Dispatchers.Default) { OfflinePlanner.plan(pendingArea) }
        var freeBytes = offlineStore.freeSpaceBytes()
        if (!hasEnoughOfflineSpace(pendingPlan.estimatedBytes, freeBytes)) {
            // No alcanza el espacio: se descarta la descarga pendiente y sus restos
            // para liberar espacio antes de volver a comprobarlo.
            offlineStore.clearPendingDownload()
            withContext(Dispatchers.IO) {
                offlineStore.cleanupFailedDownload(pendingPlan.tiles.map { it.relativePath })
                offlineStore.cleanupTempFiles()
                offlineStore.cleanupIfNoZones()
            }
            offlineZones = offlineStore.loadZones()
            freeBytes = offlineStore.freeSpaceBytes()
        }
        zoneSelecting = false
        offlinePanelOpen = false
        offlineNotice = null
        offlineNoticeIsWarning = false
        if (!hasEnoughOfflineSpace(pendingPlan.estimatedBytes, freeBytes)) {
            freeSpaceBytes = freeBytes
            offlineNoticeIsWarning = true
            offlineNotice = resources.getString(
                if (pending.zoneId != null) R.string.offline_error_update_resume_no_space
                else R.string.offline_error_resume_no_space,
                formatOfflineStorage(pendingPlan.estimatedBytes),
                formatOfflineStorage(freeBytes),
            )
            offlinePanelOpen = true
            if (mapReady && mapError == null) {
                webView?.evaluateJavascript(
                    "window.NvGps && window.NvGps.clearZoneSelection();",
                    null,
                )
            }
            return@LaunchedEffect
        }
        freeSpaceBytes = freeBytes
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.clearZoneSelection();",
                null,
            )
        }
        OfflineDownloadManager.start(
            context.applicationContext,
            pendingArea,
            wifiOnly = offlineStore.isWifiOnly(),
            updateZoneId = pending.zoneId,
        )
    }

    LaunchedEffect(offlineStore) {
        // Va después de la reanudación: si ya hay una descarga activa, no toca sus temporales.
        val state = OfflineDownloadManager.snapshot.state
        if (state !is OfflineDownloadUiState.Running &&
            state !is OfflineDownloadUiState.WaitingForWifi
        ) {
            withContext(Dispatchers.IO) { offlineStore.cleanupTempFiles() }
        }
    }

    LaunchedEffect(isOnline, isOnWifi, offlineZones, wifiOnly, offlinePanelOpen) {
        OfflineOsmBackfill.refresh(offlineStore)
        if (!isOnline || offlineZones.isEmpty()) return@LaunchedEffect
        if (wifiOnly && !isOnWifi) return@LaunchedEffect
        OfflineOsmBackfill.start(offlineStore)
    }

    LaunchedEffect(offlineZones, offlineStore) {
        OfflinePlaceBackfill.refresh(offlineStore)
        OfflinePlaceBackfill.start(offlineStore) { zones -> offlineZones = zones }
    }

    fun updateOverspeed(limitKmh: Int?, offRoute: Boolean, active: Boolean) {
        val location = userLocation ?: return
        val speedKmh = location.speed.coerceAtLeast(0f) * 3.6f
        val overspeedActive = active && motorizedVehicle && overspeedAlert && overspeedVoice &&
            voiceEnabled && !offRoute &&
            isOverspeed(
                speedKmh,
                limitKmh,
                alertEnabled = true,
                marginPercent = AppSettings.overspeedMarginPercent(overspeedMargin),
            )
        if (!overspeedActive) {
            overspeedSpoken = false
        } else if (!overspeedSpoken) {
            overspeedSpoken = true
            voice.speak(
                VoiceTemplates.forLocale(Locale.getDefault()).overspeed(limitKmh),
                flush = false,
            )
        }
    }

    fun updateCruise(location: UserLocation) {
        val point = LatLng(location.latitude, location.longitude)
        val refreshMeters = if (offlineActive) 1500.0 else 800.0
        val anchor = cruiseAnchor
        if (anchor == null || haversineMeters(anchor, point) > refreshMeters) {
            cruiseAnchor = point
        }
        val countryAnchor = cruiseCountryAnchor
        if (
            isOnline && !offlineActive &&
            (countryAnchor == null || haversineMeters(countryAnchor, point) > 25_000.0)
        ) {
            cruiseCountryAnchor = point
            NavigationApi.reverseCountry(location.latitude, location.longitude) { rules ->
                if (cruiseActive) cruiseCountry = rules
            }
        }
        val cruiseRadarMode = when {
            !radarWarnings || !motorizedVehicle -> RadarAlertMode.OFF
            else -> cruiseCountry?.radarAlertMode ?: RadarAlertMode.FULL
        }
        val effectiveRadarAllowed = cruiseRadarMode == RadarAlertMode.FULL
        val update = cruiseSession.update(
            latitude = location.latitude,
            longitude = location.longitude,
            speedMetersPerSecond = location.speed,
            bearingDegrees = location.bearing,
            radarAlertsAllowed = effectiveRadarAllowed,
            announceSpeedLimit = motorizedVehicle,
            dangerZoneAlerts = cruiseRadarMode == RadarAlertMode.ZONE,
        )
        cruiseGuidance = update.guidance.withWarningPolicy(
            motorized = motorizedVehicle,
            radarAllowed = effectiveRadarAllowed,
            dangerZoneAllowed = cruiseRadarMode == RadarAlertMode.ZONE,
        )
        update.announcements.forEach { announcement ->
            if (!voiceEnabled || !motorizedVehicle) return@forEach
            voice.speak(announcement.text, flush = announcement.flush)
        }
        updateOverspeed(
            limitKmh = if (motorizedVehicle) update.guidance.speedLimitKmh else null,
            offRoute = false,
            active = true,
        )
        webView?.evaluateJavascript(locationScript(location), null)
    }

    LaunchedEffect(cruiseActive, cruiseAnchor, offlineActive, isOnline, offlineZones) {
        if (!cruiseActive) return@LaunchedEffect
        val anchor = cruiseAnchor ?: return@LaunchedEffect
        cruiseDataLoading = true
        val localZones = offlineZones
        val useOnline = isOnline && !offlineActive
        val response = withContext(Dispatchers.IO) {
            val point = listOf(LatLng(anchor.latitude, anchor.longitude))
            val offline = offlineStore.loadOsmDataForGeometry(point, localZones)
                ?.toOsmRoadResponse()
            val online = if (useOnline) {
                fetchCruiseOsmData(anchor.latitude, anchor.longitude)
            } else {
                null
            }
            val offlineHasData = offline != null &&
                (offline.ways.isNotEmpty() || offline.cameras.isNotEmpty() ||
                    offline.averageSpeedZones.isNotEmpty())
            val onlineHasData = online != null &&
                (online.ways.isNotEmpty() || online.cameras.isNotEmpty() ||
                    online.averageSpeedZones.isNotEmpty())
            when {
                onlineHasData -> online
                offlineHasData -> offline
                else -> online ?: offline
            }
        }
        if (!cruiseActive) return@LaunchedEffect
        cruiseSession.updateData(response)
        cruiseHasData = response != null &&
            (response.ways.isNotEmpty() || response.cameras.isNotEmpty() ||
                response.averageSpeedZones.isNotEmpty())
        cruiseDataLoading = false
        cruiseDataVersion += 1
    }

    LaunchedEffect(
        cruiseActive,
        mapReady,
        webView,
        navigationSession,
        activeProfile,
        cruiseCountry,
        cruiseDataVersion,
    ) {
        if (!cruiseActive || navigationSession != null) return@LaunchedEffect
        cruiseLocationFlow.collectLatest { location ->
            if (location == null || !mapReady) return@collectLatest
            updateCruise(location)
        }
    }

    LaunchedEffect(isNavigating) {
    onPipAllowedChange?.invoke(isNavigating)
}

LaunchedEffect(autozoomEnabled, mapReady, webView) {
    if (mapReady && mapError == null) {
        webView?.evaluateJavascript(
            "window.NvGps && window.NvGps.setAutozoom($autozoomEnabled);",
            null,
        )
    }
}

LaunchedEffect(mapOsmFeatures, mapReady, mapError, webView) {
    if (!mapReady || mapError != null) return@LaunchedEffect
    val signs = buildTrafficSignsJson(mapOsmFeatures?.trafficSigns.orEmpty())
    webView?.evaluateJavascript(
        "window.NvGps && window.NvGps.setTrafficSigns($signs);",
        null,
    )
}

val routeExtrasKeyValue = route?.let { current ->
    "${current.geometry.size}:${current.distanceMeters}:${current.geometry.firstOrNull()?.latitude}:${current.geometry.firstOrNull()?.longitude}"
}
LaunchedEffect(routeExtrasKeyValue) {
    val current = route
    if (current == null || current.geometry.size < 2 || activeProfile == VehicleProfile.TRANSIT) {
        elevationProfile = null
        elevationLoading = false
        return@LaunchedEffect
    }
    val key = routeExtrasKeyValue
    routeExtrasKey = key
    elevationLoading = true
    elevationProfile = null
    RouteElevationApi.fetch(current) { profile ->
        if (routeExtrasKey == key) {
            elevationProfile = profile
            elevationLoading = false
        }
    }
}
LaunchedEffect(routeExtrasKeyValue, showPlacesOnRoute, isOnline, useOfflineMap, poiCategories) {
    val current = route
    if (current == null || current.geometry.size < 2 || !showPlacesOnRoute ||
        !isOnline || useOfflineMap || activeProfile == VehicleProfile.TRANSIT
    ) {
        placesOnRoute = emptyList()
        placesLoading = false
        return@LaunchedEffect
    }
    val key = routeExtrasKeyValue
    routeExtrasKey = key
    placesLoading = true
    placesOnRoute = emptyList()
    OsmPlacesAlongRoute.fetch(current, poiCategories) { places ->
        if (routeExtrasKey == key) {
            placesOnRoute = places
            placesLoading = false
        }
    }
}

LaunchedEffect(
    isNavigating,
    liveAlternativesEnabled,
    isOnline,
    useOfflineMap,
    motorizedVehicle,
    destination?.latitude,
    destination?.longitude,
    vehicleProfile,
) {
    liveAlternative = null
    if (!isNavigating || !liveAlternativesEnabled || !isOnline || useOfflineMap ||
        !motorizedVehicle
    ) {
        return@LaunchedEffect
    }
    val target = destination ?: return@LaunchedEffect
    val profile = activeProfile
    while (true) {
        delay(90_000L)
        val session = navigationSession ?: break
        val location = userLocation ?: continue
        val currentGuidance = guidance ?: continue
        val currentRoute = route ?: continue
        if (currentGuidance.arrived || isRerouting) continue
        if (currentGuidance.remainingDistanceMeters <= 300.0) break
        var finished = false
        var active = true
        NavigationApi.route(
            fromLatitude = location.latitude,
            fromLongitude = location.longitude,
            toLatitude = target.latitude,
            toLongitude = target.longitude,
            options = RouteOptions(profile = profile, alternates = 2),
        ) { result ->
            finished = true
            if (!active || navigationSession !== session) return@route
            val response = result.getOrNull() ?: return@route
            val primary = currentRoute.copy(
                steps = emptyList(),
                durationSeconds = currentGuidance.remainingDurationSeconds,
                distanceMeters = currentGuidance.remainingDistanceMeters,
                speedCameras = emptyList(),
                speedLimitSigns = emptyList(),
                trafficSignals = emptyList(),
                averageSpeedZones = emptyList(),
            )
            val best = bestLiveAlternative(primary, listOf(response.route) + response.alternates)
            if (best != null && navigationSession === session) liveAlternative = best
        }
        var waited = 0
        while (!finished && waited < 150) {
            delay(100L)
            waited += 1
        }
        active = false
    }
}

LaunchedEffect(userLocation, mapReady, webView, navigationSession, activeProfile, cruiseActive, cruiseCountry, countryRules) {
        val location = userLocation
        if (!mapReady || location == null) return@LaunchedEffect
        val session = navigationSession
        if (session == null) {
            if (cruiseActive) return@LaunchedEffect
            cruiseGuidance = null
            webView?.evaluateJavascript(locationScript(location), null)
            return@LaunchedEffect
        }
        // Al cruzar una frontera cambia la normativa de avisos; se revisa cada 25 km.
        if (isOnline) {
            val point = LatLng(location.latitude, location.longitude)
            val anchor = navCountryAnchor
            if (anchor == null || haversineMeters(anchor, point) > 25_000.0) {
                navCountryAnchor = point
                NavigationApi.reverseCountry(location.latitude, location.longitude) { rules ->
                    if (rules != null && navigationSession != null) countryRules = rules
                }
            }
        }
        val navRadarMode = when {
            !radarWarnings || !motorizedVehicle -> RadarAlertMode.OFF
            else -> countryRules?.radarAlertMode ?: RadarAlertMode.FULL
        }
        val update = if (!session.hasStarted) {
            session.begin(location.latitude, location.longitude, location.accuracy, navRadarMode)
        } else {
            session.update(location.latitude, location.longitude, location.accuracy, navRadarMode)
        }
        val effectiveRadarWarnings = navRadarMode == RadarAlertMode.FULL
        val dangerZoneWarnings = navRadarMode == RadarAlertMode.ZONE
        val effectiveLaneWarnings = laneWarnings && motorizedVehicle
        guidance = update.guidance.withWarningPolicy(
            motorized = motorizedVehicle,
            radarAllowed = effectiveRadarWarnings,
            laneAllowed = effectiveLaneWarnings,
            dangerZoneAllowed = dangerZoneWarnings,
        )
        val previousFix = lastStatsPosition
        val distanceSinceFix = previousFix?.let { fix ->
            haversineMeters(fix, LatLng(location.latitude, location.longitude))
        }
        tripStats = tripStats.update(
            location.speed,
            location.altitude.takeIf { it != 0.0 },
            distanceSinceFix,
        )
        lastStatsPosition = LatLng(location.latitude, location.longitude)
        update.announcements.forEach { announcement ->
            if (!voiceEnabled) return@forEach
            val allowed = when (announcement.phase) {
                VoicePhase.RADAR, VoicePhase.AVERAGE_SPEED_ZONE -> effectiveRadarWarnings
                VoicePhase.DANGER_ZONE -> dangerZoneWarnings
                VoicePhase.LANE -> effectiveLaneWarnings
                VoicePhase.SPEED_LIMIT -> motorizedVehicle
                else -> true
            }
            if (!allowed) return@forEach
            voice.speak(announcement.text, flush = announcement.flush)
        }
        updateOverspeed(
            limitKmh = if (motorizedVehicle) update.guidance.speedLimitKmh else null,
            offRoute = update.guidance.offRoute,
            active = isNavigating,
        )
        val navContextScript = "window.NvGps && window.NvGps.setNavigationContext(" +
            "${((location.speed.coerceAtLeast(0f)) * 3.6f)}," +
            "${if (update.guidance.arrived) -1.0 else update.guidance.distanceToManeuverMeters});"
        webView?.evaluateJavascript(
            locationScript(location, update.guidance.routeBearing) + navContextScript,
            null,
        )
        if (update.guidance.offRoute && !update.guidance.arrived && autoReroute) {
            maybeReroute(session, location)
        }
    }

    LaunchedEffect(cruiseActive, cruiseGuidance?.nearbyCameras, mapReady, webView) {
        if (!mapReady || mapError != null || !cruiseActive) return@LaunchedEffect
        val cameras = JSONArray()
        cruiseGuidance?.nearbyCameras?.take(60)?.forEach { camera ->
            val item = JSONObject()
                .put("lat", camera.latitude)
                .put("lon", camera.longitude)
            camera.speedLimitKmh?.let { limit -> item.put("limit", limit) }
            camera.type?.let { type -> item.put("type", type.key) }
            cameras.put(item)
        }
        webView?.evaluateJavascript(
            "window.NvGps && window.NvGps.setCruiseMarkers($cameras);",
            null,
        )
    }

    LaunchedEffect(rerouteMessage, navigationSession) {
        if (rerouteMessage != null) {
            delay(REROUTE_RETRY_DELAY_MS)
            val session = navigationSession
            val location = latestLocation.value
            if (session != null && location != null && rerouteMessage != null && !isRerouting) {
                maybeReroute(session, location, force = true)
            }
        }
    }

    LaunchedEffect(useOfflineMap, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setOfflineMode($useOfflineMap);",
                null,
            )
        }
    }

    LaunchedEffect(useOfflineMap, mapReady, webView, offlineZoomLimit) {
        if (mapReady && mapError == null) {
            val vectorZoom = offlineZoomLimit?.first ?: 19
            val demZoom = offlineZoomLimit?.second ?: 12
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setOfflineZoomLimit($vectorZoom,$demZoom);",
                null,
            )
        }
    }

    LaunchedEffect(buildings3D, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setBuildings($buildings3D);",
                null,
            )
        }
    }

    LaunchedEffect(reliefEnabled, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setRelief($reliefEnabled);",
                null,
            )
        }
    }

    LaunchedEffect(topoMap, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setTopoMap($topoMap);",
                null,
            )
        }
    }

    LaunchedEffect(navigationSimulation, navigationSession) {
        if (!navigationSimulation || navigationSession == null) return@LaunchedEffect
        val activeRoute = route ?: return@LaunchedEffect
        val geometry = activeRoute.geometry
        val total = activeRoute.distanceMeters
        if (geometry.size < 2 || total <= 0.0) return@LaunchedEffect
        val motorized = activeProfile.motorized
        val averageSpeed = total / activeRoute.durationSeconds.coerceAtLeast(1.0)
        val speed = if (motorized) {
            (averageSpeed * 2.5).coerceIn(11.0, 40.0)
        } else {
            (averageSpeed * 6.0).coerceIn(3.5, 15.0)
        }
        var travelled = 0.0
        while (true) {
            val point = routePointAtDistance(geometry, travelled) ?: break
            val simulated = UserLocation(
                latitude = point.latitude,
                longitude = point.longitude,
                accuracy = 5f,
                speed = speed.toFloat(),
                bearing = point.bearingDegrees,
                altitude = 0.0,
            )
            userLocation = simulated
            cruiseLocationFlow.value = simulated
            if (travelled >= total) break
            travelled += speed
            delay(1000L)
        }
    }

    MapLayerSyncEffects(
        mapReady = mapReady,
        mapError = mapError,
        webView = webView,
        mapTheme = mapTheme,
        mapOrientation = mapOrientation,
        locationMarker = locationMarker,
        vehicleProfile = vehicleProfile,
        isNavigating = isNavigating,
        showPois = showPois,
        poiCategories = poiCategories,
        showHouseNumbers = showHouseNumbers,
        showRadarsOnMap = showRadarsOnMap,
        countryRules = countryRules,
        showSpeedLimitsOnMap = showSpeedLimitsOnMap,
        showTrafficSignals = showTrafficSignals,
    )

    RoadEventsEffects(
        mapReady = mapReady,
        mapError = mapError,
        webView = webView,
        mapFeatureLatCell = mapFeatureLatCell,
        mapFeatureLonCell = mapFeatureLonCell,
        isOnline = isOnline,
        useOfflineMap = useOfflineMap,
        hasMapAnchor = mapCenter != null || userLocation != null,
        showRoadEvents = showRoadEvents,
    )

    LaunchedEffect(
        mapReady,
        mapFeatureLatCell,
        mapFeatureLonCell,
        isOnline,
        useOfflineMap,
        offlineZones,
    ) {
        if (!mapReady) return@LaunchedEffect
        delay(500L)
        val center = LatLng(mapFeatureLatCell / 100.0, mapFeatureLonCell / 100.0)
        val localZones = offlineZones
        val useOnline = isOnline && !useOfflineMap
        val response = withContext(Dispatchers.IO) {
            val offline = offlineStore.loadOsmDataForGeometry(listOf(center), localZones)
                ?.toOsmRoadResponse()
            val online = if (useOnline) fetchMapOsmData(center.latitude, center.longitude) else null
            when {
                online != null && online.hasMapFeatures() -> online
                offline != null && offline.hasMapFeatures() -> offline
                else -> online ?: offline
            }
        }
        mapOsmFeatures = response
    }

    LaunchedEffect(mapOsmFeatures, vehicleProfile, useMetric, mapReady, webView) {
        if (!mapReady || mapError != null) return@LaunchedEffect
        val extras = mapOsmFeatures?.let {
            buildMapExtrasJson(it, useMetric, VehicleProfile.fromKey(vehicleProfile))
        } ?: JSONObject()
        webView?.evaluateJavascript(
            "window.NvGps && window.NvGps.setMapExtras($extras);",
            null,
        )
    }

    LaunchedEffect(vehicleProfile, mapReady, webView) {
        if (mapReady && mapError == null) {
            val profile = VehicleProfile.fromKey(vehicleProfile).key
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setVehicleProfile('$profile');",
                null,
            )
        }
    }

    LaunchedEffect(showScale, useMetric, mapReady, webView) {
        if (mapReady && mapError == null) {
            val unit = if (useMetric) "metric" else "imperial"
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setScale($showScale, '$unit');",
                null,
            )
        }
    }

    LaunchedEffect(showStreetNames, showPlaceNames, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && (window.NvGps.setStreetNames($showStreetNames), " +
                    "window.NvGps.setPlaceNames($showPlaceNames));",
                null,
            )
        }
    }

    LaunchedEffect(is3D, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.set3D($is3D);",
                null,
            )
        }
    }

    val downloadOutcome = OfflineDownloadManager.outcome
    LaunchedEffect(downloadOutcome?.id) {
        val outcome = downloadOutcome ?: return@LaunchedEffect
        offlinePanelOpen = true
        zoneSelecting = false
        when (outcome) {
            is OfflineDownloadOutcome.Completed -> {
                offlineZones = offlineStore.loadZones()
                offlineNoticeIsWarning = false
                freeSpaceBytes = offlineStore.freeSpaceBytes()
                offlineNotice = resources.getString(
                    if (outcome.updated) R.string.offline_update_done
                    else R.string.offline_download_done,
                    formatOfflineMegabytes(outcome.zone.sizeBytes),
                )
            }
            is OfflineDownloadOutcome.Cancelled -> Unit
        }
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.clearZoneSelection();",
                null,
            )
        }
        OfflineDownloadManager.consumeOutcome(outcome.id)
    }

    LaunchedEffect(navigationSession, guidance, destinationName, timeFormat24h) {
        val session = navigationSession
        val current = guidance
        if (session == null || current == null) {
            NoriqWidgets.updateNavigation(context, null, null, null)
        } else if (current.arrived) {
            NoriqWidgets.updateNavigation(
                context,
                destinationName,
                resources.getString(R.string.nav_arrived_title),
                "",
            )
        } else {
            NoriqWidgets.updateNavigation(
                context,
                destinationName,
                "${formatDistanceMeters(current.remainingDistanceMeters)} · " +
                    formatDuration(current.remainingDurationSeconds),
                formatEta(current.remainingDurationSeconds, timeFormat24h),
            )
        }
    }

    BackHandler(enabled = cruiseActive && !isNavigating) { stopCruise() }
    BackHandler(enabled = favoritesOpen) { favoritesOpen = false }
    BackHandler(enabled = settingsOpen) { settingsOpen = false }
    BackHandler(enabled = weatherOpen) { weatherOpen = false }
    BackHandler(enabled = searchOpen) { closeSearch() }
    BackHandler(enabled = !searchOpen && previewActive) { cancelRoute() }
    BackHandler(enabled = transitStopState != null) {
        transitStopRequestId += 1
        transitStopState = null
    }
    BackHandler(
        enabled = downloadState is OfflineDownloadUiState.Running ||
            downloadState is OfflineDownloadUiState.WaitingForWifi,
    ) { cancelDownload() }
    BackHandler(enabled = downloadState is OfflineDownloadUiState.Failed) { closeDownloadError() }
    BackHandler(enabled = zoneSelecting) { cancelZoneSelection() }
    BackHandler(enabled = placePickerOpen && !zoneSelecting) { closePlacePicker() }
    BackHandler(enabled = offlinePanelOpen && !zoneSelecting && !placePickerOpen) { closeOfflinePanel() }
    BackHandler(enabled = hudMode && isNavigating) { hudMode = false }

    CompositionLocalProvider(
        LocalSpeedSignStyle provides SpeedSignStyle(
            countryCode = activeCountry?.code,
            byCountry = signColorByCountry,
        ),
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MAP_BACKGROUND),
    ) {
        key(reloadKey) {
            MapWebView(
                modifier = Modifier.fillMaxSize(),
                offlineStore = offlineStore,
                offlineMode = useOfflineMap,
                initialTopo = topoMap,
                initialTheme = AppSettings.normalizeTheme(mapTheme),
                initialProfile = VehicleProfile.fromKey(vehicleProfile).key,
                initialCenter = initialMapCenter,
                onWebViewCreated = { view -> webView = view },
                onMapReady = {
                    mapReady = true
                    mapError = null
                },
                onMapError = { message ->
                    Log.w(TAG, "Map error: $message")
                    mapReady = false
                    mapError = message
                },
                onFollowChanged = { following -> isFollowing = following },
                onMapBearing = { bearing -> mapBearing = bearing },
                onMapCenterChanged = { latitude, longitude ->
                    mapCenter = LatLng(latitude, longitude)
                },
                onTransitStopSelected = { stopId, name, latitude, longitude ->
                    openTransitStop(stopId, name, latitude, longitude)
                },
            )
        }

        val showTopHeader = !pipActive && (isNavigating || (!previewActive && !panelOverlayActive))
        if (showTopHeader || offlineOutside != null || offlineMissingMap) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(
                        start = if (isNavigating || cruiseActive) 8.dp else 14.dp,
                        end = when {
                            isNavigating -> 94.dp
                            cruiseActive -> 8.dp
                            else -> 14.dp
                        },
                    )
                    .padding(top = if (isNavigating || cruiseActive) 6.dp else 10.dp),
            ) {
                if (isNavigating && !pipActive) {
                    NavigationHud(
                        guidance = guidance,
                        destinationName = destinationName,
                        isRerouting = isRerouting,
                        rerouteMessage = rerouteMessage,
                        following = isFollowing,
                        onBackToRoute = recenter,
                        metric = useMetric,
                        tripStats = tripStats,
                        use24h = timeFormat24h,
                        limitsState = if (motorizedVehicle) osmLimitsState else null,
                        onReportSpeedLimit = if (isOnline && !useOfflineMap && motorizedVehicle &&
                            (guidance?.speedLimitKmh ?: 0) > 0
                        ) {
                            {
                                val location = userLocation
                                val limit = guidance?.speedLimitKmh ?: 0
                                if (location != null && limit > 0) {
                                    openSpeedLimitReport(location.latitude, location.longitude, limit)
                                }
                            }
                        } else {
                            null
                        },
                        liveAlternative = liveAlternative,
                        onAcceptLiveAlternative = { acceptLiveAlternative() },
                    )
                } else if (showTopHeader) {
                    if (cruiseActive) {
                        CruiseHud(
                            guidance = cruiseGuidance,
                            hasFix = userLocation != null,
                            hasData = cruiseHasData,
                            dataLoading = cruiseDataLoading,
                            restrictedCountryName = cruiseCountry
                                ?.takeIf {
                                    it.radarAlertMode != RadarAlertMode.FULL &&
                                        radarWarnings && motorizedVehicle
                                }
                                ?.name,
                            metric = useMetric,
                            onExit = { stopCruise() },
                            onReportSpeedLimit = if (isOnline && !useOfflineMap && motorizedVehicle &&
                                (cruiseGuidance?.speedLimitKmh ?: 0) > 0
                            ) {
                                {
                                    val location = userLocation
                                    val limit = cruiseGuidance?.speedLimitKmh ?: 0
                                    if (location != null && limit > 0) {
                                        openSpeedLimitReport(location.latitude, location.longitude, limit)
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BrandCard(is3D = is3D, offline = useOfflineMap)
                            Spacer(Modifier.width(10.dp))
                            if (showCompass) {
                                CompassRose(
                                    rotationDegrees = mapBearing,
                                    onClick = resetNorth,
                                    description = stringResource(R.string.cd_compass),
                                    size = 52.dp,
                                    labels = cardinalLabels,
                                    is3D = is3D,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !hasLocationPermission && mapError == null && !searchOpen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            LocationPermissionCard(
                                openSettings = openSettings,
                                onRequest = requestLocation,
                            )
                        }
                    }

                    if (searchOpen) {
                        Spacer(Modifier.height(10.dp))
                        SearchPanel(
                            query = searchQuery,
                            onQueryChange = updateSearchQuery,
                            state = searchState,
                            onSearch = { submitSearch() },
                            onClose = closeSearch,
                            onClear = clearSearch,
                            onPlaceSelected = { place -> selectPlace(place) },
                            onRetry = { submitSearch() },
                            onImportGpx = { gpxImportLauncher.launch(arrayOf("*/*")) },
                            favoriteKeys = favorites
                                .map { AppSettings.favoriteKey(it) }
                                .toSet(),
                            onToggleFavorite = { place -> toggleFavorite(place) },
                            voiceListening = voiceSearch.listening,
                            onVoiceClick = voiceSearch.start,
                        )
                    }
                }
                if (offlineOutside != null) {
                    if (showTopHeader) Spacer(Modifier.height(10.dp))
                    OfflineOutsideNotice(
                        zoneName = offlineOutside.zone.name,
                        distanceKm = offlineOutside.distanceKm,
                        onGoToNearest = { viewOfflineZone(offlineOutside.zone) },
                    )
                }
                if (offlineMissingMap) {
                    if (showTopHeader) Spacer(Modifier.height(10.dp))
                    OfflineMissingNotice(
                        onOpenOffline = { offlinePanelOpen = true },
                    )
                }
            }
        }

        if (isNavigating && !hudMode && !pipActive && mapReady && mapError == null) {
            NavigationSidebar(
                guidance = guidance,
                destinationName = destinationName,
                routeTotalDistanceMeters = navigationSession?.route?.distanceMeters,
                use24h = timeFormat24h,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 6.dp, end = 6.dp, bottom = 6.dp),
            )
        }

        val activeNavigationRoute = route
        val activeNavigationGuidance = guidance
        if (isNavigating && routeBarEnabled && !hudMode && !pipActive && mapReady && mapError == null &&
            activeNavigationRoute != null && activeNavigationGuidance != null
        ) {
            MapRouteBarHost(
                route = activeNavigationRoute,
                guidance = activeNavigationGuidance,
                radarWarnings = radarWarnings,
                motorizedVehicle = motorizedVehicle,
                countryRules = countryRules,
                metric = useMetric,
            )
        }

        if (!hudMode && !pipActive && !previewActive && (isNavigating || cruiseActive)) {
            val street = if (isNavigating) guidance?.currentStreet else cruiseGuidance?.currentStreet
            val altitudeText = userLocation?.altitude?.takeIf { it != 0.0 }?.let { altitude ->
                stringResource(R.string.nav_elevation_only, "${altitude.roundToInt()} m")
            }
            val statusText = when {
                !street.isNullOrBlank() && altitudeText != null ->
                    stringResource(R.string.nav_current_street, street, altitudeText)
                !street.isNullOrBlank() -> street
                else -> altitudeText
            }
            val navGuidance = guidance
            val navProgress = (route?.distanceMeters ?: 0.0) -
                (navGuidance?.remainingDistanceMeters ?: 0.0)
            val nextPlace = if (isNavigating && navGuidance != null && !navGuidance.arrived) {
                placesOnRoute.firstOrNull { place ->
                    place.routeProgressMeters > navProgress + 15.0 &&
                        place.routeProgressMeters - navProgress <= 3000.0
                }
            } else {
                null
            }
            val nextPlaceText = nextPlace?.let { place ->
                stringResource(
                    R.string.nav_next_place,
                    place.name,
                    formatDistanceMeters(place.routeProgressMeters - navProgress),
                )
            }
            if (statusText != null || nextPlaceText != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 122.dp, start = 14.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (statusText != null) MapStatusPill(text = statusText)
                    if (nextPlaceText != null) MapStatusPill(text = nextPlaceText)
                }
            }
        }

        val junctionGuidance = guidance
        if (isNavigating && !hudMode && !pipActive && !previewActive && junctionGuidance != null &&
            !junctionGuidance.arrived &&
            junctionGuidance.distanceToManeuverMeters in 0.0..90.0 &&
            (junctionGuidance.laneGuide != null ||
                junctionGuidance.maneuverType !in listOf(0, 4, 5, 6))
        ) {
            JunctionViewOverlay(
                laneGuide = junctionGuidance.laneGuide,
                maneuverType = junctionGuidance.maneuverType,
                streetName = junctionGuidance.currentStreet,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 176.dp, start = 14.dp, end = 14.dp),
            )
        }

        if (pipActive && isNavigating) {
            val pipText = guidance?.let { current ->
                "${formatDistanceMeters(current.distanceToManeuverMeters)} · ${current.instruction}"
            } ?: stringResource(R.string.nav_preparing)
            MapStatusPill(
                text = pipText,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(6.dp),
            )
        }

        if (zoneSelecting) {
            MapZoneSelectionHost(
                mapCenter = mapCenter,
                userLocation = userLocation,
                radiusKm = zoneRadiusKm,
                freeSpaceBytes = freeSpaceBytes,
                onRadiusSelected = selectZoneRadius,
                onCancel = cancelZoneSelection,
                onDownload = confirmZoneDownload,
            )
        } else if (downloadState is OfflineDownloadUiState.Running ||
            downloadState is OfflineDownloadUiState.WaitingForWifi ||
            downloadState is OfflineDownloadUiState.Failed
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OfflineDownloadCard(
                    state = downloadState,
                    cancelling = downloadCancelling,
                    isUpdate = downloadSnapshot.updateZoneId != null,
                    onCancel = cancelDownload,
                    onRetry = {
                        val snapshot = OfflineDownloadManager.snapshot
                        snapshot.request?.let { request ->
                            val zoneId = snapshot.updateZoneId
                            val started = if (zoneId != null) {
                                startZoneUpdate(request, zoneId)
                            } else {
                                startZoneDownload(request)
                            }
                            if (!started && offlineNoticeIsWarning) {
                                OfflineDownloadManager.dismissFailure()
                                offlinePanelOpen = true
                                if (mapReady && mapError == null) {
                                    webView?.evaluateJavascript(
                                        "window.NvGps && window.NvGps.clearZoneSelection();",
                                        null,
                                    )
                                }
                            }
                        }
                    },
                    onClose = closeDownloadError,
                )
            }
        } else if (placePickerOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlacePickerCard(
                    kind = placeKind,
                    query = placeQuery,
                    state = placeState,
                    isOnline = isOnline,
                    freeSpaceBytes = freeSpaceBytes,
                    onKindSelected = selectPlaceKind,
                    onCircleSelected = {
                        placeRequestId += 1
                        placePickerOpen = false
                        placeState = PlacePickerState.Idle
                        beginZoneSelection()
                    },
                    onQueryChange = { value -> placeQuery = value },
                    onSearch = searchPlaceAreas,
                    onPlaceSelected = preparePlaceArea,
                    onConfirm = confirmPlaceArea,
                    onCancelPreparation = {
                        placeRequestId += 1
                        placeState = if (placeResults.isNotEmpty()) {
                            PlacePickerState.Results(placeResults)
                        } else {
                            PlacePickerState.Idle
                        }
                        freeSpaceBytes = offlineStore.freeSpaceBytes()
                    },
                    onRetryPrepare = preparePlaceArea,
                    onClose = closePlacePicker,
                )
            }
        } else if (offlinePanelOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OfflinePanel(
                    zones = offlineZones,
                    forceOffline = forceOffline,
                    offlineActive = offlineActive && !navigationOnline,
                    isOnline = isOnline,
                    notice = offlineNotice,
                    noticeIsWarning = offlineNoticeIsWarning,
                    freeSpaceBytes = freeSpaceBytes,
                    wifiOnly = wifiOnly,
                    osmStatuses = osmStatuses,
                    placeStatuses = placeStatuses,
                    onToggleForceOffline = toggleForceOffline,
                    onToggleWifiOnly = toggleWifiOnly,
                    onDownloadZone = openPlacePicker,
                    onViewZone = viewOfflineZone,
                    onUpdateZone = updateOfflineZone,
                    onDeleteZone = deleteOfflineZone,
                    onClose = closeOfflinePanel,
                )
            }
        } else if (favoritesOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FavoritesPanel(
                    favorites = favorites,
                    onSelect = { place ->
                        favoritesOpen = false
                        selectPlace(place)
                    },
                    onRemove = { place -> toggleFavorite(place) },
                    onClose = { favoritesOpen = false },
                )
            }
        } else if (weatherOpen) {
            WeatherPanelHost(
                latitude = userLocation?.latitude,
                longitude = userLocation?.longitude,
                metric = useMetric,
                online = isOnline && !offlineActive,
                onClose = { weatherOpen = false },
            )
        } else if (settingsOpen) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SettingsPanel(
                    language = language,
                    voiceEnabled = voiceEnabled,
                    onVoiceChange = { enabled ->
                        voiceEnabled = enabled
                        settingsStore.voiceEnabled = enabled
                        if (!enabled) voice.stop()
                    },
                    dashcamEnabled = dashcamEnabled,
                    onDashcamChange = { enabled ->
                        when {
                            !enabled -> {
                                dashcamEnabled = false
                                settingsStore.dashcamEnabled = false
                            }
                            DashcamRecorder.hasPermission(context) -> {
                                dashcamEnabled = true
                                settingsStore.dashcamEnabled = true
                            }
                            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    buildings3D = buildings3D,
                    onBuildings3DChange = { enabled ->
                        buildings3D = enabled
                        settingsStore.buildings3D = enabled
                    },
                    reliefEnabled = reliefEnabled,
                    onReliefChange = { enabled ->
                        reliefEnabled = enabled
                        settingsStore.reliefEnabled = enabled
                    },
                    topoMap = topoMap,
                    onTopoMapChange = { enabled ->
                        topoMap = enabled
                        settingsStore.topoMap = enabled
                    },
                    mapTheme = mapTheme,
                    onMapThemeChange = { mode ->
                        mapTheme = AppSettings.normalizeTheme(mode)
                        settingsStore.mapTheme = mapTheme
                    },
                    mapOrientation = mapOrientation,
                    onMapOrientationChange = { mode ->
                        mapOrientation = AppSettings.normalizeOrientation(mode)
                        settingsStore.mapOrientation = mapOrientation
                    },
                    showZoomButtons = showZoomButtons,
                    onShowZoomButtonsChange = { enabled ->
                        showZoomButtons = enabled
                        settingsStore.showZoomButtons = enabled
                    },
                    showCompass = showCompass,
                    onShowCompassChange = { enabled ->
                        showCompass = enabled
                        settingsStore.showCompass = enabled
                    },
                    showScale = showScale,
                    onShowScaleChange = { enabled ->
                        showScale = enabled
                        settingsStore.showScale = enabled
                    },
                    startView = startView,
                    onStartViewChange = { mode ->
                        startView = AppSettings.normalizeStartView(mode)
                        settingsStore.startView = startView
                    },
                    showStreetNames = showStreetNames,
                    onShowStreetNamesChange = { enabled ->
                        showStreetNames = enabled
                        settingsStore.showStreetNames = enabled
                    },
                    showPlaceNames = showPlaceNames,
                    onShowPlaceNamesChange = { enabled ->
                        showPlaceNames = enabled
                        settingsStore.showPlaceNames = enabled
                    },
                    poiCategories = poiCategories,
                    onPoiCategoryChange = { key, enabled ->
                        val next = if (enabled) poiCategories + key else poiCategories - key
                        poiCategories = next
                        settingsStore.poiCategories = next
                    },
                    locationMarker = locationMarker,
                    onLocationMarkerChange = { mode ->
                        locationMarker = AppSettings.normalizeMarker(mode)
                        settingsStore.locationMarker = locationMarker
                    },
                    showPois = showPois,
                    onShowPoisChange = { enabled ->
                        showPois = enabled
                        settingsStore.showPois = enabled
                    },
                    showHouseNumbers = showHouseNumbers,
                    onShowHouseNumbersChange = { enabled ->
                        showHouseNumbers = enabled
                        settingsStore.showHouseNumbers = enabled
                    },
                    showRadarsOnMap = showRadarsOnMap,
                    onShowRadarsOnMapChange = { enabled ->
                        showRadarsOnMap = enabled
                        settingsStore.showRadarsOnMap = enabled
                    },
                    showSpeedLimitsOnMap = showSpeedLimitsOnMap,
                    onShowSpeedLimitsOnMapChange = { enabled ->
                        showSpeedLimitsOnMap = enabled
                        settingsStore.showSpeedLimitsOnMap = enabled
                    },
                    showTrafficSignals = showTrafficSignals,
                    onShowTrafficSignalsChange = { enabled ->
                        showTrafficSignals = enabled
                        settingsStore.showTrafficSignals = enabled
                    },
                    showRoadEvents = showRoadEvents,
                    onShowRoadEventsChange = { enabled ->
                        showRoadEvents = enabled
                        settingsStore.showRoadEvents = enabled
                    },
                    showTachometer = showTachometer,
                    onShowTachometerChange = { enabled ->
                        showTachometer = enabled
                        settingsStore.showTachometer = enabled
                    },
                    overspeedAlert = overspeedAlert,
                    onOverspeedAlertChange = { enabled ->
                        overspeedAlert = enabled
                        settingsStore.overspeedAlert = enabled
                    },
                    overspeedMargin = overspeedMargin,
                    onOverspeedMarginChange = { mode ->
                        overspeedMargin = AppSettings.normalizeOverspeedMargin(mode)
                        settingsStore.overspeedMargin = overspeedMargin
                    },
                    overspeedVoice = overspeedVoice,
                    onOverspeedVoiceChange = { enabled ->
                        overspeedVoice = enabled
                        settingsStore.overspeedVoice = enabled
                    },
                    radarWarnings = radarWarnings,
                    onRadarWarningsChange = { enabled ->
                        radarWarnings = enabled
                        settingsStore.radarWarnings = enabled
                    },
                    routeBarEnabled = routeBarEnabled,
                    onRouteBarEnabledChange = { enabled ->
                        routeBarEnabled = enabled
                        settingsStore.routeBarEnabled = enabled
                    },
                    laneWarnings = laneWarnings,
                    onLaneWarningsChange = { enabled ->
                        laneWarnings = enabled
                        settingsStore.laneWarnings = enabled
                    },
                    autoReroute = autoReroute,
                    onAutoRerouteChange = { enabled ->
                        autoReroute = enabled
                        settingsStore.autoReroute = enabled
                    },
                    keepScreenOn = keepScreenOn,
                    onKeepScreenOnChange = { enabled ->
                        keepScreenOn = enabled
                        settingsStore.keepScreenOn = enabled
                    },
                    avoidTolls = avoidTolls,
                    onAvoidTollsChange = { enabled ->
                        avoidTolls = enabled
                        settingsStore.avoidTolls = enabled
                    },
                    avoidHighways = avoidHighways,
                    onAvoidHighwaysChange = { enabled ->
                        avoidHighways = enabled
                        settingsStore.avoidHighways = enabled
                    },
                    avoidFerries = avoidFerries,
                    onAvoidFerriesChange = { enabled ->
                        avoidFerries = enabled
                        settingsStore.avoidFerries = enabled
                    },
                    avoidUnpaved = avoidUnpaved,
                    onAvoidUnpavedChange = { enabled ->
                        avoidUnpaved = enabled
                        settingsStore.avoidUnpaved = enabled
                    },
                    avoidTunnels = avoidTunnels,
                    onAvoidTunnelsChange = { enabled ->
                        avoidTunnels = enabled
                        settingsStore.avoidTunnels = enabled
                    },
                    vehicleProfile = vehicleProfile,
                    onVehicleProfileChange = selectVehicleProfile,
                    routeType = routeType,
                    onRouteTypeChange = { mode ->
                        routeType = AppSettings.normalizeRouteType(mode)
                        settingsStore.routeType = routeType
                    },
                    autozoomEnabled = autozoomEnabled,
                    onAutozoomEnabledChange = { enabled ->
                        autozoomEnabled = enabled
                        settingsStore.autozoomEnabled = enabled
                    },
                    liveAlternativesEnabled = liveAlternativesEnabled,
                    onLiveAlternativesEnabledChange = { enabled ->
                        liveAlternativesEnabled = enabled
                        settingsStore.liveAlternativesEnabled = enabled
                    },
                    showPlacesOnRoute = showPlacesOnRoute,
                    onShowPlacesOnRouteChange = { enabled ->
                        showPlacesOnRoute = enabled
                        settingsStore.showPlacesOnRoute = enabled
                    },
                    signColorByCountry = signColorByCountry,
                    onSignColorByCountryChange = { enabled ->
                        signColorByCountry = enabled
                        settingsStore.signColorByCountry = enabled
                    },
                    offline = !isOnline,
                    unitsMode = unitsMode,
                    onUnitsModeChange = { mode ->
                        unitsMode = AppSettings.normalizeUnits(mode)
                        settingsStore.unitsMode = unitsMode
                    },
                    timeFormat24h = timeFormat24h,
                    onTimeFormat24hChange = { enabled ->
                        timeFormat24h = enabled
                        settingsStore.timeFormat24h = enabled
                    },
                    onLanguageSelect = { selected -> onLanguageChange(selected) },
                    onOpenOfflineMaps = {
                        settingsOpen = false
                        openOfflinePanel()
                    },
                    onClose = { settingsOpen = false },
                )
            }
        } else if (previewActive) {
            val currentRoute = route
            val currentError = routeError
            val currentStop = transitStopState
            val selectedTransit = transitItineraries.getOrNull(selectedTransitIndex)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    currentStop != null -> TransitStopCard(
                        state = currentStop,
                        use24h = timeFormat24h,
                        onClose = {
                            transitStopRequestId += 1
                            transitStopState = null
                        },
                        onRetry = {
                            openTransitStop(
                                currentStop.stopId,
                                currentStop.name,
                                currentStop.latitude,
                                currentStop.longitude,
                            )
                        },
                    )
                    routeLoading -> RouteLoadingCard(
                        destinationName = destinationName,
                        onCancel = { cancelRoute() },
                    )
                    currentError != null -> RouteErrorCard(
                        destinationName = destinationName,
                        message = currentError,
                        onRetry = { retryRoute() },
                        onCancel = { cancelRoute() },
                    )
                    currentRoute != null -> RouteSummaryCard(
                        destinationName = destinationName,
                        route = currentRoute,
                        onStart = { startNavigation() },
                        onSimulate = { startNavigation(simulated = true) },
                        onCancel = { cancelRoute() },
                        country = if (activeProfile == VehicleProfile.TRANSIT) null else countryRules,
                        metric = useMetric,
                        use24h = timeFormat24h,
                        limitsState = if (motorizedVehicle) osmLimitsState else null,
                        variants = routeVariants,
                        selectedVariantIndex = selectedVariantIndex,
                        onSelectVariant = { index -> selectVariant(index) },
                        profile = vehicleProfile,
                        onProfileChange = selectVehicleProfile,
                        modeEstimates = modeEstimates,
                        transitItineraries = transitItineraries,
                        selectedTransitIndex = selectedTransitIndex,
                        onSelectTransit = { index -> selectTransitItinerary(index) },
                        onSelectTransitStop = { stop ->
                            openTransitStop(stop.stopId, stop.name, stop.latitude, stop.longitude)
                        },
                        arrivalEpochMillis = selectedTransit?.endEpochMillis,
                        elevationProfile = elevationProfile,
                        elevationLoading = elevationLoading,
                        places = placesOnRoute,
                        placesLoading = placesLoading,
                        onExportGpx = {
                            pendingGpxExport = GpxCodec.exportGpx(currentRoute, destinationName)
                            gpxExportLauncher.launch(suggestedGpxFileName(destinationName))
                        },
                    )
                }
            }
        } else if (!pipActive) {
            MapControlsOverlay(
                isNavigating = isNavigating,
                dashcamRecording = dashcamRecording,
                cruiseActive = cruiseActive,
                showCompass = showCompass,
                mapBearing = mapBearing,
                cardinalLabels = cardinalLabels,
                is3D = is3D,
                showZoomButtons = showZoomButtons,
                vehicleProfile = vehicleProfile,
                searchOpen = searchOpen,
                mapReady = mapReady,
                mapError = mapError,
                onResetNorth = resetNorth,
                onFinishNavigation = { finishNavigation() },
                onEnterHud = { hudMode = true },
                onEnterPip = onEnterPip,
                onRecenter = recenter,
                onZoomIn = {
                    webView?.evaluateJavascript(
                        "window.NvGps && window.NvGps.zoomIn();",
                        null,
                    )
                },
                onZoomOut = {
                    webView?.evaluateJavascript(
                        "window.NvGps && window.NvGps.zoomOut();",
                        null,
                    )
                },
                onToggle3D = toggle3D,
                onOpenSearch = openSearch,
                onFavorites = showFavorites,
                onSettings = showSettings,
                onCruise = { startCruise() },
                onWeather = showWeather,
                onProfileSelected = selectVehicleProfile,
            )
        }

        if (!mapReady && mapError == null) {
            LoadingOverlay()
        }

        mapError?.let {
            ErrorOverlay(onRetry = retry)
        }

        MapTachometerHost(
            visible = showTachometer && mapReady && mapError == null && !hudMode && !pipActive &&
                !searchOpen && !panelOverlayActive && !zoneSelecting && !placePickerOpen && !previewActive,
            isNavigating = isNavigating,
            speedKmh = ((userLocation?.speed ?: 0f).coerceAtLeast(0f)) * 3.6f,
            speedLimitKmh = if (isNavigating) {
                guidance?.speedLimitKmh
            } else if (cruiseActive) {
                cruiseGuidance?.speedLimitKmh
            } else {
                guidance?.speedLimitKmh
            },
            metric = useMetric,
            overspeedAlert = overspeedAlert,
            overspeedMargin = overspeedMargin,
            modifier = if (isNavigating) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 62.dp)
            } else {
                Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = 16.dp)
            },
        )

        if (hudMode && isNavigating) {
            HudOverlay(
                speedKmh = ((userLocation?.speed ?: 0f).coerceAtLeast(0f)) * 3.6f,
                speedLimitKmh = guidance?.speedLimitKmh,
                metric = useMetric,
                guidance = guidance,
                destinationName = destinationName,
                stats = tripStats,
                use24h = timeFormat24h,
                limitsState = if (motorizedVehicle) osmLimitsState else null,
                onExit = { hudMode = false },
            )
        }

        val reportTarget = speedLimitReport
        if (reportTarget != null) {
            AlertDialog(
                onDismissRequest = { if (!speedLimitReportSending) speedLimitReport = null },
                title = { Text(stringResource(R.string.report_limit_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.report_limit_body))
                        OutlinedTextField(
                            value = speedLimitReportText,
                            onValueChange = { speedLimitReportText = it },
                            enabled = !speedLimitReportSending,
                            maxLines = 4,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !speedLimitReportSending && speedLimitReportText.isNotBlank(),
                        onClick = {
                            val target = speedLimitReport ?: return@TextButton
                            val note = speedLimitReportText
                            speedLimitReportSending = true
                            scope.launch {
                                val sent = withContext(Dispatchers.IO) {
                                    OsmNotesApi.report(target.latitude, target.longitude, note)
                                }
                                speedLimitReportSending = false
                                speedLimitReport = null
                                Toast.makeText(
                                    context,
                                    if (sent) R.string.report_limit_sent else R.string.report_limit_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    ) {
                        Text(stringResource(R.string.report_limit_send))
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !speedLimitReportSending,
                        onClick = { speedLimitReport = null },
                    ) {
                        Text(stringResource(R.string.report_limit_cancel))
                    }
                },
            )
        }
    }
    }
}

private fun offlineRouteRequest(
    store: OfflineStore,
    zones: List<OfflineZone>,
    options: RouteOptions,
    fromLatitude: Double,
    fromLongitude: Double,
    target: PlaceResult,
    preferred: RouteVariantKind?,
    noRouteMessage: String,
): () -> RouteResponse? = {
    OfflineRouting.routeResponse(
        fromLatitude = fromLatitude,
        fromLongitude = fromLongitude,
        toLatitude = target.latitude,
        toLongitude = target.longitude,
        options = options,
        store = store,
        zones = zones,
        preferred = preferred,
    ) ?: throw java.io.IOException(noRouteMessage)
}

@Composable
private fun BoxScope.MapRouteBarHost(
    route: RouteResult,
    guidance: NavigationGuidance,
    radarWarnings: Boolean,
    motorizedVehicle: Boolean,
    countryRules: CountryRules?,
    metric: Boolean,
) {
    val navRadarMode = when {
        !radarWarnings || !motorizedVehicle -> RadarAlertMode.OFF
        else -> countryRules?.radarAlertMode ?: RadarAlertMode.FULL
    }
    val routeBarEvents = buildRouteBarEvents(
        route = route,
        progressMeters = route.distanceMeters - guidance.remainingDistanceMeters,
        radarMode = navRadarMode,
    )
    if (routeBarEvents.isNotEmpty()) {
        RouteBar(
            events = routeBarEvents,
            metric = metric,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .navigationBarsPadding()
                .padding(end = 96.dp),
        )
    }
}

@Composable
private fun BoxScope.MapZoneSelectionHost(
    mapCenter: LatLng?,
    userLocation: UserLocation?,
    radiusKm: Double,
    freeSpaceBytes: Long,
    onRadiusSelected: (Double) -> Unit,
    onCancel: () -> Unit,
    onDownload: () -> Unit,
) {
    val plan = remember(radiusKm, userLocation?.latitude, userLocation?.longitude) {
        OfflinePlanner.plan(
            centerLat = mapCenter?.latitude ?: userLocation?.latitude ?: 0.0,
            centerLon = mapCenter?.longitude ?: userLocation?.longitude ?: 0.0,
            radiusKm = radiusKm,
        )
    }
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ZoneSelectionCard(
            radiusKm = radiusKm,
            plan = plan,
            freeSpaceBytes = freeSpaceBytes,
            onRadiusSelected = onRadiusSelected,
            onCancel = onCancel,
            onDownload = onDownload,
        )
    }
}

@Composable
private fun MapTachometerHost(
    visible: Boolean,
    isNavigating: Boolean,
    speedKmh: Float,
    speedLimitKmh: Int?,
    metric: Boolean,
    overspeedAlert: Boolean,
    overspeedMargin: String,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val marginPercent = AppSettings.overspeedMarginPercent(overspeedMargin)
    if (isNavigating) {
        NavigationSpeedCapsule(
            speedKmh = speedKmh,
            speedLimitKmh = speedLimitKmh,
            metric = metric,
            overspeedAlert = overspeedAlert,
            overspeedMarginPercent = marginPercent,
            modifier = modifier,
        )
    } else {
        TachometerOverlay(
            speedKmh = speedKmh,
            speedLimitKmh = speedLimitKmh,
            metric = metric,
            overspeedAlert = overspeedAlert,
            overspeedMarginPercent = marginPercent,
            modifier = modifier,
        )
    }
}

private data class SpeedLimitReport(
    val latitude: Double,
    val longitude: Double,
    val limitKmh: Int,
)

private fun suggestedGpxFileName(destinationName: String): String {
    val base = destinationName
        .trim()
        .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
        .trim('_')
        .take(40)
        .ifEmpty { "noriq_ruta" }
    return "$base.gpx"
}

@Composable
private fun BrandCard(is3D: Boolean, offline: Boolean = false) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShadowedIcon(
            painter = painterResource(R.drawable.ic_navigation),
            contentDescription = stringResource(R.string.brand_icon_description),
            tint = BrandAccent,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                color = TextPrimary,
                style = TextStyle(
                    shadow = OverlayTextShadow,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                ),
            )
            Text(
                text = stringResource(
                    when {
                        offline -> R.string.tagline_offline
                        is3D -> R.string.tagline_3d
                        else -> R.string.tagline_2d
                    },
                ),
                color = TextSecondary,
                style = TextStyle(
                    shadow = OverlayTextShadow,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                ),
            )
        }
    }
}

@Composable
private fun LocationPermissionCard(
    openSettings: Boolean,
    onRequest: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(0.dp),
        color = RetroCream.copy(alpha = 0.97f),
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(0.dp))
                    .background(SoftBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_location_pin),
                    contentDescription = null,
                    tint = BrandBlue,
                    modifier = Modifier.size(23.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.location_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.location_card_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onRequest,
                shape = RoundedCornerShape(0.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(40.dp)
                    .pressSink(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SoftBlue,
                    contentColor = BrandBlue,
                ),
            ) {
                Text(
                    text = stringResource(
                        if (openSettings) R.string.open_location_settings else R.string.allow_location,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = BrandBlue,
    iconRotation: Float = 0f,
) {
    Box(
        modifier = modifier
            .size(size)
            .pressSink()
            .plainClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ShadowedIcon(
            painter = icon,
            contentDescription = contentDescription,
            tint = tint,
            rotationZ = iconRotation,
            modifier = Modifier.size(if (size > 50.dp) 28.dp else 25.dp),
        )
    }
}

@Composable
private fun OverlayControlButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    rotation: Float = 0f,
    tint: Color = BrandBlue,
) {
    Box(
        modifier = modifier
            .size(size)
            .pressSink()
            .plainClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ShadowedIcon(
            painter = icon,
            contentDescription = contentDescription,
            tint = tint,
            rotationZ = rotation,
            modifier = Modifier.size(if (size > 54.dp) 30.dp else 28.dp),
        )
    }
}

@Composable
private fun ModeButton(
    is3D: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(46.dp)
            .pressSink()
            .plainClickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShadowedIcon(
            painter = painterResource(if (is3D) R.drawable.ic_terrain else R.drawable.ic_map),
            contentDescription = stringResource(
                if (is3D) R.string.cd_toggle_3d else R.string.cd_toggle_2d,
            ),
            tint = if (is3D) RetroPlum else RetroSky,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = stringResource(if (is3D) R.string.mode_3d else R.string.mode_2d),
            color = TextPrimary,
            style = TextStyle(
                shadow = OverlayTextShadow,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            ),
        )
    }
}

@Composable
private fun LoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RetroMapBackground.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = RetroCream,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = BrandBlue,
                    strokeWidth = 3.dp,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.loading_map),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun ErrorOverlay(onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RetroMapBackground.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = RetroCream,
            shadowElevation = 14.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(0.dp))
                        .background(SoftBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = null,
                        tint = BrandBlue,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.map_error_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.map_error_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier.pressSink(),
                    shape = RoundedCornerShape(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandBlue,
                        contentColor = RetroOnAccent,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.MapControlsOverlay(
    isNavigating: Boolean,
    dashcamRecording: Boolean,
    cruiseActive: Boolean,
    showCompass: Boolean,
    mapBearing: Float,
    cardinalLabels: List<String>,
    is3D: Boolean,
    showZoomButtons: Boolean,
    vehicleProfile: String,
    searchOpen: Boolean,
    mapReady: Boolean,
    mapError: String?,
    onResetNorth: () -> Unit,
    onFinishNavigation: () -> Unit,
    onEnterHud: () -> Unit,
    onEnterPip: (() -> Unit)? = null,
    onRecenter: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToggle3D: () -> Unit,
    onOpenSearch: () -> Unit,
    onFavorites: () -> Unit,
    onSettings: () -> Unit,
    onCruise: () -> Unit,
    onWeather: () -> Unit,
    onProfileSelected: (String) -> Unit,
) {
    if (isNavigating) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dashcamRecording) {
                Text(
                    text = stringResource(R.string.dashcam_rec),
                    color = RetroCoral,
                    style = TextStyle(
                        shadow = OverlayTextShadow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    ),
                )
            }
            if (showCompass) {
                CompassRose(
                    rotationDegrees = mapBearing,
                    onClick = onResetNorth,
                    description = stringResource(R.string.cd_compass),
                    size = 42.dp,
                    labels = cardinalLabels,
                    is3D = is3D,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavigationRoundButton(
                    onClick = onFinishNavigation,
                    description = stringResource(R.string.nav_finish),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = null,
                        tint = RetroCoral,
                        modifier = Modifier.size(21.dp),
                    )
                }
                NavigationRoundButton(
                    onClick = onEnterHud,
                    description = stringResource(R.string.nav_hud),
                ) {
                    Text(
                        text = stringResource(R.string.nav_hud),
                        color = RetroInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                    )
                }
                if (onEnterPip != null) {
                    NavigationRoundButton(
                        onClick = onEnterPip,
                        description = stringResource(R.string.cd_nav_pip),
                    ) {
                        Text(
                            text = stringResource(R.string.nav_pip),
                            color = RetroInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                        )
                    }
                }
                NavigationRoundButton(
                    onClick = onRecenter,
                    description = stringResource(R.string.cd_recenter),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_my_location),
                        contentDescription = null,
                        tint = RetroTeal,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    } else if (cruiseActive) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 10.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showCompass) {
                CompassRose(
                    rotationDegrees = mapBearing,
                    onClick = onResetNorth,
                    description = stringResource(R.string.cd_compass),
                    size = 56.dp,
                    labels = cardinalLabels,
                    is3D = is3D,
                )
            }
            OverlayControlButton(
                icon = painterResource(R.drawable.ic_my_location),
                contentDescription = stringResource(R.string.cd_recenter),
                onClick = onRecenter,
                size = 56.dp,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OverlayTextButton(
                label = stringResource(R.string.cruise_start),
                onClick = onCruise,
            )
            if (showZoomButtons) {
                MapControlButton(
                    icon = painterResource(R.drawable.ic_zoom_in),
                    contentDescription = stringResource(R.string.cd_zoom_in),
                    onClick = onZoomIn,
                    size = 48.dp,
                    tint = RetroTeal,
                )
                MapControlButton(
                    icon = painterResource(R.drawable.ic_zoom_out),
                    contentDescription = stringResource(R.string.cd_zoom_out),
                    onClick = onZoomOut,
                    size = 48.dp,
                    tint = RetroCoral,
                )
            }
            ModeButton(is3D = is3D, onClick = onToggle3D)
            MapControlButton(
                icon = painterResource(R.drawable.ic_my_location),
                contentDescription = stringResource(R.string.cd_recenter),
                onClick = onRecenter,
                size = 56.dp,
                tint = RetroSky,
            )
        }
        if (!searchOpen && mapReady && mapError == null) {
            BottomArcCarousel(
                activeProfile = vehicleProfile,
                onSearch = onOpenSearch,
                onFavorites = onFavorites,
                onSettings = onSettings,
                onCruise = onCruise,
                onWeather = onWeather,
                onProfileSelected = onProfileSelected,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun RequestLocationOnLaunch(
    hasPermission: Boolean,
    permissionRequested: Boolean,
    settingsStore: AppSettings,
    permissionLauncher: ActivityResultLauncher<Array<String>>,
) {
    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionRequested) {
            settingsStore.locationPermissionRequested = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
}

@Composable
private fun SaveLastKnownLocation(
    userLocation: UserLocation?,
    navigationSimulation: Boolean,
    settingsStore: AppSettings,
) {
    LaunchedEffect(userLocation) {
        if (navigationSimulation) return@LaunchedEffect
        val location = userLocation ?: return@LaunchedEffect
        val lastLat = settingsStore.lastLocationLatitude
        val lastLon = settingsStore.lastLocationLongitude
        val moved = if (lastLat.isFinite() && lastLon.isFinite()) {
            haversineMeters(LatLng(lastLat, lastLon), LatLng(location.latitude, location.longitude))
        } else {
            Double.MAX_VALUE
        }
        if (moved > 50.0) {
            settingsStore.lastLocationLatitude = location.latitude
            settingsStore.lastLocationLongitude = location.longitude
        }
    }
}

@Composable
private fun BoxScope.WeatherPanelHost(
    latitude: Double?,
    longitude: Double?,
    metric: Boolean,
    online: Boolean,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeatherPanel(
            latitude = latitude,
            longitude = longitude,
            metric = metric,
            online = online,
            onClose = onClose,
        )
    }
}

// Lint no resuelve los métodos @JavascriptInterface de MapJsHost y avisa por error.
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
private fun MapWebView(
    modifier: Modifier,
    offlineStore: OfflineStore,
    offlineMode: Boolean,
    initialTopo: Boolean,
    initialTheme: String,
    initialProfile: String,
    initialCenter: LatLng?,
    onWebViewCreated: (WebView) -> Unit,
    onMapReady: () -> Unit,
    onMapError: (String) -> Unit,
    onFollowChanged: (Boolean) -> Unit,
    onMapCenterChanged: (Double, Double) -> Unit,
    onMapBearing: (Float) -> Unit,
    onTransitStopSelected: (String, String, Double, Double) -> Unit,
) {
    val context = LocalContext.current
    val assetLoader = remember(offlineStore) {
        WebViewAssetLoader.Builder()
            .addPathHandler(
                "/assets/",
                WebViewAssetLoader.AssetsPathHandler(context.applicationContext),
            )
            .addPathHandler("/offline/", OfflinePathHandler(offlineStore))
            .build()
    }
    val onWebViewCreatedState = rememberUpdatedState(onWebViewCreated)
    val onMapReadyState = rememberUpdatedState(onMapReady)
    val onMapErrorState = rememberUpdatedState(onMapError)
    val onFollowChangedState = rememberUpdatedState(onFollowChanged)
    val onMapCenterChangedState = rememberUpdatedState(onMapCenterChanged)
    val onMapBearingState = rememberUpdatedState(onMapBearing)
    val onTransitStopSelectedState = rememberUpdatedState(onTransitStopSelected)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val jsHost = remember {
        MapJsHost(
            mainHandler = mainHandler,
            onReady = { onMapReadyState.value() },
            onError = { message -> onMapErrorState.value(message) },
            followChanged = { following -> onFollowChangedState.value(following) },
            bearingChanged = { bearing -> onMapBearingState.value(bearing) },
            centerChanged = { latitude, longitude ->
                onMapCenterChangedState.value(latitude, longitude)
            },
            transitStopSelected = { stopId, name, latitude, longitude ->
                onTransitStopSelectedState.value(stopId, name, latitude, longitude)
            },
        )
    }

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            WebView(viewContext).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(android.graphics.Color.rgb(228, 228, 227))
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                settings.setSupportZoom(false)
                settings.mediaPlaybackRequiresUserGesture = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                if ((viewContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                    WebView.setWebContentsDebuggingEnabled(true)
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        return assetLoader.shouldInterceptRequest(request.url)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        val uri = request.url
                        if (uri.host == MAP_HOST) return false
                        return runCatching {
                            viewContext.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            true
                        }.getOrDefault(true)
                    }

                    override fun onRenderProcessGone(
                        view: WebView,
                        detail: RenderProcessGoneDetail,
                    ): Boolean {
                        onMapErrorState.value("El proceso del mapa se detuvo.")
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                        Log.d(
                            "NvGpsWeb",
                            "${consoleMessage.message()} " +
                                "(${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})",
                        )
                        return true
                    }
                }
                addJavascriptInterface(jsHost, "AndroidHost")
                post { onWebViewCreatedState.value(this) }
                val query = buildList {
                    if (offlineMode) add("offline=1")
                    if (initialTopo && !offlineMode) add("topo=1")
                    add("theme=$initialTheme")
                    add("profile=$initialProfile")
                    initialCenter?.let { center ->
                        add("lat=${center.latitude}")
                        add("lon=${center.longitude}")
                    }
                }.joinToString("&")
                // El estilo, el tema y el perfil van en la URL para que el mapa
                // se dibuje ya con su aspecto final y no cambie de color al cargar.
                loadUrl("$MAP_URL?$query")
            }
        },
        onRelease = { view ->
            view.removeJavascriptInterface("AndroidHost")
            view.stopLoading()
            view.destroy()
        },
    )
}

private class MapJsHost(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onError: (String) -> Unit,
    private val followChanged: (Boolean) -> Unit,
    private val centerChanged: (Double, Double) -> Unit,
    private val bearingChanged: (Float) -> Unit,
    private val transitStopSelected: (String, String, Double, Double) -> Unit,
) {
    @JavascriptInterface
    fun onMapReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onMapError(message: String?) {
        val safeMessage = message ?: "Error desconocido"
        mainHandler.post { onError(safeMessage) }
    }

    @JavascriptInterface
    fun onFollowChanged(following: Boolean) {
        mainHandler.post { followChanged(following) }
    }

    @JavascriptInterface
    fun onMapBearing(bearing: Double) {
        if (!bearing.isFinite()) return
        val normalized = (((bearing % 360.0) + 360.0) % 360.0).toFloat()
        mainHandler.post { bearingChanged(normalized) }
    }

    @JavascriptInterface
    fun onMapCenterChanged(latitude: Double, longitude: Double) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        mainHandler.post { centerChanged(latitude, longitude) }
    }

    @JavascriptInterface
    fun onTransitStopSelected(
        stopId: String?,
        name: String?,
        latitude: Double,
        longitude: Double,
    ) {
        if (!latitude.isFinite() || !longitude.isFinite()) return
        mainHandler.post {
            transitStopSelected(stopId.orEmpty(), name.orEmpty(), latitude, longitude)
        }
    }
}

private data class NetworkState(
    val online: Boolean,
    val onWifi: Boolean,
)

@Composable
private fun rememberNetworkState(): NetworkState {
    val context = LocalContext.current
    val state = remember { mutableStateOf(readNetworkState(context)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (manager == null) {
            onDispose { }
        } else {
            val mainHandler = Handler(Looper.getMainLooper())
            val refresh = { state.value = readNetworkState(context) }
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    refresh()
                }

                override fun onLost(network: Network) {
                    refresh()
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) {
                    refresh()
                }

                override fun onUnavailable() {
                    refresh()
                }
            }
            val registered = runCatching {
                // Sigue los cambios de la red predeterminada (WiFi, datos móviles, sin red).
                manager.registerDefaultNetworkCallback(callback, mainHandler)
            }.isSuccess
            refresh()
            onDispose {
                if (registered) {
                    try {
                        manager.unregisterNetworkCallback(callback)
                    } catch (_: Exception) {
                        // El callback ya no estaba registrado.
                    }
                }
            }
        }
    }
    return state.value
}

private fun readNetworkState(context: Context): NetworkState = NetworkState(
    online = isNetworkOnline(context),
    onWifi = isOnWifiNetwork(context),
)

private fun isNetworkOnline(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun fetchCruiseOsmData(latitude: Double, longitude: Double): OsmRoadResponse? =
    runCatching { OsmRoadRepository.loadMapAround(latitude, longitude, 0.025) }.getOrNull()

private fun fetchMapOsmData(latitude: Double, longitude: Double): OsmRoadResponse? =
    runCatching { OsmRoadRepository.loadMapAround(latitude, longitude, 0.015) }.getOrNull()

private fun buildRouteJson(route: RouteResult, destination: PlaceResult, metric: Boolean): String {
    val points = JSONArray()
    sampleRoutePoints(route.geometry, MAX_ROUTE_POINTS).forEach { point ->
        points.put(JSONArray().put(point.longitude).put(point.latitude))
    }
    val cameras = camerasJson(route.speedCameras)
    val signals = signalsJson(route.trafficSignals)
    return JSONObject()
        .put("points", points)
        .put("cameras", cameras)
        .put("speedLimits", buildSpeedLimitMarkers(route, metric))
        .put("signals", signals)
        .put("turns", buildTurnMarkers(route))
        .put(
            "destination",
            JSONObject()
                .put("lat", destination.latitude)
                .put("lon", destination.longitude)
                .put("label", destination.name),
        )
        .toString()
}

private fun buildTransitStopsJson(itinerary: TransitItinerary): String {
    val stops = JSONArray()
    val seen = HashSet<String>()
    fun addStop(stop: TransitStopRef?) {
        val stopId = stop?.stopId ?: return
        if (!seen.add(stopId)) return
        if (!stop.latitude.isFinite() || !stop.longitude.isFinite()) return
        stops.put(
            JSONObject()
                .put("id", stopId)
                .put("name", stop.name)
                .put("lat", stop.latitude)
                .put("lon", stop.longitude),
        )
    }
    for (leg in itinerary.legs) {
        if (!leg.isTransit) continue
        addStop(leg.from)
        leg.intermediateStops.forEach { addStop(it.stop) }
        addStop(leg.to)
    }
    return stops.toString()
}

private fun camerasJson(cameras: List<SpeedCamera>): JSONArray {
    val result = JSONArray()
    cameras.take(200).forEach { camera ->
        val item = JSONObject()
            .put("lat", camera.latitude)
            .put("lon", camera.longitude)
        camera.speedLimitKmh?.let { limit -> item.put("limit", limit) }
        camera.name?.let { name -> item.put("name", name) }
        camera.type?.let { type -> item.put("type", type.key) }
        result.put(item)
    }
    return result
}

private fun signalsJson(signals: List<TrafficSignal>): JSONArray {
    val result = JSONArray()
    signals.take(400).forEach { signal ->
        result.put(
            JSONObject()
                .put("lat", signal.latitude)
                .put("lon", signal.longitude),
        )
    }
    return result
}

private fun OsmRoadResponse.hasMapFeatures(): Boolean =
    ways.isNotEmpty() || cameras.isNotEmpty() || signals.isNotEmpty() ||
        crossings.isNotEmpty() || trafficSigns.isNotEmpty()

@Composable
private fun MapLayerSyncEffects(
    mapReady: Boolean,
    mapError: String?,
    webView: WebView?,
    mapTheme: String,
    mapOrientation: String,
    locationMarker: String,
    vehicleProfile: String,
    isNavigating: Boolean,
    showPois: Boolean,
    poiCategories: Set<String>,
    showHouseNumbers: Boolean,
    showRadarsOnMap: Boolean,
    countryRules: CountryRules?,
    showSpeedLimitsOnMap: Boolean,
    showTrafficSignals: Boolean,
) {
    LaunchedEffect(mapTheme, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setTheme('${AppSettings.normalizeTheme(mapTheme)}');",
                null,
            )
        }
    }

    LaunchedEffect(mapOrientation, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setMapOrientation('${AppSettings.normalizeOrientation(mapOrientation)}');",
                null,
            )
        }
    }

    LaunchedEffect(locationMarker, vehicleProfile, isNavigating, mapReady, webView) {
        if (mapReady && mapError == null) {
            val markerStyle = AppSettings.resolveMapMarkerStyle(locationMarker, vehicleProfile, isNavigating)
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setLocationMarker('$markerStyle');",
                null,
            )
        }
    }

    LaunchedEffect(showPois, poiCategories, mapReady, webView) {
        if (mapReady && mapError == null) {
            val categories = poiCategories.joinToString(",")
            webView?.evaluateJavascript(
                "window.NvGps && (window.NvGps.setPois($showPois), window.NvGps.setPoiCategories('$categories'));",
                null,
            )
        }
    }

    LaunchedEffect(showHouseNumbers, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setHouseNumbers($showHouseNumbers);",
                null,
            )
        }
    }

    LaunchedEffect(showRadarsOnMap, countryRules, mapReady, webView) {
        if (mapReady && mapError == null) {
            val visible = showRadarsOnMap &&
                (countryRules?.radarAlertMode ?: RadarAlertMode.FULL) == RadarAlertMode.FULL
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setRadarMarkersVisible($visible);",
                null,
            )
        }
    }

    LaunchedEffect(showSpeedLimitsOnMap, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setSpeedLimitMarkersVisible($showSpeedLimitsOnMap);",
                null,
            )
        }
    }

    LaunchedEffect(showTrafficSignals, mapReady, webView) {
        if (mapReady && mapError == null) {
            webView?.evaluateJavascript(
                "window.NvGps && window.NvGps.setTrafficSignalsVisible($showTrafficSignals);",
                null,
            )
        }
    }
}

@Composable
private fun RoadEventsEffects(
    mapReady: Boolean,
    mapError: String?,
    webView: WebView?,
    mapFeatureLatCell: Int,
    mapFeatureLonCell: Int,
    isOnline: Boolean,
    useOfflineMap: Boolean,
    hasMapAnchor: Boolean,
    showRoadEvents: Boolean,
) {
    val worksLabel = stringResource(R.string.road_event_works)
    val closureLabel = stringResource(R.string.road_event_closure)
    val openingLabel = stringResource(R.string.road_event_opening)
    var roadEvents by remember { mutableStateOf<List<OsmRoadEvent>>(emptyList()) }

    LaunchedEffect(
        mapReady,
        mapFeatureLatCell,
        mapFeatureLonCell,
        isOnline,
        useOfflineMap,
        hasMapAnchor,
        showRoadEvents,
    ) {
        if (!mapReady) return@LaunchedEffect
        if (!showRoadEvents) {
            roadEvents = emptyList()
            return@LaunchedEffect
        }
        if (!isOnline || useOfflineMap || !hasMapAnchor) return@LaunchedEffect
        val center = LatLng(mapFeatureLatCell / 100.0, mapFeatureLonCell / 100.0)
        delay(500L)
        roadEvents = withContext(Dispatchers.IO) {
            runCatching {
                OsmRoadEvents.loadAround(center.latitude, center.longitude, 0.015)
            }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(
        roadEvents,
        showRoadEvents,
        worksLabel,
        closureLabel,
        openingLabel,
        mapReady,
        webView,
    ) {
        if (!mapReady || mapError != null) return@LaunchedEffect
        webView?.evaluateJavascript(
            "window.NvGps && window.NvGps.setRoadEventsVisible($showRoadEvents);",
            null,
        )
        val json = buildRoadEventsJson(roadEvents, worksLabel, closureLabel, openingLabel)
        webView?.evaluateJavascript(
            "window.NvGps && window.NvGps.setRoadEvents($json);",
            null,
        )
    }
}

private fun buildRoadEventsJson(
    events: List<OsmRoadEvent>,
    worksLabel: String,
    closureLabel: String,
    openingLabel: String,
): String {
    val result = JSONArray()
    for (event in events) {
        val detail = ArrayList<String>()
        event.openingDate?.takeIf { it.isNotBlank() }?.let { date ->
            detail.add(String.format(Locale.US, openingLabel, date))
        }
        event.note?.takeIf { it.isNotBlank() }?.let { note -> detail.add(note) }
        result.put(
            JSONObject()
                .put("id", event.id)
                .put("kind", event.kind)
                .put("lat", event.latitude)
                .put("lon", event.longitude)
                .put("label", if (event.kind == "closure") closureLabel else worksLabel)
                .put("name", event.name.orEmpty())
                .put("detail", detail.joinToString(" · ")),
        )
    }
    return result.toString()
}

private fun buildTrafficSignsJson(signs: List<TrafficSign>): JSONArray {
    val result = JSONArray()
    signs.take(200).forEach { sign ->
        result.put(
            JSONObject()
                .put("id", sign.id)
                .put("lat", sign.latitude)
                .put("lon", sign.longitude)
                .put("kind", sign.kind.key),
        )
    }
    return result
}

private fun buildMapExtrasJson(
    response: OsmRoadResponse,
    metric: Boolean,
    profile: VehicleProfile,
): JSONObject {
    val showsCrossings = profile == VehicleProfile.PEDESTRIAN || profile == VehicleProfile.HIKING
    return JSONObject()
        .put("cameras", if (profile.motorized) camerasJson(response.cameras) else JSONArray())
        .put(
            "speedLimits",
            if (profile.motorized) buildAreaSpeedLimitMarkers(response.ways, metric) else JSONArray(),
        )
        .put("signals", signalsJson(response.signals))
        .put("crossings", if (showsCrossings) crossingsJson(response.crossings) else JSONArray())
}

private fun crossingsJson(crossings: List<OsmCrossing>): JSONArray {
    val result = JSONArray()
    crossings.take(200).forEach { crossing ->
        result.put(
            JSONObject()
                .put("lat", crossing.latitude)
                .put("lon", crossing.longitude),
        )
    }
    return result
}

/** Señales de límite de las vías OSM cercanas, separadas para no saturar el mapa. */
private fun buildAreaSpeedLimitMarkers(ways: List<OsmWay>, metric: Boolean): JSONArray {
    val markers = JSONArray()
    val placed = ArrayList<LatLng>()
    for (way in ways) {
        if (way.nodes.size < 2) continue
        val limit = OsmRoadData.parseSpeedLimitKmh(
            way.tags["maxspeed"] ?: way.tags["maxspeed:forward"] ?: way.tags["maxspeed:backward"],
        )?.takeIf { it > 0 } ?: continue
        val point = way.nodes[way.nodes.size / 2]
        if (!point.latitude.isFinite() || !point.longitude.isFinite()) continue
        if (placed.any { haversineMeters(it, point) < 80.0 }) continue
        placed.add(point)
        val displayLimit = if (metric) limit else (limit / 1.609344f).roundToInt()
        markers.put(
            JSONObject()
                .put("lat", point.latitude)
                .put("lon", point.longitude)
                .put("limit", displayLimit),
        )
        if (markers.length() >= 120) break
    }
    return markers
}

/** Señales de límite OSM de la ruta o, si faltan, al inicio de cada tramo. */
private fun buildSpeedLimitMarkers(route: RouteResult, metric: Boolean): JSONArray {
    val markers = JSONArray()
    val sampler = RouteSampler.create(route.geometry) ?: return markers
    if (route.speedLimitSigns.isNotEmpty()) {
        for (sign in route.speedLimitSigns.sortedBy { it.routeProgressMeters }) {
            val limit = sign.speedLimitKmh.takeIf { it > 0 } ?: continue
            val point = sampler.pointAt(sign.routeProgressMeters)
            val displayLimit = if (metric) limit else (limit / 1.609344f).roundToInt()
            markers.put(
                JSONObject()
                    .put("lat", point.latitude)
                    .put("lon", point.longitude)
                    .put("limit", displayLimit),
            )
            if (markers.length() >= 120) break
        }
        if (markers.length() > 0) return markers
    }
    var lastLimit: Int? = null
    var lastDistance = -1000.0
    for (index in route.steps.indices) {
        val step = route.steps[index]
        if (index == route.steps.lastIndex) break
        val limit = step.speedLimitKmh?.takeIf { it > 0 } ?: continue
        if (limit == lastLimit && step.startDistanceMeters - lastDistance < 40.0) continue
        val point = sampler.pointAt(step.startDistanceMeters + 4.0)
        val displayLimit = if (metric) limit else (limit / 1.609344f).roundToInt()
        markers.put(
            JSONObject()
                .put("lat", point.latitude)
                .put("lon", point.longitude)
                .put("limit", displayLimit),
        )
        lastLimit = limit
        lastDistance = step.startDistanceMeters
        if (markers.length() >= 120) break
    }
    return markers
}

private fun locationScript(location: UserLocation, routeBearing: Double? = null): String =
    "window.NvGps && window.NvGps.setLocation(" +
        "${location.latitude}," +
        "${location.longitude}," +
        "${location.accuracy}," +
        "${location.speed}," +
        "${location.bearing}," +
        "${routeBearing ?: "null"});"

private fun CruiseGuidance.withWarningPolicy(
    motorized: Boolean,
    radarAllowed: Boolean,
    dangerZoneAllowed: Boolean = false,
): CruiseGuidance = copy(
    speedLimitKmh = speedLimitKmh.takeIf { motorized },
    radarDistanceMeters = radarDistanceMeters.takeIf { radarAllowed },
    radarSpeedLimitKmh = radarSpeedLimitKmh.takeIf { radarAllowed },
    radarType = radarType.takeIf { radarAllowed },
    dangerZoneDistanceMeters = dangerZoneDistanceMeters.takeIf { dangerZoneAllowed },
    dangerZoneActive = dangerZoneActive && dangerZoneAllowed,
    averageZoneDistanceMeters = averageZoneDistanceMeters.takeIf { radarAllowed },
    averageZoneSpeedLimitKmh = averageZoneSpeedLimitKmh.takeIf { radarAllowed },
    averageZoneActive = averageZoneActive && radarAllowed,
    nearbyCameras = if (radarAllowed) nearbyCameras else emptyList(),
)

private fun NavigationGuidance.withWarningPolicy(
    motorized: Boolean,
    radarAllowed: Boolean,
    laneAllowed: Boolean,
    dangerZoneAllowed: Boolean = false,
): NavigationGuidance = copy(
    speedLimitKmh = speedLimitKmh.takeIf { motorized },
    radarDistanceMeters = radarDistanceMeters.takeIf { radarAllowed },
    radarSpeedLimitKmh = radarSpeedLimitKmh.takeIf { radarAllowed },
    radarType = radarType.takeIf { radarAllowed },
    dangerZoneDistanceMeters = dangerZoneDistanceMeters.takeIf { dangerZoneAllowed },
    dangerZoneActive = dangerZoneActive && dangerZoneAllowed,
    averageZoneDistanceMeters = averageZoneDistanceMeters.takeIf { radarAllowed },
    averageZoneSpeedLimitKmh = averageZoneSpeedLimitKmh.takeIf { radarAllowed },
    averageZoneActive = averageZoneActive && radarAllowed,
    laneHint = laneHint.takeIf { laneAllowed },
    laneGuide = laneGuide.takeIf { laneAllowed },
)

/** Puntos de giro reales de la ruta, con la dirección y el tipo para dibujarlos en el mapa. */
private fun buildTurnMarkers(route: RouteResult): JSONArray {
    val markers = JSONArray()
    val sampler = RouteSampler.create(route.geometry) ?: return markers
    var lastTurnDistance = Double.NEGATIVE_INFINITY
    for (index in 1 until route.steps.lastIndex) {
        val step = route.steps[index]
        val distance = step.startDistanceMeters
        if (!distance.isFinite() || distance <= 1.0 || distance >= sampler.total - 1.0) continue
        if (distance - lastTurnDistance < 25.0) continue
        val behind = sampler.pointAt((distance - 8.0).coerceAtLeast(0.0))
        val point = sampler.pointAt(distance)
        val ahead = sampler.pointAt(minOf(sampler.total, distance + 8.0))
        val incoming = bearingDegrees(behind, point)
        val outgoing = bearingDegrees(point, ahead)
        if (!incoming.isFinite() || !outgoing.isFinite()) continue
        val delta = abs(((outgoing - incoming + 540.0) % 360.0) - 180.0)
        if (delta < 28.0) continue
        markers.put(
            JSONObject()
                .put("lat", point.latitude)
                .put("lon", point.longitude)
                .put("bearing", outgoing)
                .put("type", step.type),
        )
        lastTurnDistance = distance
        if (markers.length() >= 40) break
    }
    return markers
}

private class RouteSampler(geometry: List<LatLng>) {
    private val points = geometry
    private val cumulative = DoubleArray(points.size)
    val total: Double

    init {
        for (index in 1 until points.size) {
            cumulative[index] = cumulative[index - 1] + haversineMeters(points[index - 1], points[index])
        }
        total = cumulative.last()
    }

    fun pointAt(distance: Double): LatLng {
        val target = distance.coerceIn(0.0, total)
        var low = 0
        var high = points.lastIndex
        while (low < high) {
            val mid = (low + high) / 2
            if (cumulative[mid] < target) low = mid + 1 else high = mid
        }
        val end = low.coerceAtLeast(1)
        val start = end - 1
        val span = cumulative[end] - cumulative[start]
        val t = if (span <= 0.0) 0.0 else ((target - cumulative[start]) / span).coerceIn(0.0, 1.0)
        val a = points[start]
        val b = points[end]
        return LatLng(
            latitude = a.latitude + (b.latitude - a.latitude) * t,
            longitude = a.longitude + (b.longitude - a.longitude) * t,
        )
    }

    companion object {
        fun create(geometry: List<LatLng>): RouteSampler? =
            if (geometry.size < 2) null else RouteSampler(geometry)
    }
}

private fun sampleRoutePoints(points: List<LatLng>, maxPoints: Int): List<LatLng> {
    if (points.size <= maxPoints || maxPoints < 2) return points
    val result = ArrayList<LatLng>(maxPoints)
    val step = (points.size - 1).toDouble() / (maxPoints - 1)
    for (index in 0 until maxPoints) {
        val sourceIndex = (index * step).roundToInt().coerceIn(0, points.lastIndex)
        result.add(points[sourceIndex])
    }
    return result
}
