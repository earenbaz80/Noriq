(function () {
    'use strict';

    var STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';
    var OFFLINE_STYLE_URL = 'https://appassets.androidplatform.net/offline/style.json';
    var OFFLINE_DEM_TILES = 'https://appassets.androidplatform.net/offline/tiles/dem/{z}/{x}/{y}.webp';
    var OFFLINE_DEM_MAX_ZOOM = 12;
    var offlineDemMaxZoom = OFFLINE_DEM_MAX_ZOOM;
    var TOPO_SOURCE = 'nv-topo';
    var TOPO_LAYER = 'nv-topo-layer';
    var TOPO_STYLE = {
        version: 8,
        name: 'Noriq topográfico',
        sources: {},
        layers: [
            {
                id: TOPO_LAYER,
                type: 'raster',
                source: TOPO_SOURCE,
                paint: {
                    'raster-fade-duration': 150,
                    'raster-brightness-max': 1,
                    'raster-saturation': 0,
                    'raster-contrast': 0
                }
            }
        ]
    };
    TOPO_STYLE.sources[TOPO_SOURCE] = {
        type: 'raster',
        tiles: ['https://tile.opentopomap.org/{z}/{x}/{y}.png'],
        tileSize: 256,
        minzoom: 0,
        maxzoom: 17,
        attribution: '© OpenStreetMap contributors, SRTM | © OpenTopoMap (CC-BY-SA)'
    };
    // La base raster no trae senderos ni carriles bici: se dibujan encima con
    // el mismo origen vectorial del estilo normal.
    TOPO_STYLE.sources.openmaptiles = {
        type: 'vector',
        url: 'https://tiles.openfreemap.org/planet'
    };
    var topoMapEnabled = getQueryParam('topo') === '1';
    var topoStyleActive = false;
    var WORLD_SOURCE = 'nv-world';
    var WORLD_FILL_LAYER = 'nv-world-fill';
    var WORLD_LINE_LAYER = 'nv-world-line';
    var WORLD_LABEL_MAX_ZOOM = 5.2;
    var worldLabelMarkers = [];
    var offlineFallback = false;
    var globeCenteringActive = false;
    var globeTiltPending = false;
    var worldLabelsLoaded = false;
    var worldLabelsLoading = false;
    var ZONE_SOURCE = 'nv-zone';
    var ZONE_FILL_LAYER = 'nv-zone-fill';
    var ZONE_LINE_LAYER = 'nv-zone-line';
    var ZONE_PICK_PADDING = { top: 84, bottom: 340, left: 36, right: 36 };
    var TERRAIN_URL = 'https://tiles.mapterhorn.com/tilejson.json';
    var TERRAIN_SOURCE = 'copernicus-terrain';
    var HILLSHADE_SOURCE = 'copernicus-hillshade';
    var HILLSHADE_LAYER = 'copernicus-hillshade-layer';
    var DEFAULT_CENTER = [-3.7038, 40.4168];
    var DEFAULT_ZOOM = 14.6;
    var DEFAULT_BEARING = -18;
    var PITCH_3D = 58;
    var PITCH_2D = 0;
    var MAX_PITCH = 60;
    var GLOBE_CENTER_MAX_ZOOM = 3;
    var TERRAIN_EXAGGERATION = 0.8;
    var FOLLOW_ZOOM = 16.5;
    var MIN_SPEED_FOR_HEADING = 1.5;
    var ROUTE_SOURCE = 'nv-route';
    var ROUTE_CASING_LAYER = 'nv-route-casing';
    var ROUTE_LINE_LAYER = 'nv-route-line';
    var ROUTE_ARROW_SOURCE = 'nv-route-arrows';
    var ROUTE_ARROW_LAYER = 'nv-route-arrows-layer';
    var ROUTE_CHEVRON_IMAGE = 'nv-route-chevron';
    var ROUTE_ARROW_INTERVAL_MS = 160;
    var ROUTE_ARROW_SPACING_METERS = 65;
    var ROUTE_ARROW_NAV_SPACING_METERS = 85;
    var ROUTE_ARROW_MAX_COUNT = 32;
    var ROUTE_ARROW_PERIOD_SECONDS = 2.2;
    var ROUTE_NAV_LOOKAHEAD_METERS = 950;
    var NAV_ZOOM = 18;
    var NAV_ZOOM_OTHER_PROFILES = 17.2;
    var NAV_PITCH = 57;
    var NAV_ROAD_WIDTH_FACTOR = 1.8;
    var NAV_ROAD_LAYER_RE = /^(road|bridge|tunnel)_(minor|secondary_tertiary|trunk_primary|motorway|link|motorway_link|service_track|street)(_casing)?$/;
    var NAV_BUILDING_HEIGHT_CAP = 12;
    var BUILDING_HEIGHT_SCALE = 1.12;
    // Extras del mapa (semáforos y límites): solo los cercanos y sin amontonarse.
    var EXTRAS_MIN_ZOOM = 14.6;
    var EXTRAS_REFRESH_DISTANCE = 35;
    var EXTRAS_SIGNAL_RADIUS_NAV = 320;
    var EXTRAS_SIGNAL_RADIUS_BROWSE = 420;
    var EXTRAS_SIGNAL_SPACING = 60;
    var EXTRAS_SIGNAL_MAX_NAV = 12;
    var EXTRAS_SIGNAL_MAX_BROWSE = 16;
    var EXTRAS_LIMIT_RADIUS_NAV = 240;
    var EXTRAS_LIMIT_RADIUS_BROWSE = 320;
    var EXTRAS_LIMIT_SPACING_SAME = 110;
    var EXTRAS_LIMIT_SPACING_OTHER = 60;
    var EXTRAS_LIMIT_SIGNAL_GAP = 20;
    var EXTRAS_LIMIT_MAX_NAV = 5;
    var EXTRAS_LIMIT_MAX_BROWSE = 7;
    var PROFILE_CYCLE_LAYER = 'nv-profile-cycleway';
    var PROFILE_PATH_LAYER = 'nv-profile-path';
    var PROFILE_CROSSING_RADIUS = 240;
    var PROFILE_CROSSING_MAX = 14;
    var PROFILE_CROSSING_SPACING = 40;
    var NAV_PADDING_TOP = 220;
    var ROUTE_FIT_PADDING = { top: 64, bottom: 300, left: 36, right: 36 };
    var ZERO_PADDING = { top: 0, bottom: 0, left: 0, right: 0 };

    function getQueryParam(name) {
        try {
            return new URLSearchParams(window.location.search).get(name);
        } catch (error) {
            return null;
        }
    }

    var offlineMode = getQueryParam('offline') === '1';
    topoStyleActive = topoMapEnabled && !offlineMode;

    var map = null;
    var userMarker = null;
    var lastLocation = null;
    var follow = true;
    var is3D = true;
    var buildingsEnabled = true;
    var reliefEnabled = true;
    var initialTheme = getQueryParam('theme');
    var themeMode = initialTheme === 'night' || initialTheme === 'day' ? initialTheme : 'auto';
    var themeTimerId = null;
    var nightActive = false;
    var originalPaint = {};
    var showPoisEnabled = true;
    var poiCategories = null;
    var originalPoiFilters = {};
    var originalRoadWidths = {};
    // Paradas de transporte de OpenMapTiles (clases de la categoría «transit»).
    var TRANSIT_STOP_CLASSES = ['bus', 'railway', 'tram_stop', 'ferry_terminal'];
    var poiCategoryClasses = {
        food: ['restaurant', 'fast_food', 'cafe', 'bar', 'beer', 'pub', 'bakery', 'ice_cream'],
        fuel: ['fuel', 'charging_station'],
        parking: ['parking', 'parking_garage', 'parking_entrance'],
        lodging: ['lodging', 'hotel', 'motel', 'hostel', 'guest_house', 'camp_site', 'chalet'],
        health: ['hospital', 'pharmacy', 'clinic', 'doctors', 'dentist', 'veterinary'],
        shopping: [
            'supermarket',
            'grocery',
            'convenience',
            'shop',
            'clothing_store',
            'furniture',
            'florist',
            'gift',
            'jewelry',
            'computer',
            'dry_cleaning',
            'bicycle',
            'bank',
            'post'
        ],
        transit: ['bus', 'railway', 'tram_stop', 'ferry_terminal', 'harbor', 'marina', 'car', 'car_repair'],
        leisure: [
            'park',
            'attraction',
            'museum',
            'cinema',
            'theater',
            'library',
            'playground',
            'stadium',
            'swimming',
            'zoo',
            'aquarium',
            'viewpoint',
            'monument',
            'art_gallery',
            'castle',
            'ruin',
            'garden',
            'information',
            'religious',
            'place_of_worship',
            'campsite'
        ]
    };
    var allPoiClasses = [];
    Object.keys(poiCategoryClasses).forEach(function (key) {
        allPoiClasses = allPoiClasses.concat(poiCategoryClasses[key]);
    });
    var mapOrientation = 'heading';
    var showScaleEnabled = true;
    var scaleUnit = 'metric';
    var scaleControl = null;
    var showHouseNumbersEnabled = false;
    var showStreetNamesEnabled = true;
    var showPlaceNamesEnabled = true;
    var placeLabelSourceLayers = { place: true, water_name: true, mountain_peak: true, aerodrome_label: true };
    var showRadarsOnMapEnabled = true;
    var showSpeedLimitsOnMapEnabled = true;
    var showTrafficSignalsEnabled = true;
    var routeExtras = { cameras: [], speedLimits: [], signals: [] };
    var mapExtras = { cameras: [], speedLimits: [], signals: [], crossings: [] };
    var radarMarkers = [];
    var speedLimitMarkers = [];
    var signalMarkers = [];
    var crossingMarkers = [];
    var activeVehicleProfile = normalizeVehicleProfile(getQueryParam('profile'));
    var HOUSE_NUMBER_LAYER = 'nv-housenumber';
    var PEAK_LAYER = 'nv-peak-label';
    var PEAK_ICON = 'nv-peak-icon';
    var locationMarkerStyle = 'arrow';
    var LOCATION_MARKER_STYLES = [
        'arrow',
        'car',
        'motorcycle',
        'bicycle',
        'scooter',
        'transit',
        'person',
        'hiking',
        'dot'
    ];
    var BOTTOM_MARKER_STYLES = ['car', 'scooter', 'person', 'hiking', 'transit'];
    var GROUND_ALIGNED_MARKER_STYLES = ['arrow', 'car', 'motorcycle', 'bicycle'];
    // Coche en perspectiva (vista trasera 3D): gira con el rumbo pero se mantiene
    // erguido para que la inclinación del mapa no lo aplaste contra el suelo.
    var UPRIGHT_MARKER_STYLES = ['car'];
    var ARROW_MARKER_SVG =
        '<svg viewBox="0 0 72 72" aria-hidden="true">' +
        '<defs>' +
        '<linearGradient id="nva-left" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#aef2ff"/>' +
        '<stop offset="0.55" stop-color="#46b9ff"/>' +
        '<stop offset="1" stop-color="#1b86e0"/>' +
        '</linearGradient>' +
        '<linearGradient id="nva-right" x1="1" y1="0" x2="0" y2="1">' +
        '<stop offset="0" stop-color="#54c3ff"/>' +
        '<stop offset="0.55" stop-color="#1f8fe8"/>' +
        '<stop offset="1" stop-color="#0e5eb0"/>' +
        '</linearGradient>' +
        '<linearGradient id="nva-side" x1="0" y1="0" x2="0" y2="1">' +
        '<stop offset="0" stop-color="#0c4f94"/>' +
        '<stop offset="1" stop-color="#072f5c"/>' +
        '</linearGradient>' +
        '<radialGradient id="nva-shadow" cx="0.5" cy="0.5" r="0.5">' +
        '<stop offset="0" stop-color="#0f172a" stop-opacity="0.42"/>' +
        '<stop offset="1" stop-color="#0f172a" stop-opacity="0"/>' +
        '</radialGradient>' +
        '</defs>' +
        '<ellipse cx="36" cy="61" rx="23" ry="8.5" fill="url(#nva-shadow)"/>' +
        '<path d="M36 11 L61 57 L36 49 L11 57 Z" fill="url(#nva-side)" stroke="url(#nva-side)" stroke-width="5" stroke-linejoin="round"/>' +
        '<path d="M36 5 L61 52 L36 44 L11 52 Z" fill="url(#nva-left)" stroke="#d9f6ff" stroke-width="1.5" stroke-linejoin="round"/>' +
        '<path d="M36 5 L61 52 L36 44 Z" fill="url(#nva-right)"/>' +
        '<path d="M36 6.5 L36 44" stroke="#ffffff" stroke-opacity="0.55" stroke-width="1.5" stroke-linecap="round"/>' +
        '<path d="M36 5 L61 52" stroke="#c9f2ff" stroke-opacity="0.85" stroke-width="1.5" stroke-linecap="round"/>' +
        '</svg>';
    var SCOOTER_MARKER_SVG =
        '<svg viewBox="0 0 64 54" aria-hidden="true">' +
        '<defs>' +
        '<linearGradient id="nvs-deck" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#8ff5e9"/>' +
        '<stop offset="0.55" stop-color="#12a0a0"/>' +
        '<stop offset="1" stop-color="#07595c"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvs-accent" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#ffb199"/>' +
        '<stop offset="1" stop-color="#d83a28"/>' +
        '</linearGradient>' +
        '<radialGradient id="nvs-shadow" cx="0.5" cy="0.5" r="0.5">' +
        '<stop offset="0" stop-color="#0f172a" stop-opacity="0.32"/>' +
        '<stop offset="1" stop-color="#0f172a" stop-opacity="0"/>' +
        '</radialGradient>' +
        '</defs>' +
        '<ellipse cx="32" cy="48.5" rx="23" ry="3.8" fill="url(#nvs-shadow)"/>' +
        '<path d="M41.5 36 Q44 30.5 50.5 32.5" fill="none" stroke="url(#nvs-accent)" stroke-width="2.8" stroke-linecap="round"/>' +
        '<path d="M12.5 36.5 Q14.5 31.8 19.5 33.4" fill="none" stroke="url(#nvs-accent)" stroke-width="2.6" stroke-linecap="round"/>' +
        '<circle cx="17" cy="40.5" r="6.4" fill="none" stroke="#151a24" stroke-width="4"/>' +
        '<circle cx="17" cy="40.5" r="2.6" fill="#4b586c"/>' +
        '<circle cx="47" cy="40.5" r="6.4" fill="none" stroke="#151a24" stroke-width="4"/>' +
        '<circle cx="47" cy="40.5" r="2.6" fill="#4b586c"/>' +
        '<rect x="16.5" y="35.2" width="27" height="5.6" rx="2.8" fill="url(#nvs-deck)" stroke="#064e50" stroke-width="0.7"/>' +
        '<path d="M19 36.8 H41" stroke="#d7fffa" stroke-opacity="0.5" stroke-width="1" stroke-linecap="round"/>' +
        '<path d="M47 40.5 L39 14.5" fill="none" stroke="url(#nvs-accent)" stroke-width="3.8" stroke-linecap="round"/>' +
        '<path d="M45.6 36.5 L38.6 17.5" fill="none" stroke="#ffffff" stroke-opacity="0.35" stroke-width="1" stroke-linecap="round"/>' +
        '<circle cx="42.6" cy="27.5" r="2.2" fill="#1f2937" stroke="#d7fffa" stroke-width="0.7"/>' +
        '<path d="M30 14 Q38 10.8 48 13.5" fill="none" stroke="#1f2937" stroke-width="3.6" stroke-linecap="round"/>' +
        '<circle cx="31" cy="13.4" r="2.2" fill="#0f131b"/>' +
        '<circle cx="47.5" cy="13.5" r="2.2" fill="#0f131b"/>' +
        '<circle cx="39.3" cy="16.2" r="1.9" fill="#fff3c4" stroke="#d9a92b" stroke-width="0.6"/>' +
        '</svg>';
    var TRANSIT_MARKER_SVG =
        '<svg viewBox="0 0 60 68" aria-hidden="true">' +
        '<defs>' +
        '<linearGradient id="nvt-body" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#8be6ff"/>' +
        '<stop offset="0.5" stop-color="#2f86d6"/>' +
        '<stop offset="1" stop-color="#155fae"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvt-glass" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#a7c9ee"/>' +
        '<stop offset="0.5" stop-color="#34557b"/>' +
        '<stop offset="1" stop-color="#12233a"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvt-stripe" x1="0" y1="0" x2="1" y2="0">' +
        '<stop offset="0" stop-color="#ff8a70"/>' +
        '<stop offset="1" stop-color="#e8553e"/>' +
        '</linearGradient>' +
        '<radialGradient id="nvt-shadow" cx="0.5" cy="0.5" r="0.5">' +
        '<stop offset="0" stop-color="#0f172a" stop-opacity="0.36"/>' +
        '<stop offset="1" stop-color="#0f172a" stop-opacity="0"/>' +
        '</radialGradient>' +
        '</defs>' +
        '<ellipse cx="30" cy="62" rx="22" ry="5.5" fill="url(#nvt-shadow)"/>' +
        '<rect x="4.8" y="24" width="3.6" height="7" rx="1.8" fill="#1a2838"/>' +
        '<rect x="51.6" y="24" width="3.6" height="7" rx="1.8" fill="#1a2838"/>' +
        '<rect x="12.5" y="53" width="11" height="9.5" rx="4.6" fill="#121722"/>' +
        '<rect x="36.5" y="53" width="11" height="9.5" rx="4.6" fill="#121722"/>' +
        '<rect x="8" y="7.5" width="44" height="51" rx="10" fill="url(#nvt-body)" stroke="#0d4c8e" stroke-width="0.8"/>' +
        '<path d="M14 11.5 Q30 8 46 11.5" fill="none" stroke="#d9f6ff" stroke-opacity="0.6" stroke-width="1.8" stroke-linecap="round"/>' +
        '<rect x="16" y="10.5" width="28" height="6.8" rx="2.2" fill="#14202e"/>' +
        '<rect x="19.5" y="12.8" width="21" height="2.2" rx="1.1" fill="#ffd166"/>' +
        '<rect x="13" y="19" width="34" height="17" rx="5.5" fill="url(#nvt-glass)" stroke="#0f1e31" stroke-width="0.8"/>' +
        '<path d="M17 21 L26 21 L20.5 34 L16.5 34 Z" fill="#ffffff" opacity="0.28"/>' +
        '<path d="M28 21 L31.5 21 L26.5 34 L24 34 Z" fill="#ffffff" opacity="0.16"/>' +
        '<rect x="9" y="38.5" width="42" height="4.2" rx="2.1" fill="url(#nvt-stripe)"/>' +
        '<rect x="13.5" y="44.5" width="9.5" height="4.6" rx="2.3" fill="#fff3c4"/>' +
        '<rect x="37" y="44.5" width="9.5" height="4.6" rx="2.3" fill="#fff3c4"/>' +
        '<rect x="23.5" y="45.2" width="13" height="3.2" rx="1.6" fill="#0e1a28" opacity="0.55"/>' +
        '<path d="M11 51 Q30 55 49 51" fill="none" stroke="#0d3f74" stroke-opacity="0.35" stroke-width="2"/>' +
        '<circle cx="18" cy="58" r="2.2" fill="#4b586c"/>' +
        '<circle cx="42" cy="58" r="2.2" fill="#4b586c"/>' +
        '</svg>';
    var HIKING_MARKER_SVG =
        '<svg viewBox="0 0 46 58" aria-hidden="true">' +
        '<defs>' +
        '<linearGradient id="nvh-jacket" x1="0" y1="0" x2="0.9" y2="1">' +
        '<stop offset="0" stop-color="#ffe08a"/>' +
        '<stop offset="0.5" stop-color="#e8a32a"/>' +
        '<stop offset="1" stop-color="#9a5c0c"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-arm" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#ffd166"/>' +
        '<stop offset="1" stop-color="#b47315"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-arm-back" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#c7831f"/>' +
        '<stop offset="1" stop-color="#7a4a08"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-pants" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#c9a46a"/>' +
        '<stop offset="1" stop-color="#7a5a2c"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-pants-back" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#9a7b45"/>' +
        '<stop offset="1" stop-color="#4f3818"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-boot" x1="0" y1="0" x2="0" y2="1">' +
        '<stop offset="0" stop-color="#6b4a2e"/>' +
        '<stop offset="1" stop-color="#2c1c10"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-pack" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#ff9a7d"/>' +
        '<stop offset="0.5" stop-color="#e8553e"/>' +
        '<stop offset="1" stop-color="#a52c1c"/>' +
        '</linearGradient>' +
        '<linearGradient id="nvh-hat" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#a9743f"/>' +
        '<stop offset="1" stop-color="#5e3a1a"/>' +
        '</linearGradient>' +
        '<radialGradient id="nvh-skin" cx="0.35" cy="0.3" r="0.85">' +
        '<stop offset="0" stop-color="#ffe3c8"/>' +
        '<stop offset="0.6" stop-color="#f2b48a"/>' +
        '<stop offset="1" stop-color="#c97e55"/>' +
        '</radialGradient>' +
        '</defs>' +
        '<ellipse cx="23" cy="54" rx="13.5" ry="3.5" fill="#0f172a" opacity="0.32"/>' +
        '<g class="nv-walker__arm nv-walker__arm--back">' +
        '<rect x="28.5" y="21" width="5.8" height="13.5" rx="2.9" fill="url(#nvh-arm-back)"/>' +
        '<circle cx="31.4" cy="34.6" r="2.8" fill="#e0a07a"/></g>' +
        '<rect x="25.5" y="18.5" width="10.5" height="16.5" rx="4.5" fill="url(#nvh-pack)" stroke="#8a3a1f" stroke-width="0.7"/>' +
        '<path d="M28 24.5 H34 M28 28 H34" stroke="#ffd9cc" stroke-width="1" opacity="0.55" stroke-linecap="round"/>' +
        '<g class="nv-walker__leg nv-walker__leg--back">' +
        '<rect x="24.8" y="32.5" width="7.4" height="16.5" rx="3.7" fill="url(#nvh-pants-back)"/>' +
        '<ellipse cx="29" cy="49.6" rx="5" ry="2.7" fill="#2c1c10"/></g>' +
        '<g class="nv-walker__leg nv-walker__leg--front">' +
        '<rect x="12.8" y="32.5" width="7.4" height="16.5" rx="3.7" fill="url(#nvh-pants)"/>' +
        '<ellipse cx="16.6" cy="49.8" rx="5.2" ry="2.8" fill="url(#nvh-boot)"/></g>' +
        '<rect x="10.4" y="15" width="22" height="20" rx="9.8" fill="url(#nvh-jacket)" stroke="#7a4a08" stroke-width="0.7"/>' +
        '<path d="M14 18 Q23 21.5 32 18" fill="none" stroke="#fff0b8" stroke-opacity="0.4" stroke-width="1.5" stroke-linecap="round"/>' +
        '<path d="M23 17 L23 33" stroke="#7a4a08" stroke-opacity="0.35" stroke-width="1"/>' +
        '<g class="nv-walker__arm nv-walker__arm--front">' +
        '<rect x="10.6" y="21" width="5.8" height="13.5" rx="2.9" fill="url(#nvh-arm)"/>' +
        '<circle cx="13.5" cy="34.6" r="2.8" fill="url(#nvh-skin)"/>' +
        '<path d="M14.2 36.2 L21.5 55" stroke="#6b4b2a" stroke-width="2.6" stroke-linecap="round"/>' +
        '<path d="M20.6 53.6 L21.7 55.8" stroke="#2c1c10" stroke-width="2.8" stroke-linecap="round"/></g>' +
        '<circle cx="16" cy="10" r="1.5" fill="#e0a07a"/>' +
        '<circle cx="30" cy="10" r="1.5" fill="#e0a07a"/>' +
        '<circle cx="23" cy="9.4" r="6.8" fill="url(#nvh-skin)" stroke="#b87450" stroke-width="0.6"/>' +
        '<ellipse cx="23" cy="5.6" rx="11" ry="2.7" fill="#8a5a2b"/>' +
        '<path d="M16 5.6 Q16.5 1 23 1 Q29.5 1 30 5.6 Z" fill="url(#nvh-hat)" stroke="#5e3a1a" stroke-width="0.6"/>' +
        '<ellipse cx="20" cy="3.2" rx="2.4" ry="1" fill="#ffffff" opacity="0.3"/>' +
        '</svg>';
    var RENEWED_MARKER_ICONS = window.NvMarkerIcons || {};
    var MARKER_ICON_SVGS = {
        arrow: ARROW_MARKER_SVG,
        car: RENEWED_MARKER_ICONS.car || '',
        motorcycle: RENEWED_MARKER_ICONS.motorcycle || '',
        bicycle: RENEWED_MARKER_ICONS.bicycle || '',
        scooter: SCOOTER_MARKER_SVG,
        transit: TRANSIT_MARKER_SVG,
        hiking: HIKING_MARKER_SVG,
        person: RENEWED_MARKER_ICONS.person || ''
    };
    var isReady = false;
    var hasFailed = false;
    var loadTimeoutId = null;
    var elevationSyncTimerId = null;
    var ELEVATION_SYNC_INTERVAL_MS = 650;
    var ELEVATION_SYNC_ATTEMPTS = 5;
    var destinationMarker = null;
    var routeVisible = false;
    var navigationMode = false;
    var navigationBearing = null;
    var routeData = null;
    var routeGeometry = null;
    var routeCumulative = [];
    var routeTotalMeters = 0;
    var routeArrowTimerId = null;
    var routeArrowStartTime = 0;
    var routeArrowNavProgress = 0;
    var routeTurnMarkers = [];
    var routeTurnPulses = [];
    var zoneSelection = null;
    var zoneCircleFrameId = null;
    var bearingFrameId = null;
    var lastBearingSent = null;

    function notifyBearing() {
        if (!map) return;
        var raw = map.getBearing();
        if (!isValidCoordinate(raw)) return;
        var bearing = ((raw % 360) + 360) % 360;
        if (lastBearingSent !== null && Math.abs(bearing - lastBearingSent) < 0.4) return;
        lastBearingSent = bearing;
        callHost('onMapBearing', bearing);
    }

    function scheduleBearingNotify() {
        if (bearingFrameId !== null) return;
        bearingFrameId = window.setTimeout(function () {
            bearingFrameId = null;
            notifyBearing();
        }, navigationMode ? 700 : 240);
    }

    function callHost(method) {
        var args = Array.prototype.slice.call(arguments, 1);
        try {
            if (window.AndroidHost && typeof window.AndroidHost[method] === 'function') {
                window.AndroidHost[method].apply(window.AndroidHost, args);
            }
        } catch (error) {
            console.warn('No se pudo llamar a AndroidHost.' + method, error);
        }
    }

    function fail(message) {
        if (hasFailed || isReady) return;
        hasFailed = true;
        if (loadTimeoutId !== null) {
            window.clearTimeout(loadTimeoutId);
            loadTimeoutId = null;
        }
        console.error('NvGps: ' + message);
        callHost('onMapError', String(message || 'No se pudo cargar el mapa.'));
    }

    function isValidCoordinate(value) {
        return typeof value === 'number' && Number.isFinite(value);
    }

    function isValidHeading(value) {
        return isValidCoordinate(value) && value >= 0 && value <= 360;
    }

    function isMoving() {
        return !!lastLocation && lastLocation.speed > MIN_SPEED_FOR_HEADING;
    }

    function setFollow(enabled) {
        follow = !!enabled;
        if (!follow) stopSmoothFollow();
    }

    function markerIconSvg(style) {
        return MARKER_ICON_SVGS[style] || '';
    }

    function normalizeLocationMarker(style) {
        return LOCATION_MARKER_STYLES.indexOf(style) === -1 ? 'arrow' : style;
    }

    function buildUserMarkerElement() {
        var element = document.createElement('div');
        element.className = 'nv-user-marker nv-user-marker--' + locationMarkerStyle;
        element.setAttribute('aria-label', 'Tu ubicación');
        if (locationMarkerStyle === 'dot') {
            var pulse = document.createElement('span');
            pulse.className = 'nv-user-marker__pulse';
            var dot = document.createElement('span');
            dot.className = 'nv-user-marker__dot';
            element.appendChild(pulse);
            element.appendChild(dot);
        } else {
            var icon = document.createElement('span');
            icon.className = 'nv-user-marker__icon';
            icon.innerHTML = markerIconSvg(locationMarkerStyle);
            element.appendChild(icon);
        }
        return element;
    }

    function isWalker3DStyle() {
        return locationMarkerStyle === 'person' || locationMarkerStyle === 'hiking';
    }

    function applyUserMarkerStyle(headingOverride) {
        if (!userMarker) return;
        var element = userMarker.getElement();
        if (!element) return;
        var moving = !!lastLocation && lastLocation.speed > 0.3;
        element.classList.toggle('is-moving', moving);
        element.classList.toggle('is-navigating', navigationMode);
        if (GROUND_ALIGNED_MARKER_STYLES.indexOf(locationMarkerStyle) !== -1) {
            var heading = isValidHeading(headingOverride)
                ? headingOverride
                : lastLocation && isValidHeading(lastLocation.heading)
                    ? lastLocation.heading
                    : 0;
            try {
                userMarker.setRotation(heading);
            } catch (error) {
                console.warn('No se pudo girar el marcador', error);
            }
        } else {
            try {
                userMarker.setRotation(0);
            } catch (error) {
                console.warn('No se pudo orientar el marcador', error);
            }
        }
    }

    function ensureUserMarker() {
        if (userMarker || !map) return;
        var element = buildUserMarkerElement();
        var groundAligned = GROUND_ALIGNED_MARKER_STYLES.indexOf(locationMarkerStyle) !== -1;
        var bottomAnchored = BOTTOM_MARKER_STYLES.indexOf(locationMarkerStyle) !== -1;
        var upright = UPRIGHT_MARKER_STYLES.indexOf(locationMarkerStyle) !== -1;
        userMarker = new maplibregl.Marker({
            element: element,
            anchor: bottomAnchored ? 'bottom' : 'center',
            rotationAlignment: groundAligned ? 'map' : 'viewport',
            pitchAlignment: groundAligned && !upright ? 'map' : 'viewport'
        })
            .setLngLat(
                lastLocation
                    ? [lastLocation.longitude, lastLocation.latitude]
                    : DEFAULT_CENTER
            )
            .addTo(map);
        if (lastLocation) syncSmoothFollow();
        applyUserMarkerStyle();
        apply3DMarkerVisibility();
    }

    function updateUserMarker() {
        if (!map || !lastLocation) return;
        ensureUserMarker();
        if (userMarker) {
            userMarker.setLngLat([lastLocation.longitude, lastLocation.latitude]);
            applyUserMarkerStyle();
        }
    }

    function setLocationMarker(style) {
        var normalized = normalizeLocationMarker(style);
        if (normalized === locationMarkerStyle) return;
        locationMarkerStyle = normalized;
        if (!map) return;
        if (userMarker) {
            try {
                userMarker.remove();
            } catch (error) {
                console.warn('No se pudo quitar el marcador anterior', error);
            }
            userMarker = null;
        }
        ensureUserMarker();
        if (lastLocation) updateUserMarker();
        apply3DMarkerVisibility();
    }

    // El zoom ampliado de navegación es solo para el coche; el resto de
    // perfiles conserva el zoom de navegación anterior.
    function navigationZoom() {
        return activeVehicleProfile === 'car' ? NAV_ZOOM : NAV_ZOOM_OTHER_PROFILES;
    }

    function setNavigationModeState(enabled) {
        navigationMode = !!enabled;
        applyUserMarkerStyle();
        apply3DMarkerVisibility();
        applyNavigationRoadWidths();
    }

    var CAR_LAYER_ID = 'nv-car-3d';
    var car3d = {
        ready: false,
        failed: false,
        program: null,
        posBuffer: null,
        normalBuffer: null,
        colorBuffer: null,
        propsBuffer: null,
        attrPos: -1,
        attrNormal: -1,
        attrColor: -1,
        attrProps: -1,
        uniformMatrix: null,
        uniformTranslate: null,
        uniformScale: null,
        uniformCos: null,
        uniformSin: null,
        uniformDepth: null,
        shadowCount: 0,
        totalCount: 0
    };

    var WALKER_LAYER_ID = 'nv-walker-3d';
    var walker3d = {
        ready: false,
        failed: false,
        program: null,
        posBuffer: null,
        normalBuffer: null,
        colorBuffer: null,
        propsBuffer: null,
        attrPos: -1,
        attrNormal: -1,
        attrColor: -1,
        attrProps: -1,
        uniformMatrix: null,
        uniformTranslate: null,
        uniformScale: null,
        uniformCos: null,
        uniformSin: null,
        uniformRot: null,
        uniformOffset: null,
        shadowCount: 0,
        parts: null
    };
    var walkerAnim = {
        frameId: null,
        lastTime: 0,
        phase: 0,
        blend: 0
    };

    function createCarMeshData() {
        var positions = [];
        var normals = [];
        var colors = [];
        var props = [];
        var shadowCount = 0;
        var BODY = [0.96, 0.59, 0.18];
        var BODY_DARK = [0.06, 0.07, 0.09];
        var ROOF = [0.07, 0.085, 0.11];
        var GLASS = [0.36, 0.60, 0.66];
        var TIRE = [0.04, 0.045, 0.055];
        var RIM = [0.72, 0.75, 0.79];
        var RIM_DARK = [0.09, 0.10, 0.12];
        var TAIL = [2.0, 0.16, 0.08];
        var TAIL_CORE = [2.6, 0.35, 0.18];
        var HEAD = [1.7, 1.8, 1.95];
        var PLATE = [0.82, 0.86, 0.90];
        var BODY_ROUND = 3.2;

        function sub(a, b) {
            return [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
        }

        function cross(a, b) {
            return [
                a[1] * b[2] - a[2] * b[1],
                a[2] * b[0] - a[0] * b[2],
                a[0] * b[1] - a[1] * b[0]
            ];
        }

        function normalize(a) {
            var len = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) || 1;
            return [a[0] / len, a[1] / len, a[2] / len];
        }

        function pushVertex(p, n, color, spec, opacity) {
            positions.push(p[0], p[1], p[2]);
            normals.push(n[0], n[1], n[2]);
            colors.push(color[0], color[1], color[2]);
            props.push(spec, opacity);
        }

        function orientNormal(n, mid, outward) {
            if (!outward) return n;
            var d = sub(mid, outward);
            if (n[0] * d[0] + n[1] * d[1] + n[2] * d[2] < 0) {
                return [-n[0], -n[1], -n[2]];
            }
            return n;
        }

        function addTri(a, b, c, color, spec, opacity, outward) {
            if (!a || !b || !c) return;
            var n = normalize(cross(sub(b, a), sub(c, a)));
            var mid = [
                (a[0] + b[0] + c[0]) / 3,
                (a[1] + b[1] + c[1]) / 3,
                (a[2] + b[2] + c[2]) / 3
            ];
            n = orientNormal(n, mid, outward);
            pushVertex(a, n, color, spec, opacity);
            pushVertex(b, n, color, spec, opacity);
            pushVertex(c, n, color, spec, opacity);
        }

        function addQuad(a, b, c, d, color, spec, opacity, outward) {
            if (!a || !b || !c || !d) return;
            var n = normalize(cross(sub(b, a), sub(c, a)));
            var mid = [
                (a[0] + b[0] + c[0] + d[0]) / 4,
                (a[1] + b[1] + c[1] + d[1]) / 4,
                (a[2] + b[2] + c[2] + d[2]) / 4
            ];
            n = orientNormal(n, mid, outward);
            pushVertex(a, n, color, spec, opacity);
            pushVertex(b, n, color, spec, opacity);
            pushVertex(c, n, color, spec, opacity);
            pushVertex(a, n, color, spec, opacity);
            pushVertex(c, n, color, spec, opacity);
            pushVertex(d, n, color, spec, opacity);
        }

        function addBox(cx, cy, cz, sx, sy, sz, color, spec, opacity) {
            var x0 = cx - sx / 2, x1 = cx + sx / 2;
            var y0 = cy - sy / 2, y1 = cy + sy / 2;
            var z0 = cz - sz / 2, z1 = cz + sz / 2;
            var center = [cx, cy, cz];
            addQuad([x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1], color, spec, opacity, center);
            addQuad([x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0], color, spec, opacity, center);
            addQuad([x0, y0, z0], [x0, y1, z0], [x0, y1, z1], [x0, y0, z1], color, spec, opacity, center);
            addQuad([x1, y0, z0], [x1, y1, z0], [x1, y1, z1], [x1, y0, z1], color, spec, opacity, center);
            addQuad([x0, y0, z0], [x1, y0, z0], [x1, y0, z1], [x0, y0, z1], color, spec, opacity, center);
            addQuad([x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1], color, spec, opacity, center);
        }

        function smoothValue(a, b, c, d, t) {
            var t2 = t * t;
            var t3 = t2 * t;
            return 0.5 * ((2 * b) + (-a + c) * t + (2 * a - 5 * b + 4 * c - d) * t2 + (-a + 3 * b - 3 * c + d) * t3);
        }

        // Suaviza una lista de secciones clave (Catmull-Rom) para que el
        // contorno longitudinal de la carrocería y de la cabina sea continuo.
        function sampleKeys(keys, subdivisions, fields) {
            var out = [];
            for (var i = 0; i < keys.length - 1; i++) {
                var k0 = keys[Math.max(0, i - 1)];
                var k1 = keys[i];
                var k2 = keys[i + 1];
                var k3 = keys[Math.min(keys.length - 1, i + 2)];
                for (var s = 0; s < subdivisions; s++) {
                    var t = s / subdivisions;
                    var item = {};
                    for (var f = 0; f < fields.length; f++) {
                        var field = fields[f];
                        item[field] = smoothValue(k0[field], k1[field], k2[field], k3[field], t);
                    }
                    out.push(item);
                }
            }
            out.push(keys[keys.length - 1]);
            return out;
        }

        // Sombra de contacto (elipse proyectada sobre la calzada).
        var shadowSegments = 20;
        for (var s = 0; s < shadowSegments; s++) {
            var sa0 = (s / shadowSegments) * Math.PI * 2;
            var sa1 = ((s + 1) / shadowSegments) * Math.PI * 2;
            var p0 = [Math.cos(sa0) * 1.04, Math.sin(sa0) * 2.16, 0.025];
            var p1 = [Math.cos(sa1) * 1.04, Math.sin(sa1) * 2.16, 0.025];
            pushVertex([0, 0, 0.025], [0, 0, 1], [0, 0, 0], 0, 0.42);
            pushVertex(p0, [0, 0, 1], [0, 0, 0], 0, 0.42);
            pushVertex(p1, [0, 0, 1], [0, 0, 0], 0, 0.42);
        }
        shadowCount = positions.length / 3;

        // Carrocería: secciones transversales redondeadas (superelipse) que
        // se cierran en curva en el portón trasero y en el morro.
        var bodyKeys = [
            { y: -2.14, w: 0.46, zb: 0.50, zt: 0.86 },
            { y: -2.04, w: 0.72, zb: 0.38, zt: 0.93 },
            { y: -1.86, w: 0.87, zb: 0.28, zt: 0.97 },
            { y: -1.10, w: 0.93, zb: 0.24, zt: 0.97 },
            { y: -0.10, w: 0.94, zb: 0.24, zt: 0.96 },
            { y: 0.85, w: 0.93, zb: 0.24, zt: 0.93 },
            { y: 1.55, w: 0.89, zb: 0.27, zt: 0.87 },
            { y: 1.95, w: 0.80, zb: 0.32, zt: 0.82 },
            { y: 2.10, w: 0.64, zb: 0.40, zt: 0.76 },
            { y: 2.16, w: 0.42, zb: 0.48, zt: 0.68 }
        ];

        // Secciones muestreadas: las usan tanto la malla como los parches
        // de faros y pilotos, para que queden pegados a la superficie.
        var bodySections = sampleKeys(bodyKeys, 3, ['y', 'w', 'zb', 'zt']);

        function bodyParams(y) {
            if (y <= bodySections[0].y) {
                var first = bodySections[0];
                return { y: y, w: first.w, zb: first.zb, zt: first.zt };
            }
            for (var i = 0; i < bodySections.length - 1; i++) {
                var a = bodySections[i];
                var b = bodySections[i + 1];
                if (y <= b.y) {
                    var t = (y - a.y) / (b.y - a.y);
                    return {
                        y: y,
                        w: a.w + (b.w - a.w) * t,
                        zb: a.zb + (b.zb - a.zb) * t,
                        zt: a.zt + (b.zt - a.zt) * t
                    };
                }
            }
            var last = bodySections[bodySections.length - 1];
            return { y: y, w: last.w, zb: last.zb, zt: last.zt };
        }

        function roundPow(v, exp) {
            return (v < 0 ? -1 : 1) * Math.pow(Math.abs(v), exp);
        }

        // Punto de la superficie de la carrocería: theta = 0 costado derecho,
        // theta = PI/2 parte superior, theta = -PI/2 parte inferior.
        function bodyPointAt(y, theta, offset) {
            var params = bodyParams(y);
            var zc = (params.zb + params.zt) / 2;
            var h = (params.zt - params.zb) / 2;
            var x = params.w * roundPow(Math.cos(theta), 2 / BODY_ROUND);
            var z = zc + h * roundPow(Math.sin(theta), 2 / BODY_ROUND);
            if (offset) {
                var dx = x;
                var dz = z - zc;
                var len = Math.sqrt(dx * dx + dz * dz) || 1;
                x += dx / len * offset;
                z += dz / len * offset;
            }
            return [x, y, z];
        }

        // Parche pegado a la superficie curva (pilotos, faros, paragolpes).
        function bodyPatch(yA, yB, thA, thB, color, spec, opacity, offset, side) {
            var a = bodyPointAt(yA, thA, offset);
            var b = bodyPointAt(yB, thA, offset);
            var c = bodyPointAt(yB, thB, offset);
            var d = bodyPointAt(yA, thB, offset);
            if (side < 0) {
                a[0] = -a[0];
                b[0] = -b[0];
                c[0] = -c[0];
                d[0] = -d[0];
            }
            addQuad(a, b, c, d, color, spec, opacity, [0, (yA + yB) / 2, 0.62]);
        }

        var bodyRingSegments = 16;

        function bodyRing(sec) {
            var ring = [];
            var zc = (sec.zb + sec.zt) / 2;
            var h = (sec.zt - sec.zb) / 2;
            for (var i = 0; i < bodyRingSegments; i++) {
                var theta = (i / bodyRingSegments) * Math.PI * 2 - Math.PI / 2;
                ring.push([
                    sec.w * roundPow(Math.cos(theta), 2 / BODY_ROUND),
                    zc + h * roundPow(Math.sin(theta), 2 / BODY_ROUND)
                ]);
            }
            return ring;
        }

        var bodyRings = [];
        for (var br = 0; br < bodySections.length; br++) bodyRings.push(bodyRing(bodySections[br]));

        function bodyPoint(sec, pt) {
            return [pt[0], sec.y, pt[1]];
        }

        for (var bi = 0; bi < bodySections.length - 1; bi++) {
            var secA = bodySections[bi];
            var secB = bodySections[bi + 1];
            var ringA = bodyRings[bi];
            var ringB = bodyRings[bi + 1];
            var inside = [0, (secA.y + secB.y) / 2, 0.62];
            for (var k = 0; k < ringA.length; k++) {
                var next = (k + 1) % ringA.length;
                addQuad(
                    bodyPoint(secA, ringA[k]),
                    bodyPoint(secA, ringA[next]),
                    bodyPoint(secB, ringB[next]),
                    bodyPoint(secB, ringB[k]),
                    BODY,
                    0.62,
                    1,
                    inside
                );
            }
        }

        function addCap(sec, ring, inside) {
            var cz = 0;
            for (var i = 0; i < ring.length; i++) cz += ring[i][1];
            cz /= ring.length;
            var center = [0, sec.y, cz];
            for (var j = 0; j < ring.length; j++) {
                var n = (j + 1) % ring.length;
                addTri(center, bodyPoint(sec, ring[j]), bodyPoint(sec, ring[n]), BODY, 0.5, 1, inside);
            }
        }

        addCap(bodySections[0], bodyRings[0], [0, bodySections[0].y, 0.62]);
        addCap(bodySections[bodySections.length - 1], bodyRings[bodyRings.length - 1], [0, bodySections[bodySections.length - 1].y, 0.62]);

        // Cabina acristalada: portón trasero más vertical, techo panorámico
        // redondeado y parabrisas tendido.
        var cabinKeys = [
            { y: -1.86, bw: 0.85, tw: 0.80, zb: 0.95, zt: 0.98 },
            { y: -1.52, bw: 0.83, tw: 0.60, zb: 0.96, zt: 1.375 },
            { y: -1.05, bw: 0.83, tw: 0.60, zb: 0.96, zt: 1.405 },
            { y: 0.10, bw: 0.83, tw: 0.60, zb: 0.95, zt: 1.41 },
            { y: 0.55, bw: 0.81, tw: 0.62, zb: 0.94, zt: 1.385 },
            { y: 1.26, bw: 0.77, tw: 0.72, zb: 0.92, zt: 0.95 }
        ];

        function cabinRing(sec) {
            var roofRound = Math.min(0.06, Math.max(0.01, (sec.zt - sec.zb) * 0.5));
            return [
                [-sec.bw, sec.zb],
                [-sec.tw, sec.zt - roofRound],
                [-sec.tw + 0.06, sec.zt],
                [sec.tw - 0.06, sec.zt],
                [sec.tw, sec.zt - roofRound],
                [sec.bw, sec.zb]
            ];
        }

        var cabinSections = sampleKeys(cabinKeys, 3, ['y', 'bw', 'tw', 'zb', 'zt']);
        var cabinRings = [];
        for (var cr = 0; cr < cabinSections.length; cr++) cabinRings.push(cabinRing(cabinSections[cr]));

        for (var ci = 0; ci < cabinSections.length - 1; ci++) {
            var cA = cabinSections[ci];
            var cB = cabinSections[ci + 1];
            var cRingA = cabinRings[ci];
            var cRingB = cabinRings[ci + 1];
            var cMidY = (cA.y + cB.y) / 2;
            var cInside = [0, cMidY, 0.86];
            var onRoof = cMidY > -1.52 && cMidY < 0.55;
            // Techo panorámico negro; lunas azul claro y montantes naranjas.
            var cTopColor = onRoof ? ROOF : GLASS;
            var cTopSpec = onRoof ? 1.25 : 1.15;
            var cSideColor = onRoof ? GLASS : BODY;
            var cSideSpec = onRoof ? 1.05 : 0.62;
            for (var ck = 0; ck < 5; ck++) {
                var cn = ck + 1;
                var isCTop = ck >= 1 && ck <= 3;
                addQuad(
                    bodyPoint(cA, cRingA[ck]),
                    bodyPoint(cA, cRingA[cn]),
                    bodyPoint(cB, cRingB[cn]),
                    bodyPoint(cB, cRingB[ck]),
                    isCTop ? cTopColor : cSideColor,
                    isCTop ? cTopSpec : cSideSpec,
                    1,
                    cInside
                );
            }
        }

        // Marco del techo panorámico negro.
        addBox(0.50, -0.45, 1.392, 0.05, 1.05, 0.035, ROOF, 1.15, 1);
        addBox(-0.50, -0.45, 1.392, 0.05, 1.05, 0.035, ROOF, 1.15, 1);

        // Ruedas con llanta de aleación de cinco radios.
        function addWheel(cx, cy, cz, side) {
            var radius = 0.37;
            var halfWidth = 0.13;
            var segments = 18;
            var xIn = cx - side * halfWidth;
            var xOut = cx + side * halfWidth;
            var wheelCenter = [cx, cy, cz];
            for (var i = 0; i < segments; i++) {
                var a0 = (i / segments) * Math.PI * 2;
                var a1 = ((i + 1) / segments) * Math.PI * 2;
                var y0 = cy + Math.cos(a0) * radius;
                var z0 = cz + Math.sin(a0) * radius;
                var y1 = cy + Math.cos(a1) * radius;
                var z1 = cz + Math.sin(a1) * radius;
                var pIn0 = [xIn, y0, z0];
                var pIn1 = [xIn, y1, z1];
                var pOut0 = [xOut, y0, z0];
                var pOut1 = [xOut, y1, z1];
                addQuad(pIn0, pIn1, pOut1, pOut0, TIRE, 0.08, 1, wheelCenter);
                addTri([xOut, cy, cz], pOut0, pOut1, TIRE, 0.08, 1, wheelCenter);
            }
            function wheelPt(x, r, a) {
                return [x, cy + Math.cos(a) * r, cz + Math.sin(a) * r];
            }
            var xRim = xOut + side * 0.006;
            var xSpoke = xOut + side * 0.010;
            // Fondo oscuro de la llanta.
            for (var r0 = 0; r0 < segments; r0++) {
                var ra0 = (r0 / segments) * Math.PI * 2;
                var ra1 = ((r0 + 1) / segments) * Math.PI * 2;
                addTri([xRim, cy, cz], wheelPt(xRim, 0.245, ra0), wheelPt(xRim, 0.245, ra1), RIM_DARK, 0.12, 1, wheelCenter);
            }
            // Aro exterior plateado.
            for (var r1 = 0; r1 < segments; r1++) {
                var rb0 = (r1 / segments) * Math.PI * 2;
                var rb1 = ((r1 + 1) / segments) * Math.PI * 2;
                addQuad(
                    wheelPt(xSpoke, 0.205, rb0),
                    wheelPt(xSpoke, 0.205, rb1),
                    wheelPt(xSpoke, 0.250, rb1),
                    wheelPt(xSpoke, 0.250, rb0),
                    RIM, 0.85, 1, wheelCenter
                );
            }
            // Cinco radios.
            for (var sp = 0; sp < 5; sp++) {
                var sc = sp * Math.PI * 2 / 5 + 0.32;
                addQuad(
                    wheelPt(xSpoke, 0.060, sc - 0.20),
                    wheelPt(xSpoke, 0.060, sc + 0.20),
                    wheelPt(xSpoke, 0.210, sc + 0.115),
                    wheelPt(xSpoke, 0.210, sc - 0.115),
                    RIM, 0.95, 1, wheelCenter
                );
            }
            // Tapón central.
            for (var h = 0; h < segments; h++) {
                var ha0 = (h / segments) * Math.PI * 2;
                var ha1 = ((h + 1) / segments) * Math.PI * 2;
                addTri([xSpoke, cy, cz], wheelPt(xSpoke, 0.062, ha0), wheelPt(xSpoke, 0.062, ha1), RIM, 0.9, 1, wheelCenter);
            }
        }

        addWheel(0.84, -1.24, 0.37, 1);
        addWheel(0.84, 1.30, 0.37, 1);
        addWheel(-0.84, -1.24, 0.37, -1);
        addWheel(-0.84, 1.30, 0.37, -1);

        var carInside = [0, 0, 0.64];

        // Detalles traseros: pilotos envolventes, paragolpes, matrícula y tirador.
        bodyPatch(-2.132, -1.99, -0.06 * Math.PI, 0.32 * Math.PI, TAIL, 0.4, 1, 0.024, 1);
        bodyPatch(-2.132, -1.99, -0.06 * Math.PI, 0.32 * Math.PI, TAIL, 0.4, 1, 0.024, -1);
        bodyPatch(-2.127, -2.045, 0.02 * Math.PI, 0.25 * Math.PI, TAIL_CORE, 0.9, 1, 0.034, 1);
        bodyPatch(-2.127, -2.045, 0.02 * Math.PI, 0.25 * Math.PI, TAIL_CORE, 0.9, 1, 0.034, -1);
        // Pilotos en el plano del portón (visibles desde atrás).
        addQuad([0.22, -2.148, 0.63], [0.45, -2.148, 0.63], [0.45, -2.148, 0.795], [0.22, -2.148, 0.795], TAIL, 0.4, 1, carInside);
        addQuad([-0.22, -2.148, 0.63], [-0.45, -2.148, 0.63], [-0.45, -2.148, 0.795], [-0.22, -2.148, 0.795], TAIL, 0.4, 1, carInside);
        addQuad([0.26, -2.154, 0.675], [0.42, -2.154, 0.675], [0.42, -2.154, 0.765], [0.26, -2.154, 0.765], TAIL_CORE, 0.9, 1, carInside);
        addQuad([-0.26, -2.154, 0.675], [-0.42, -2.154, 0.675], [-0.42, -2.154, 0.765], [-0.26, -2.154, 0.765], TAIL_CORE, 0.9, 1, carInside);
        bodyPatch(-2.13, -1.98, -0.44 * Math.PI, -0.10 * Math.PI, BODY_DARK, 0.12, 1, 0.010, 1);
        bodyPatch(-2.13, -1.98, -0.44 * Math.PI, -0.10 * Math.PI, BODY_DARK, 0.12, 1, 0.010, -1);
        addQuad([-0.20, -2.152, 0.61], [0.20, -2.152, 0.61], [0.20, -2.152, 0.735], [-0.20, -2.152, 0.735], PLATE, 0.3, 1, carInside);
        addQuad([-0.22, -2.152, 0.775], [0.22, -2.152, 0.775], [0.22, -2.152, 0.815], [-0.22, -2.152, 0.815], BODY_DARK, 0.25, 1, carInside);

        // Detalles delanteros: faros en las esquinas, parrilla y toma de aire.
        bodyPatch(2.00, 2.145, 0.05 * Math.PI, 0.33 * Math.PI, HEAD, 1.0, 1, 0.024, 1);
        bodyPatch(2.00, 2.145, 0.05 * Math.PI, 0.33 * Math.PI, HEAD, 1.0, 1, 0.024, -1);
        // Faros en el plano de la parrilla (visibles desde delante).
        addQuad([0.18, 2.166, 0.575], [0.41, 2.166, 0.575], [0.41, 2.166, 0.66], [0.18, 2.166, 0.66], HEAD, 1.0, 1, carInside);
        addQuad([-0.18, 2.166, 0.575], [-0.41, 2.166, 0.575], [-0.41, 2.166, 0.66], [-0.18, 2.166, 0.66], HEAD, 1.0, 1, carInside);
        bodyPatch(2.09, 2.155, -0.34 * Math.PI, -0.08 * Math.PI, BODY_DARK, 0.15, 1, 0.016, 1);
        bodyPatch(2.09, 2.155, -0.34 * Math.PI, -0.08 * Math.PI, BODY_DARK, 0.15, 1, 0.016, -1);
        addQuad([-0.24, 2.172, 0.555], [0.24, 2.172, 0.555], [0.22, 2.172, 0.62], [-0.22, 2.172, 0.62], BODY_DARK, 0.3, 1, carInside);

        // Retrovisores naranjas y alerón trasero negro.
        addBox(0.97, 0.92, 1.02, 0.16, 0.10, 0.075, BODY, 0.55, 1);
        addBox(-0.97, 0.92, 1.02, 0.16, 0.10, 0.075, BODY, 0.55, 1);
        addBox(0, -1.50, 1.385, 1.05, 0.20, 0.045, ROOF, 1.15, 1);

        return {
            positions: positions,
            normals: normals,
            colors: colors,
            props: props,
            shadowCount: shadowCount,
            totalCount: positions.length / 3
        };
    }

    // Utilidades WebGL compartidas por los marcadores 3D (coche y peatón).
    function compileGLShader(gl, type, source, errorMessage) {
        var shader = gl.createShader(type);
        gl.shaderSource(shader, source);
        gl.compileShader(shader);
        if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
            throw new Error(gl.getShaderInfoLog(shader) || errorMessage);
        }
        return shader;
    }

    function linkGLProgram(gl, vertexSource, fragmentSource, errorMessage) {
        var vertexShader = compileGLShader(gl, gl.VERTEX_SHADER, vertexSource, errorMessage);
        var fragmentShader = compileGLShader(gl, gl.FRAGMENT_SHADER, fragmentSource, errorMessage);
        var program = gl.createProgram();
        gl.attachShader(program, vertexShader);
        gl.attachShader(program, fragmentShader);
        gl.linkProgram(program);
        gl.deleteShader(vertexShader);
        gl.deleteShader(fragmentShader);
        if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
            throw new Error(gl.getProgramInfoLog(program) || errorMessage);
        }
        return program;
    }

    function makeGLBuffer(gl, data) {
        var buffer = gl.createBuffer();
        gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
        gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
        return buffer;
    }

    function bindGLAttribute(gl, buffer, location, size) {
        if (location < 0) return;
        gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
        gl.enableVertexAttribArray(location);
        gl.vertexAttribPointer(location, size, gl.FLOAT, false, 0, 0);
    }

    function initCar3DGL(gl) {
        if (car3d.ready || car3d.failed) {
            apply3DMarkerVisibility();
            return;
        }
        try {
            var vertexSource =
                'attribute vec3 a_pos;' +
                'attribute vec3 a_normal;' +
                'attribute vec3 a_color;' +
                'attribute vec2 a_props;' +
                'uniform mat4 u_matrix;' +
                'uniform vec3 u_translate;' +
                'uniform float u_scale;' +
                'uniform float u_cos;' +
                'uniform float u_sin;' +
                'uniform vec3 u_depth;' +
                'varying vec3 v_normal;' +
                'varying vec3 v_color;' +
                'varying vec2 v_props;' +
                'void main() {' +
                '  vec2 p = a_pos.xy;' +
                '  vec2 r = vec2(p.x * u_cos + p.y * u_sin, p.x * u_sin - p.y * u_cos);' +
                '  vec3 world = vec3(r.x * u_scale + u_translate.x, r.y * u_scale + u_translate.y, u_translate.z + a_pos.z * u_scale);' +
                '  gl_Position = u_matrix * vec4(world, 1.0);' +
                // Profundidad propia del coche: el rango de la cámara del mapa
                // es demasiado amplio para distinguir sus piezas cercanas.
                '  float carDepth = dot(a_pos, u_depth) / 3.2;' +
                '  gl_Position.z = -carDepth * gl_Position.w;' +
                '  v_normal = a_normal;' +
                '  v_color = a_color;' +
                '  v_props = a_props;' +
                '}';
            var fragmentSource =
                'precision mediump float;' +
                'varying vec3 v_normal;' +
                'varying vec3 v_color;' +
                'varying vec2 v_props;' +
                'void main() {' +
                '  vec3 n = normalize(v_normal);' +
                '  vec3 L = normalize(vec3(-0.42, -0.58, 0.78));' +
                '  vec3 V = normalize(vec3(0.0, -1.0, 0.62));' +
                '  vec3 H = normalize(L + V);' +
                '  float diff = max(dot(n, L), 0.0);' +
                '  float spec = pow(max(dot(n, H), 0.0), 44.0) * v_props.x;' +
                '  vec3 lit = v_color * (0.52 + 0.74 * diff) + vec3(1.0, 0.99, 0.96) * spec;' +
                '  gl_FragColor = vec4(lit, v_props.y);' +
                '}';

            var program = linkGLProgram(gl, vertexSource, fragmentSource, 'Programa del coche 3D inválido');
            car3d.program = program;
            car3d.attrPos = gl.getAttribLocation(program, 'a_pos');
            car3d.attrNormal = gl.getAttribLocation(program, 'a_normal');
            car3d.attrColor = gl.getAttribLocation(program, 'a_color');
            car3d.attrProps = gl.getAttribLocation(program, 'a_props');
            car3d.uniformMatrix = gl.getUniformLocation(program, 'u_matrix');
            car3d.uniformTranslate = gl.getUniformLocation(program, 'u_translate');
            car3d.uniformScale = gl.getUniformLocation(program, 'u_scale');
            car3d.uniformCos = gl.getUniformLocation(program, 'u_cos');
            car3d.uniformSin = gl.getUniformLocation(program, 'u_sin');
            car3d.uniformDepth = gl.getUniformLocation(program, 'u_depth');

            var mesh = createCarMeshData();
            car3d.posBuffer = makeGLBuffer(gl, new Float32Array(mesh.positions));
            car3d.normalBuffer = makeGLBuffer(gl, new Float32Array(mesh.normals));
            car3d.colorBuffer = makeGLBuffer(gl, new Float32Array(mesh.colors));
            car3d.propsBuffer = makeGLBuffer(gl, new Float32Array(mesh.props));
            car3d.shadowCount = mesh.shadowCount;
            car3d.totalCount = mesh.totalCount;
            car3d.ready = true;
        } catch (error) {
            car3d.failed = true;
            console.warn('No se pudo crear el coche 3D', error);
        }
        apply3DMarkerVisibility();
    }

    function markerHeadingDegrees() {
        if (smoothFollow.active) return smoothFollow.heading || 0;
        if (lastLocation && isValidHeading(lastLocation.heading)) return lastLocation.heading;
        return 0;
    }

    function renderCar3D(gl, frame) {
        if (!car3d.ready || locationMarkerStyle !== 'car' || !lastLocation) return;
        try {
            var mat = extractProjectionMatrix(frame);
            if (!mat) return;
            var heading = markerHeadingDegrees();
            var rad = heading * Math.PI / 180;
            var groundElevation = 0;
            try {
                if (typeof map.queryTerrainElevation === 'function') {
                    var queriedElevation = map.queryTerrainElevation(
                        [lastLocation.longitude, lastLocation.latitude]
                    );
                    if (isValidCoordinate(queriedElevation)) groundElevation = queriedElevation;
                }
            } catch (error) {
                console.warn('No se pudo consultar la elevación del coche', error);
            }
            var merc = maplibregl.MercatorCoordinate.fromLngLat(
                [lastLocation.longitude, lastLocation.latitude],
                groundElevation
            );
            var latRad = lastLocation.latitude * Math.PI / 180;
            var metersPerPx = 40075016.686 * Math.cos(latRad) /
                (512 * Math.pow(2, map.getZoom()));
            var desiredWidthPx = navigationMode ? 74 : 58;
            var visualFactor = (desiredWidthPx * metersPerPx) / 1.86;
            var scale = merc.meterInMercatorCoordinateUnits() * visualFactor;

            gl.useProgram(car3d.program);
            bindGLAttribute(gl, car3d.posBuffer, car3d.attrPos, 3);
            bindGLAttribute(gl, car3d.normalBuffer, car3d.attrNormal, 3);
            bindGLAttribute(gl, car3d.colorBuffer, car3d.attrColor, 3);
            bindGLAttribute(gl, car3d.propsBuffer, car3d.attrProps, 2);
            gl.uniformMatrix4fv(car3d.uniformMatrix, false, mat);
            gl.uniform3f(car3d.uniformTranslate, merc.x, merc.y, merc.z);
            gl.uniform1f(car3d.uniformScale, scale);
            gl.uniform1f(car3d.uniformCos, Math.cos(rad));
            gl.uniform1f(car3d.uniformSin, Math.sin(rad));
            var bearing = map && map.getBearing ? map.getBearing() : 0;
            var pitchRad = (map && map.getPitch ? map.getPitch() : 0) * Math.PI / 180;
            var relRad = (((heading - bearing) % 360 + 360) % 360) * Math.PI / 180;
            var sinPitch = Math.sin(pitchRad);
            gl.uniform3f(
                car3d.uniformDepth,
                Math.sin(relRad) * sinPitch,
                -Math.cos(relRad) * sinPitch,
                Math.cos(pitchRad)
            );

            // Sombra de contacto sin profundidad; luego el coche opaco con
            // prueba de profundidad para resolver la oclusión en cualquier vista.
            gl.disable(gl.DEPTH_TEST);
            gl.disable(gl.CULL_FACE);
            gl.enable(gl.BLEND);
            gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
            gl.depthMask(false);
            gl.drawArrays(gl.TRIANGLES, 0, car3d.shadowCount);
            gl.depthMask(true);
            gl.disable(gl.BLEND);
            gl.clearDepth(1);
            gl.clear(gl.DEPTH_BUFFER_BIT);
            gl.enable(gl.DEPTH_TEST);
            gl.depthFunc(gl.LEQUAL);
            gl.depthRange(0, 1);
            gl.drawArrays(
                gl.TRIANGLES,
                car3d.shadowCount,
                car3d.totalCount - car3d.shadowCount
            );
            gl.disable(gl.DEPTH_TEST);
        } catch (error) {
            car3d.failed = true;
            apply3DMarkerVisibility();
            console.warn('No se pudo dibujar el coche 3D', error);
        }
    }

    function apply3DMarkerVisibility() {
        var carShow = car3d.ready && !car3d.failed && locationMarkerStyle === 'car';
        var walkerShow = walker3d.ready && !walker3d.failed && isWalker3DStyle();
        var show = carShow || walkerShow;
        try {
            document.body.classList.toggle('nv-car3d', carShow);
            document.body.classList.toggle('nv-walker3d', walkerShow);
        } catch (error) {
            console.warn('No se pudo cambiar el marcador 3D', error);
        }
        if (userMarker) {
            try {
                var markerEl = userMarker.getElement();
                if (markerEl && markerEl.style) {
                    markerEl.style.opacity = show ? '0' : '';
                    markerEl.style.visibility = show ? 'hidden' : '';
                }
            } catch (error) {
                console.warn('No se pudo ocultar el marcador 2D', error);
            }
        }
        syncWalker3DAnimation();
        if (map && (show || car3d.ready || walker3d.ready) && typeof map.triggerRepaint === 'function') {
            try {
                map.triggerRepaint();
            } catch (error) {
                console.warn('No se pudo redibujar el marcador 3D', error);
            }
        }
    }

    function ensureCar3DLayer() {
        if (!map || car3d.failed || map.getLayer(CAR_LAYER_ID)) return;
        try {
            map.addLayer({
                id: CAR_LAYER_ID,
                type: 'custom',
                renderingMode: '3d',
                onAdd: function (mapInstance, gl) {
                    initCar3DGL(gl);
                },
                render: function (gl, matrix) {
                    renderCar3D(gl, matrix);
                }
            });
        } catch (error) {
            car3d.failed = true;
            console.warn('No se pudo añadir el coche 3D', error);
            apply3DMarkerVisibility();
        }
    }

    function walker3DVisible() {
        return walker3d.ready && !walker3d.failed && isWalker3DStyle();
    }

    function walkerIsMoving() {
        return !!lastLocation && lastLocation.speed > 0.2;
    }

    function syncWalker3DAnimation() {
        var active = walker3DVisible() && walkerIsMoving();
        if (active) {
            if (walkerAnim.frameId === null) {
                walkerAnim.lastTime = (typeof performance !== 'undefined' && performance.now)
                    ? performance.now()
                    : Date.now();
                walkerAnim.frameId = window.requestAnimationFrame(walkerAnimStep);
            }
            return;
        }
        if (walkerAnim.frameId !== null) {
            window.cancelAnimationFrame(walkerAnim.frameId);
            walkerAnim.frameId = null;
        }
        walkerAnim.blend = 0;
    }

    function walkerAnimStep(now) {
        walkerAnim.frameId = null;
        if (!walker3DVisible() || !walkerIsMoving()) {
            walkerAnim.blend = 0;
            if (map && typeof map.triggerRepaint === 'function') map.triggerRepaint();
            return;
        }
        var dt = Math.max(0, Math.min(0.05, (now - walkerAnim.lastTime) / 1000));
        walkerAnim.lastTime = now;
        var speed = lastLocation.speed || 0;
        var cadence = 0.86 + Math.min(1.4, Math.max(0, speed)) * 0.04;
        walkerAnim.phase += dt * Math.PI * 2 * cadence;
        if (walkerAnim.phase > Math.PI * 2000) walkerAnim.phase -= Math.PI * 2000;
        walkerAnim.blend += (1 - walkerAnim.blend) * Math.min(1, dt * 10);
        if (map && typeof map.triggerRepaint === 'function') map.triggerRepaint();
        walkerAnim.frameId = window.requestAnimationFrame(walkerAnimStep);
    }

    function createWalkerMeshData() {
        var positions = [];
        var normals = [];
        var colors = [];
        var props = [];
        var shadowCount = 0;
        var CHARCOAL = [0.12, 0.14, 0.18];
        var CHARCOAL_DARK = [0.075, 0.09, 0.12];
        var PACK = [0.86, 0.42, 0.15];
        var PACK_DARK = [0.60, 0.27, 0.09];

        function sub(a, b) {
            return [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
        }
        function add(a, b) {
            return [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
        }
        function scale(a, s) {
            return [a[0] * s, a[1] * s, a[2] * s];
        }
        function cross(a, b) {
            return [
                a[1] * b[2] - a[2] * b[1],
                a[2] * b[0] - a[0] * b[2],
                a[0] * b[1] - a[1] * b[0]
            ];
        }
        function normalize(a) {
            var len = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) || 1;
            return [a[0] / len, a[1] / len, a[2] / len];
        }
        function pushVertex(p, n, color, spec, opacity) {
            positions.push(p[0], p[1], p[2]);
            normals.push(n[0], n[1], n[2]);
            colors.push(color[0], color[1], color[2]);
            props.push(spec, opacity);
        }
        function pushTri(p0, n0, p1, n1, p2, n2, color, spec, opacity) {
            pushVertex(p0, n0, color, spec, opacity);
            pushVertex(p1, n1, color, spec, opacity);
            pushVertex(p2, n2, color, spec, opacity);
        }

        // Sombra de contacto.
        var shadowSegments = 20;
        for (var s = 0; s < shadowSegments; s++) {
            var sa0 = (s / shadowSegments) * Math.PI * 2;
            var sa1 = ((s + 1) / shadowSegments) * Math.PI * 2;
            var sp0 = [Math.cos(sa0) * 0.42, Math.sin(sa0) * 0.52, 0.02];
            var sp1 = [Math.cos(sa1) * 0.42, Math.sin(sa1) * 0.52, 0.02];
            pushVertex([0, 0, 0.02], [0, 0, 1], [0, 0, 0], 0, 0.34);
            pushVertex(sp0, [0, 0, 1], [0, 0, 0], 0, 0.34);
            pushVertex(sp1, [0, 0, 1], [0, 0, 0], 0, 0.34);
        }
        shadowCount = positions.length / 3;

        function addSphere(center, rx, ry, rz, color, spec) {
            var latSeg = 7;
            var lonSeg = 12;
            function pt(lat, lon) {
                var cl = Math.cos(lat);
                var sl = Math.sin(lat);
                var ux = cl * Math.cos(lon);
                var uy = cl * Math.sin(lon);
                var uz = sl;
                return {
                    p: [center[0] + ux * rx, center[1] + uy * ry, center[2] + uz * rz],
                    n: normalize([ux / rx, uy / ry, uz / rz])
                };
            }
            for (var i = 0; i < latSeg; i++) {
                var lat0 = -Math.PI / 2 + Math.PI * i / latSeg;
                var lat1 = -Math.PI / 2 + Math.PI * (i + 1) / latSeg;
                for (var j = 0; j < lonSeg; j++) {
                    var lon0 = Math.PI * 2 * j / lonSeg;
                    var lon1 = Math.PI * 2 * (j + 1) / lonSeg;
                    var A = pt(lat0, lon0);
                    var B = pt(lat0, lon1);
                    var C = pt(lat1, lon1);
                    var D = pt(lat1, lon0);
                    pushTri(A.p, A.n, C.p, C.n, B.p, B.n, color, spec, 1);
                    pushTri(A.p, A.n, D.p, D.n, C.p, C.n, color, spec, 1);
                }
            }
        }

        function addCapsule(a, b, r, color, spec) {
            var axis = normalize(sub(b, a));
            var ref = Math.abs(axis[2]) < 0.85 ? [0, 0, 1] : [1, 0, 0];
            var u = normalize(cross(axis, ref));
            var v = cross(axis, u);
            var radial = 10;
            var capSeg = 3;
            var rings = [];
            for (var i = 0; i <= capSeg; i++) {
                var phi = (i / capSeg) * Math.PI / 2;
                rings.push({
                    c: add(a, scale(axis, -r * Math.cos(phi))),
                    rr: r * Math.sin(phi),
                    nb: scale(axis, -Math.cos(phi)),
                    nd: Math.sin(phi)
                });
            }
            for (var i2 = 0; i2 <= capSeg; i2++) {
                var phi2 = (i2 / capSeg) * Math.PI / 2;
                rings.push({
                    c: add(b, scale(axis, r * Math.sin(phi2))),
                    rr: r * Math.cos(phi2),
                    nb: scale(axis, Math.sin(phi2)),
                    nd: Math.cos(phi2)
                });
            }
            for (var k = 0; k < rings.length - 1; k++) {
                var r0 = rings[k];
                var r1 = rings[k + 1];
                for (var j = 0; j < radial; j++) {
                    var a0 = Math.PI * 2 * j / radial;
                    var a1 = Math.PI * 2 * (j + 1) / radial;
                    var d0 = add(scale(u, Math.cos(a0)), scale(v, Math.sin(a0)));
                    var d1 = add(scale(u, Math.cos(a1)), scale(v, Math.sin(a1)));
                    var p00 = add(r0.c, scale(d0, r0.rr));
                    var p10 = add(r0.c, scale(d1, r0.rr));
                    var p01 = add(r1.c, scale(d0, r1.rr));
                    var p11 = add(r1.c, scale(d1, r1.rr));
                    var n00 = normalize(add(r0.nb, scale(d0, r0.nd)));
                    var n10 = normalize(add(r0.nb, scale(d1, r0.nd)));
                    var n01 = normalize(add(r1.nb, scale(d0, r1.nd)));
                    var n11 = normalize(add(r1.nb, scale(d1, r1.nd)));
                    pushTri(p00, n00, p10, n10, p11, n11, color, spec, 1);
                    pushTri(p00, n00, p11, n11, p01, n01, color, spec, 1);
                }
            }
        }

        var parts = {};
        function partStart() {
            return positions.length / 3;
        }
        function partEnd(name, start) {
            parts[name] = { start: start, count: positions.length / 3 - start };
        }

        // Torso estilizado, cuello y cabeza redonda como el pictograma.
        var start = partStart();
        addCapsule([0, 0.02, 0.94], [0, 0.055, 1.43], 0.14, CHARCOAL, 0.2);
        addCapsule([0, 0.05, 1.47], [0, 0.045, 1.59], 0.075, CHARCOAL, 0.16);
        addSphere([0, 0.045, 1.70], 0.16, 0.16, 0.165, CHARCOAL, 0.2);
        partEnd('torso', start);

        // Brazo con codo ligeramente flexionado (origen en el hombro).
        start = partStart();
        addCapsule([0, 0, 0], [0, 0.02, -0.28], 0.05, CHARCOAL, 0.18);
        addCapsule([0, 0.02, -0.28], [0, 0.115, -0.50], 0.044, CHARCOAL, 0.18);
        addSphere([0, 0.125, -0.54], 0.054, 0.054, 0.054, CHARCOAL, 0.16);
        partEnd('arm', start);

        // Muslo (origen en la cadera).
        start = partStart();
        addCapsule([0, 0, 0], [0, 0, -0.43], 0.064, CHARCOAL, 0.18);
        partEnd('thigh', start);

        // Pierna (origen en la rodilla).
        start = partStart();
        addCapsule([0, 0, 0], [0, 0, -0.42], 0.052, CHARCOAL, 0.16);
        partEnd('shin', start);

        // Pie (origen en el tobillo).
        start = partStart();
        addCapsule([0, -0.04, -0.015], [0, 0.14, -0.02], 0.05, CHARCOAL_DARK, 0.12);
        partEnd('foot', start);

        // Mochila de senderismo (detrás del torso).
        start = partStart();
        addSphere([0, -0.21, 1.30], 0.145, 0.115, 0.22, PACK, 0.12);
        addCapsule([-0.09, -0.21, 1.52], [0.09, -0.21, 1.52], 0.045, PACK_DARK, 0.1);
        partEnd('pack', start);

        // Gorra de senderismo.
        start = partStart();
        addSphere([0, 0.045, 1.815], 0.165, 0.165, 0.045, CHARCOAL_DARK, 0.16);
        addSphere([0, 0.195, 1.815], 0.155, 0.13, 0.025, CHARCOAL, 0.14);
        partEnd('cap', start);

        return {
            positions: positions,
            normals: normals,
            colors: colors,
            props: props,
            shadowCount: shadowCount,
            parts: parts
        };
    }

    function initWalker3DGL(gl) {
        if (walker3d.ready || walker3d.failed) {
            apply3DMarkerVisibility();
            return;
        }
        try {
            var vertexSource =
                'attribute vec3 a_pos;' +
                'attribute vec3 a_normal;' +
                'attribute vec3 a_color;' +
                'attribute vec2 a_props;' +
                'uniform mat4 u_matrix;' +
                'uniform vec3 u_translate;' +
                'uniform float u_scale;' +
                'uniform float u_cos;' +
                'uniform float u_sin;' +
                'uniform float u_rot;' +
                'uniform vec3 u_offset;' +
                'varying vec3 v_normal;' +
                'varying vec3 v_color;' +
                'varying vec2 v_props;' +
                'void main() {' +
                '  float cr = cos(u_rot);' +
                '  float sr = sin(u_rot);' +
                '  vec3 q = vec3(a_pos.x, a_pos.y * cr - a_pos.z * sr, a_pos.y * sr + a_pos.z * cr) + u_offset;' +
                '  vec2 r = vec2(q.x * u_cos + q.y * u_sin, q.x * u_sin - q.y * u_cos);' +
                '  vec3 world = vec3(r.x * u_scale + u_translate.x, r.y * u_scale + u_translate.y, u_translate.z + q.z * u_scale);' +
                '  gl_Position = u_matrix * vec4(world, 1.0);' +
                '  v_normal = vec3(a_normal.x, a_normal.y * cr - a_normal.z * sr, a_normal.y * sr + a_normal.z * cr);' +
                '  v_color = a_color;' +
                '  v_props = a_props;' +
                '}';
            var fragmentSource =
                'precision mediump float;' +
                'varying vec3 v_normal;' +
                'varying vec3 v_color;' +
                'varying vec2 v_props;' +
                'void main() {' +
                '  vec3 n = normalize(v_normal);' +
                '  vec3 L = normalize(vec3(0.45, -0.30, 0.84));' +
                '  vec3 V = normalize(vec3(0.78, 0.0, 0.62));' +
                '  vec3 H = normalize(L + V);' +
                '  float diff = max(dot(n, L), 0.0);' +
                '  float spec = pow(max(dot(n, H), 0.0), 26.0) * v_props.x;' +
                '  vec3 lit = v_color * (0.5 + 0.75 * diff) + vec3(1.0, 0.98, 0.94) * spec * 0.6;' +
                '  gl_FragColor = vec4(lit, v_props.y);' +
                '}';

            var program = linkGLProgram(gl, vertexSource, fragmentSource, 'Programa del peatón 3D inválido');
            walker3d.program = program;
            walker3d.attrPos = gl.getAttribLocation(program, 'a_pos');
            walker3d.attrNormal = gl.getAttribLocation(program, 'a_normal');
            walker3d.attrColor = gl.getAttribLocation(program, 'a_color');
            walker3d.attrProps = gl.getAttribLocation(program, 'a_props');
            walker3d.uniformMatrix = gl.getUniformLocation(program, 'u_matrix');
            walker3d.uniformTranslate = gl.getUniformLocation(program, 'u_translate');
            walker3d.uniformScale = gl.getUniformLocation(program, 'u_scale');
            walker3d.uniformCos = gl.getUniformLocation(program, 'u_cos');
            walker3d.uniformSin = gl.getUniformLocation(program, 'u_sin');
            walker3d.uniformRot = gl.getUniformLocation(program, 'u_rot');
            walker3d.uniformOffset = gl.getUniformLocation(program, 'u_offset');

            var mesh = createWalkerMeshData();
            walker3d.posBuffer = makeGLBuffer(gl, new Float32Array(mesh.positions));
            walker3d.normalBuffer = makeGLBuffer(gl, new Float32Array(mesh.normals));
            walker3d.colorBuffer = makeGLBuffer(gl, new Float32Array(mesh.colors));
            walker3d.propsBuffer = makeGLBuffer(gl, new Float32Array(mesh.props));
            walker3d.shadowCount = mesh.shadowCount;
            walker3d.parts = mesh.parts;
            walker3d.ready = true;
        } catch (error) {
            walker3d.failed = true;
            console.warn('No se pudo crear el peatón 3D', error);
        }
        apply3DMarkerVisibility();
    }

    var projectionMatrixScratch = new Float32Array(16);

    function extractProjectionMatrix(frame) {
        var rawMatrix = frame;
        if (frame && frame.defaultProjectionData) {
            rawMatrix = frame.defaultProjectionData.mainMatrix ||
                frame.defaultProjectionData.fallbackMatrix ||
                (frame.defaultProjectionData.defaultProjectionData &&
                    frame.defaultProjectionData.defaultProjectionData.mainMatrix);
        }
        if (!rawMatrix || rawMatrix.length < 16) return null;
        for (var mi = 0; mi < 16; mi++) projectionMatrixScratch[mi] = rawMatrix[mi];
        return projectionMatrixScratch;
    }

    function renderWalker3D(gl, frame) {
        if (!walker3d.ready || !walker3d.parts || !isWalker3DStyle() || !lastLocation) return;
        try {
            var mat = extractProjectionMatrix(frame);
            if (!mat) return;
            var bearing = map && map.getBearing ? map.getBearing() : 0;
            var rad = ((90 + bearing) % 360) * Math.PI / 180;
            var merc = maplibregl.MercatorCoordinate.fromLngLat(
                [lastLocation.longitude, lastLocation.latitude],
                0
            );
            var latRad = lastLocation.latitude * Math.PI / 180;
            var metersPerPx = 40075016.686 * Math.cos(latRad) /
                (512 * Math.pow(2, map.getZoom()));
            var desiredHeightPx = navigationMode ? 78 : 54;
            var visualFactor = (desiredHeightPx * metersPerPx) / 1.86;
            var scale = merc.meterInMercatorCoordinateUnits() * visualFactor;

            gl.useProgram(walker3d.program);
            bindGLAttribute(gl, walker3d.posBuffer, walker3d.attrPos, 3);
            bindGLAttribute(gl, walker3d.normalBuffer, walker3d.attrNormal, 3);
            bindGLAttribute(gl, walker3d.colorBuffer, walker3d.attrColor, 3);
            bindGLAttribute(gl, walker3d.propsBuffer, walker3d.attrProps, 2);
            gl.uniformMatrix4fv(walker3d.uniformMatrix, false, mat);
            gl.uniform3f(walker3d.uniformTranslate, merc.x, merc.y, merc.z);
            gl.uniform1f(walker3d.uniformScale, scale);
            gl.uniform1f(walker3d.uniformCos, Math.cos(rad));
            gl.uniform1f(walker3d.uniformSin, Math.sin(rad));

            gl.disable(gl.DEPTH_TEST);
            gl.disable(gl.CULL_FACE);
            gl.enable(gl.BLEND);
            gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
            gl.depthMask(false);
            gl.uniform1f(walker3d.uniformRot, 0);
            gl.uniform3f(walker3d.uniformOffset, 0, 0, 0);
            gl.drawArrays(gl.TRIANGLES, 0, walker3d.shadowCount);
            gl.depthMask(true);
            gl.disable(gl.BLEND);

            function drawPart(name, rot, ox, oy, oz) {
                var part = walker3d.parts[name];
                if (!part) return;
                gl.uniform1f(walker3d.uniformRot, rot);
                gl.uniform3f(walker3d.uniformOffset, ox, oy, oz);
                gl.drawArrays(gl.TRIANGLES, part.start, part.count);
            }

            var phase = walkerAnim.phase;
            var blend = walkerAnim.blend;
            var s = Math.sin(phase);
            var bob = blend * 0.012 * Math.cos(phase * 2);
            var nearHip = 0.42 * s * blend;
            var farHip = -nearHip;
            var nearKnee = blend * (0.10 + 0.55 * Math.max(0, Math.cos(phase)));
            var farKnee = blend * (0.10 + 0.55 * Math.max(0, Math.cos(phase + Math.PI)));
            var nearArm = -0.36 * s * blend;
            var farArm = 0.36 * s * blend;

            function rotatedDown(length, ang) {
                return [length * Math.sin(ang), -length * Math.cos(ang)];
            }
            function drawLeg(sideX, hip, knee) {
                var shin = hip - knee;
                drawPart('thigh', hip, sideX, 0, 0.94 + bob);
                var kd = rotatedDown(0.43, hip);
                var ky = kd[0];
                var kz = 0.94 + bob + kd[1];
                drawPart('shin', shin, sideX, ky, kz);
                var ad = rotatedDown(0.42, shin);
                drawPart('foot', shin * 0.3, sideX, ky + ad[0], kz + ad[1]);
            }

            // Orden pintor: lado lejano, mochila, torso, lado cercano.
            drawLeg(-0.075, farHip, farKnee);
            drawPart('arm', farArm, -0.175, 0.05, 1.42 + bob);
            var hiking = locationMarkerStyle === 'hiking';
            if (hiking) drawPart('pack', 0, 0, 0, bob);
            drawPart('torso', 0, 0, 0, bob);
            if (hiking) drawPart('cap', 0, 0, 0, bob);
            drawLeg(0.075, nearHip, nearKnee);
            drawPart('arm', nearArm, 0.175, 0.05, 1.42 + bob);
        } catch (error) {
            walker3d.failed = true;
            apply3DMarkerVisibility();
            console.warn('No se pudo dibujar el peatón 3D', error);
        }
    }

    function ensureWalker3DLayer() {
        if (!map || walker3d.failed || map.getLayer(WALKER_LAYER_ID)) return;
        try {
            map.addLayer({
                id: WALKER_LAYER_ID,
                type: 'custom',
                renderingMode: '3d',
                onAdd: function (mapInstance, gl) {
                    initWalker3DGL(gl);
                },
                render: function (gl, matrix) {
                    renderWalker3D(gl, matrix);
                }
            });
        } catch (error) {
            walker3d.failed = true;
            console.warn('No se pudo añadir el peatón 3D', error);
            apply3DMarkerVisibility();
        }
    }

    function currentBearing() {
        if (mapOrientation === 'north') return 0;
        if (isValidHeading(navigationBearing)) return navigationBearing;
        if (lastLocation && isMoving() && isValidHeading(lastLocation.heading)) {
            return lastLocation.heading;
        }
        return 0;
    }

    var smoothFollow = {
        frameId: null,
        active: false,
        start: 0,
        duration: 650,
        fromLng: 0,
        fromLat: 0,
        fromBearing: 0,
        fromHeading: 0,
        toLng: 0,
        toLat: 0,
        toBearing: 0,
        toHeading: 0,
        lng: null,
        lat: null,
        heading: 0,
        lastFixAt: 0
    };

    function syncSmoothFollow() {
        if (lastLocation) {
            smoothFollow.lng = lastLocation.longitude;
            smoothFollow.lat = lastLocation.latitude;
            smoothFollow.heading = isValidHeading(lastLocation.heading) ? lastLocation.heading : 0;
        } else {
            smoothFollow.lng = null;
            smoothFollow.lat = null;
            smoothFollow.heading = 0;
        }
    }

    function stopSmoothFollow() {
        if (smoothFollow.frameId !== null) {
            window.cancelAnimationFrame(smoothFollow.frameId);
            smoothFollow.frameId = null;
        }
        smoothFollow.active = false;
    }

    function angleDelta(from, to) {
        return ((to - from + 540) % 360) - 180;
    }

    function desiredFollowBearing() {
        if (navigationMode) return currentBearing();
        if (mapOrientation === 'north') return 0;
        if (lastLocation && isMoving() && isValidHeading(lastLocation.heading)) {
            return lastLocation.heading;
        }
        if (is3D) return 0;
        return map ? map.getBearing() : 0;
    }

    function smoothFollowStep(now) {
        smoothFollow.frameId = null;
        if (!map || !isReady || !follow || !lastLocation || !smoothFollow.active) {
            smoothFollow.active = false;
            return;
        }
        var t = smoothFollow.duration > 0
            ? Math.min(1, Math.max(0, (now - smoothFollow.start) / smoothFollow.duration))
            : 1;
        var lng = smoothFollow.fromLng + (smoothFollow.toLng - smoothFollow.fromLng) * t;
        var lat = smoothFollow.fromLat + (smoothFollow.toLat - smoothFollow.fromLat) * t;
        var bearing = ((smoothFollow.fromBearing + angleDelta(smoothFollow.fromBearing, smoothFollow.toBearing) * t) % 360 + 360) % 360;
        var heading = ((smoothFollow.fromHeading + angleDelta(smoothFollow.fromHeading, smoothFollow.toHeading) * t) % 360 + 360) % 360;
        smoothFollow.lng = lng;
        smoothFollow.lat = lat;
        smoothFollow.heading = heading;
        if (userMarker) {
            try {
                userMarker.setLngLat([lng, lat]);
                if (GROUND_ALIGNED_MARKER_STYLES.indexOf(locationMarkerStyle) !== -1) {
                    userMarker.setRotation(heading);
                }
            } catch (error) {
                console.warn('No se pudo mover el marcador', error);
            }
        }
        try {
            if (navigationMode) {
                map.jumpTo({
                    center: [lng, lat],
                    bearing: bearing,
                    zoom: Math.max(map.getZoom(), navigationZoom()),
                    pitch: is3D ? NAV_PITCH : PITCH_2D,
                    padding: {
                        top: NAV_PADDING_TOP,
                        bottom: 0,
                        left: 0,
                        right: 0
                    }
                });
            } else {
                map.jumpTo({
                    center: [lng, lat],
                    bearing: bearing,
                    pitch: is3D ? PITCH_3D : PITCH_2D,
                    padding: ZERO_PADDING
                });
            }
        } catch (error) {
            console.warn('No se pudo seguir la ubicación', error);
        }
        if (t < 1) {
            smoothFollow.frameId = window.requestAnimationFrame(smoothFollowStep);
            return;
        }
        smoothFollow.active = false;
        updateGlobeCentering();
        updateWorldLabelVisibility();
        notifyMapCenter();
        if (!navigationMode) scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
    }

    function startSmoothFollow() {
        if (!map || !isReady || !follow || !lastLocation) return;
        var now = typeof performance !== 'undefined' && performance.now
            ? performance.now()
            : Date.now();
        var toLng = lastLocation.longitude;
        var toLat = lastLocation.latitude;
        var fromLng = smoothFollow.lng === null ? toLng : smoothFollow.lng;
        var fromLat = smoothFollow.lat === null ? toLat : smoothFollow.lat;
        var dLng = (toLng - fromLng) * Math.cos(toLat * Math.PI / 180);
        var dLat = toLat - fromLat;
        var approxMeters = Math.sqrt(dLng * dLng + dLat * dLat) * 111320;
        var elapsed = smoothFollow.lastFixAt > 0 ? now - smoothFollow.lastFixAt : 0;
        var duration = elapsed > 150 ? Math.min(1100, Math.max(320, elapsed)) : 650;
        smoothFollow.lastFixAt = now;
        if (approxMeters > 500) {
            fromLng = toLng;
            fromLat = toLat;
            duration = 260;
        }
        smoothFollow.active = true;
        smoothFollow.start = now;
        smoothFollow.duration = duration;
        smoothFollow.fromLng = fromLng;
        smoothFollow.fromLat = fromLat;
        smoothFollow.toLng = toLng;
        smoothFollow.toLat = toLat;
        smoothFollow.fromBearing = map.getBearing ? map.getBearing() : 0;
        smoothFollow.toBearing = desiredFollowBearing();
        smoothFollow.fromHeading = smoothFollow.heading;
        smoothFollow.toHeading = isValidHeading(lastLocation.heading)
            ? lastLocation.heading
            : smoothFollow.heading;
        if (smoothFollow.frameId === null) {
            smoothFollow.frameId = window.requestAnimationFrame(smoothFollowStep);
        }
    }

    function followCamera(animate) {
        if (!map || !isReady || !follow || !lastLocation) return;
        stopSmoothFollow();
        var options;
        if (navigationMode) {
            options = {
                center: [lastLocation.longitude, lastLocation.latitude],
                zoom: Math.max(map.getZoom(), navigationZoom()),
                bearing: currentBearing(),
                pitch: is3D ? NAV_PITCH : PITCH_2D,
                duration: animate ? 700 : 0,
                essential: true,
                padding: {
                    top: NAV_PADDING_TOP,
                    bottom: 0,
                    left: 0,
                    right: 0
                }
            };
        } else {
            options = {
                center: [lastLocation.longitude, lastLocation.latitude],
                zoom: Math.max(map.getZoom(), FOLLOW_ZOOM),
                pitch: is3D ? PITCH_3D : PITCH_2D,
                duration: animate ? 700 : 0,
                essential: true,
                padding: ZERO_PADDING
            };
            if (mapOrientation === 'north') {
                options.bearing = 0;
            } else if (isMoving() && isValidHeading(lastLocation.heading)) {
                options.bearing = lastLocation.heading;
            } else if (is3D) {
                options.bearing = 0;
            }
        }
        map.easeTo(options);
        syncSmoothFollow();
    }

    function setLocation(latitude, longitude, accuracy, speed, heading, navBearing) {
        if (!isValidCoordinate(latitude) || !isValidCoordinate(longitude)) return;

        var parsedAccuracy = Number(accuracy);
        var parsedSpeed = Number(speed);
        var parsedHeading = Number(heading);
        var parsedNavBearing = navBearing === null || navBearing === undefined
            ? NaN
            : Number(navBearing);

        lastLocation = {
            latitude: latitude,
            longitude: longitude,
            accuracy: Number.isFinite(parsedAccuracy) ? parsedAccuracy : 0,
            speed: Number.isFinite(parsedSpeed) && parsedSpeed > 0 ? parsedSpeed : 0,
            heading: isValidHeading(parsedHeading) ? parsedHeading : 0
        };
        navigationBearing = isValidHeading(parsedNavBearing) ? parsedNavBearing : null;

        if (!map) return;
        ensureUserMarker();
        syncWalker3DAnimation();
        if (navigationMode && routeGeometry && routeGeometry.length > 1) {
            // El avance se calcula una vez por fix, no en cada fotograma de las flechas.
            routeArrowNavProgress = nearestRouteProgress(lastLocation.longitude, lastLocation.latitude);
        }
        updateTurnPulse();
        scheduleExtrasRefresh();
        if (follow && isReady) {
            applyUserMarkerStyle(smoothFollow.heading);
            startSmoothFollow();
            return;
        }
        if (userMarker) userMarker.setLngLat([lastLocation.longitude, lastLocation.latitude]);
        applyUserMarkerStyle();
        syncSmoothFollow();
    }

    function followUser() {
        follow = true;
        callHost('onFollowChanged', true);
        if (!map || !isReady) return;
        if (!lastLocation) {
            stopSmoothFollow();
            syncSmoothFollow();
            map.easeTo({
                center: DEFAULT_CENTER,
                zoom: Math.max(map.getZoom(), DEFAULT_ZOOM),
                pitch: is3D ? PITCH_3D : PITCH_2D,
                bearing: mapOrientation === 'north' ? 0 : (is3D ? DEFAULT_BEARING : 0),
                duration: 700,
                essential: true,
                padding: ZERO_PADDING
            });
            return;
        }
        followCamera(true);
    }

    function applyTerrainState() {
        if (!map || !isReady) return;
        try {
            // El terreno se apaga en navegación para liberar GPU.
            if (is3D && reliefEnabled && !navigationMode) {
                map.setTerrain({
                    source: TERRAIN_SOURCE,
                    exaggeration: terrainExaggeration()
                });
                stabilizeTerrainElevationLookup();
            } else {
                map.setTerrain(null);
            }
        } catch (error) {
            console.warn('No se pudo cambiar el relieve 3D', error);
        }
    }

    function set3D(enabled) {
        is3D = !!enabled;
        if (!map || !isReady) return;

        if (map.getZoom() < GLOBE_CENTER_MAX_ZOOM) {
            globeTiltPending = is3D && !navigationMode;
        } else {
            globeTiltPending = false;
        }

        applyTerrainState();

        map.easeTo({
            pitch: is3D ? PITCH_3D : PITCH_2D,
            bearing: mapOrientation === 'north' ? 0 : map.getBearing(),
            duration: 600,
            essential: true
        });
    }

    function setRelief(enabled) {
        reliefEnabled = !!enabled;
        if (!map || !isReady) return;
        if (map.getLayer(HILLSHADE_LAYER)) {
            map.setLayoutProperty(
                HILLSHADE_LAYER,
                'visibility',
                reliefEnabled && !topoStyleActive && !navigationMode ? 'visible' : 'none'
            );
        }
        applyTerrainState();
    }

    function applyBuildingVisibility() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'fill-extrusion') continue;
            try {
                map.setLayoutProperty(
                    layer.id,
                    'visibility',
                    buildingsEnabled ? 'visible' : 'none'
                );
            } catch (error) {
                console.warn('No se pudo cambiar la visibilidad de ' + layer.id, error);
            }
        }
    }

    function setBuildings(enabled) {
        buildingsEnabled = !!enabled;
        applyBuildingVisibility();
    }

    function resetNorth() {
        if (!map || !isReady) return;
        map.easeTo({
            bearing: 0,
            duration: 500,
            essential: true
        });
    }

    function setMapOrientation(mode) {
        mapOrientation = mode === 'north' ? 'north' : 'heading';
        if (!map || !isReady) return;
        if (follow && lastLocation) {
            followCamera(true);
        } else if (mapOrientation === 'north') {
            resetNorth();
        }
    }

    function zoomMap(method) {
        if (!map || !isReady) return;
        map[method]({ duration: 220 });
    }

    function zoomIn() {
        zoomMap('zoomIn');
    }

    function zoomOut() {
        zoomMap('zoomOut');
    }

    function applyScaleControl() {
        if (!map) return;
        if (scaleControl) {
            map.removeControl(scaleControl);
            scaleControl = null;
        }
        if (!showScaleEnabled || typeof maplibregl.ScaleControl !== 'function') return;
        scaleControl = new maplibregl.ScaleControl({ maxWidth: 110, unit: scaleUnit });
        map.addControl(scaleControl, 'bottom-left');
    }

    function setScale(visible, unit) {
        showScaleEnabled = !!visible;
        scaleUnit = unit === 'imperial' ? 'imperial' : 'metric';
        applyScaleControl();
    }

    function hasViewportPadding() {
        if (!map || typeof map.getPadding !== 'function') return false;
        var padding = map.getPadding();
        return !!(
            padding &&
            (padding.top || padding.bottom || padding.left || padding.right)
        );
    }

    function clearViewportPadding() {
        if (!map || typeof map.setPadding !== 'function' || !hasViewportPadding()) {
            return;
        }
        try {
            map.setPadding(ZERO_PADDING);
        } catch (error) {
            console.warn('No se pudo quitar el margen del mapa', error);
        }
    }

    function restoreGlobeTilt() {
        if (!globeTiltPending || !map || !isReady) return;
        if (map.getZoom() < GLOBE_CENTER_MAX_ZOOM) return;
        if (!is3D || navigationMode) {
            globeTiltPending = false;
            return;
        }
        if (map.isMoving()) return;
        globeTiltPending = false;
        if (map.getPitch() < 0.5) {
            map.easeTo({
                pitch: PITCH_3D,
                duration: 350,
                essential: true
            });
        }
    }

    // En la vista de globo el mapa debe estar plano (sin inclinación) para que
    // la esfera quede siempre centrada en la pantalla. Bloqueamos la inclinación
    // con maxPitch y la restauramos al volver a acercar el mapa.
    function updateGlobeCentering() {
        if (!map || !isReady) return;
        var zoom = map.getZoom();
        if (zoom < GLOBE_CENTER_MAX_ZOOM) {
            if (map.getMaxPitch() > 0.01) {
                try {
                    map.setMaxPitch(0);
                } catch (error) {
                    console.warn('No se pudo bloquear la inclinación del globo', error);
                }
            }
            if (!map.isMoving()) clearViewportPadding();
            globeCenteringActive = true;
            globeTiltPending = is3D && !navigationMode;
            return;
        }
        if (globeCenteringActive) {
            globeCenteringActive = false;
            if (map.getMaxPitch() < MAX_PITCH) {
                try {
                    map.setMaxPitch(MAX_PITCH);
                } catch (error) {
                    console.warn('No se pudo restaurar la inclinación del mapa', error);
                }
            }
        }
        restoreGlobeTilt();
    }

    function ensureDemSource(name) {
        if (map.getSource(name)) return;
        if (offlineMode) {
            map.addSource(name, {
                type: 'raster-dem',
                tiles: [OFFLINE_DEM_TILES],
                tileSize: 512,
                encoding: 'terrarium',
                minzoom: 0,
                maxzoom: offlineDemMaxZoom,
                attribution: '© Mapterhorn'
            });
            return;
        }
        map.addSource(name, {
            type: 'raster-dem',
            url: TERRAIN_URL,
            tileSize: 512,
            encoding: 'terrarium',
            attribution: '© Mapterhorn'
        });
    }

    // MapLibre 5.24.2 consulta la elevación con el zoom fraccionario y no
    // encuentra la tesela de relieve: devuelve 0 y la cámara puede quedar bajo
    // el terreno. Usamos el zoom entero de la tesela para la consulta.
    function stabilizeTerrainElevationLookup() {
        var terrain = map && map.terrain;
        if (!terrain || terrain.__nvZoomLookupFixed) return;

        var getElevation = terrain.getElevationForLngLatZoom;
        if (typeof getElevation === 'function') {
            terrain.getElevationForLngLatZoom = function (lngLat, zoom) {
                var tileZoom = isValidCoordinate(zoom)
                    ? Math.max(0, Math.floor(zoom))
                    : zoom;
                if (offlineMode) {
                    tileZoom = Math.min(tileZoom, offlineDemMaxZoom);
                }
                return getElevation.call(this, lngLat, tileZoom);
            };
        }

        var getMinElevation = terrain.getMinTileElevationForLngLatZoom;
        if (typeof getMinElevation === 'function') {
            terrain.getMinTileElevationForLngLatZoom = function (lngLat, zoom) {
                var tileZoom = isValidCoordinate(zoom)
                    ? Math.max(0, Math.floor(zoom))
                    : zoom;
                if (offlineMode) {
                    tileZoom = Math.min(tileZoom, offlineDemMaxZoom);
                }
                return getMinElevation.call(this, lngLat, tileZoom);
            };
        }

        terrain.__nvZoomLookupFixed = true;
    }

    // Si el relieve de la zona aún no estaba cargado al mover la cámara, la
    // elevación puede quedar en 0 y ocultar el terreno. Reaplicamos la altura
    // cuando llega el dato, sin mover el centro ni el zoom.
    function syncTerrainElevation() {
        if (!map || !isReady || !is3D || !map.terrain || map.isMoving()) return;
        // Durante la navegación la cámara la controla el seguimiento suave.
        if (navigationMode && follow) return;
        var zoom = map.getZoom();
        var ground = map.terrain.getElevationForLngLatZoom(map.getCenter(), zoom);
        if (!isValidCoordinate(ground)) return;
        if (Math.abs(ground - map.transform.elevation) < 0.5) return;
        try {
            var options = {
                center: map.getCenter(),
                zoom: zoom,
                pitch: map.getPitch(),
                bearing: map.getBearing()
            };
            // Solo mantiene al usuario centrado si la cámara lo sigue. Si no,
            // conserva el centro actual (por ejemplo, al ir a una zona descargada).
            if (navigationMode && follow && lastLocation) {
                options.center = [lastLocation.longitude, lastLocation.latitude];
                options.padding = {
                    top: NAV_PADDING_TOP,
                    bottom: 0,
                    left: 0,
                    right: 0
                };
            }
            map.jumpTo(options);
        } catch (error) {
            console.warn('No se pudo ajustar la elevación del terreno', error);
        }
    }

    function scheduleElevationSync(attempts) {
        if (elevationSyncTimerId !== null) return;
        if (navigationMode && follow) return;
        var remaining =
            typeof attempts === 'number' ? attempts : ELEVATION_SYNC_ATTEMPTS;
        if (remaining <= 0) return;
        elevationSyncTimerId = window.setTimeout(function () {
            elevationSyncTimerId = null;
            syncTerrainElevation();
            if (remaining > 1) {
                scheduleElevationSync(remaining - 1);
            }
        }, ELEVATION_SYNC_INTERVAL_MS);
    }

    function terrainExaggeration() {
        return topoStyleActive ? 1.25 : TERRAIN_EXAGGERATION;
    }

    function addTerrain() {
        ensureDemSource(TERRAIN_SOURCE);
        ensureDemSource(HILLSHADE_SOURCE);

        if (!map.getLayer(HILLSHADE_LAYER)) {
            var layers = (map.getStyle() && map.getStyle().layers) || [];
            var beforeLayer = null;
            var i;

            for (i = 0; i < layers.length; i++) {
                if (layers[i].id === 'building-3d' || layers[i].id === 'building') {
                    beforeLayer = layers[i].id;
                    break;
                }
            }
            if (!beforeLayer) {
                for (i = 0; i < layers.length; i++) {
                    if (layers[i].type === 'symbol') {
                        beforeLayer = layers[i].id;
                        break;
                    }
                }
            }

            map.addLayer(
                {
                    id: HILLSHADE_LAYER,
                    type: 'hillshade',
                    source: HILLSHADE_SOURCE,
                    paint: {
                        'hillshade-exaggeration': 0.45,
                        'hillshade-shadow-color': '#5A5D5A',
                        'hillshade-highlight-color': '#ffffff',
                        'hillshade-accent-color': '#A1A5A0',
                        'hillshade-illumination-direction': 315
                    }
                },
                beforeLayer || undefined
            );
        }

        if (map.getLayer(HILLSHADE_LAYER)) {
            map.setLayoutProperty(
                HILLSHADE_LAYER,
                'visibility',
                reliefEnabled && !topoStyleActive && !navigationMode ? 'visible' : 'none'
            );
        }

        applyTerrainState();
        applySkyAndLight();
        applyTopoNightPaint();
    }

    function onMapLoad() {
        if (isReady) return;
        try {
            addTerrain();
        } catch (error) {
            fail(
                'No se pudo activar el relieve Copernicus: ' +
                    (error && error.message ? error.message : error)
            );
            return;
        }

        isReady = true;
        ensureGlobeProjection();
        ensureWorldOverlay();
        refreshStyleState();
        ensureCar3DLayer();
        ensureWalker3DLayer();
        apply3DMarkerVisibility();
        applyScaleControl();
        updateGlobeCentering();
        if (loadTimeoutId !== null) {
            window.clearTimeout(loadTimeoutId);
            loadTimeoutId = null;
        }
        if (lastLocation) {
            updateUserMarker();
            followCamera(false);
        }
        try {
            document.body.classList.add('nv-map-ready');
        } catch (error) {
            console.warn('No se pudo mostrar el mapa', error);
        }
        callHost('onMapReady');
        notifyMapCenter();
        notifyBearing();
        scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
        console.log('NvGps map ready');
    }

    function findFirstSymbolLayerId() {
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            if (layers[i].type === 'symbol') return layers[i].id;
        }
        return null;
    }

    // La ruta debe quedar por encima de los edificios 3D y el hillshade, pero
    // por debajo de las etiquetas. Buscamos la primera etiqueta que va después
    // de la última capa de edificios extruidos.
    function findRouteBeforeLayerId() {
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        var lastExtrusionIndex = -1;
        for (var i = 0; i < layers.length; i++) {
            if (layers[i].type === 'fill-extrusion') lastExtrusionIndex = i;
        }
        if (lastExtrusionIndex >= 0) {
            for (var j = lastExtrusionIndex + 1; j < layers.length; j++) {
                if (layers[j].type === 'symbol') return layers[j].id;
            }
            return null;
        }
        return findFirstSymbolLayerId();
    }

    function ensureRouteLayers() {
        if (!map || !isReady) return;
        if (!map.getSource(ROUTE_SOURCE)) {
            map.addSource(ROUTE_SOURCE, {
                type: 'geojson',
                data: { type: 'FeatureCollection', features: [] }
            });
        }
        var beforeLayer = findRouteBeforeLayerId();
        if (!map.getLayer(ROUTE_CASING_LAYER)) {
            map.addLayer(
                {
                    id: ROUTE_CASING_LAYER,
                    type: 'line',
                    source: ROUTE_SOURCE,
                    layout: { 'line-cap': 'round', 'line-join': 'round' },
                    paint: {
                        'line-color': '#ffffff',
                        'line-opacity': 0.92,
                        'line-width': [
                            'interpolate',
                            ['linear'],
                            ['zoom'],
                            10,
                            7,
                            15,
                            11,
                            19,
                            18
                        ]
                    }
                },
                beforeLayer || undefined
            );
        }
        if (!map.getLayer(ROUTE_LINE_LAYER)) {
            map.addLayer(
                {
                    id: ROUTE_LINE_LAYER,
                    type: 'line',
                    source: ROUTE_SOURCE,
                    layout: { 'line-cap': 'round', 'line-join': 'round' },
                    paint: {
                        'line-color': '#0F8B8D',
                        'line-opacity': 0.95,
                        'line-width': [
                            'interpolate',
                            ['linear'],
                            ['zoom'],
                            10,
                            4,
                            15,
                            7,
                            19,
                            12
                        ]
                    }
                },
                beforeLayer || undefined
            );
        }
        ensureRouteArrowLayer();
    }

    function routeDistanceMeters(a, b) {
        var earthRadius = 6371008.8;
        var lat1 = a[1] * Math.PI / 180;
        var lat2 = b[1] * Math.PI / 180;
        var dLat = lat2 - lat1;
        var dLon = (b[0] - a[0]) * Math.PI / 180;
        var sinLat = Math.sin(dLat / 2);
        var sinLon = Math.sin(dLon / 2);
        var h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2 * earthRadius * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    function routeBearingDegrees(a, b) {
        var lat1 = a[1] * Math.PI / 180;
        var lat2 = b[1] * Math.PI / 180;
        var dLon = (b[0] - a[0]) * Math.PI / 180;
        var y = Math.sin(dLon) * Math.cos(lat2);
        var x = Math.cos(lat1) * Math.sin(lat2) -
            Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        var degrees = Math.atan2(y, x) * 180 / Math.PI;
        return (degrees + 360) % 360;
    }

    function prepareRouteGeometry(coordinates) {
        routeGeometry = [];
        routeCumulative = [0];
        routeTotalMeters = 0;
        for (var i = 0; i < coordinates.length; i++) {
            var point = coordinates[i];
            if (
                !point ||
                !isValidCoordinate(point[0]) ||
                !isValidCoordinate(point[1])
            ) {
                continue;
            }
            if (routeGeometry.length > 0) {
                var previous = routeGeometry[routeGeometry.length - 1];
                if (previous[0] === point[0] && previous[1] === point[1]) continue;
                routeTotalMeters += routeDistanceMeters(previous, point);
                routeCumulative.push(routeTotalMeters);
            }
            routeGeometry.push([point[0], point[1]]);
        }
        if (routeGeometry.length < 2) {
            routeGeometry = null;
            routeCumulative = [];
            routeTotalMeters = 0;
        }
    }

    function pointAlongRoute(distance) {
        if (!routeGeometry || routeGeometry.length < 2 || routeTotalMeters <= 0) return null;
        var target = Math.max(0, Math.min(routeTotalMeters, distance));
        var low = 0;
        var high = routeCumulative.length - 1;
        while (low < high) {
            var mid = (low + high) >> 1;
            if (routeCumulative[mid] < target) low = mid + 1;
            else high = mid;
        }
        var end = Math.max(1, low);
        var start = end - 1;
        var span = routeCumulative[end] - routeCumulative[start];
        var t = span <= 0 ? 0 : (target - routeCumulative[start]) / span;
        var a = routeGeometry[start];
        var b = routeGeometry[end];
        return {
            lon: a[0] + (b[0] - a[0]) * t,
            lat: a[1] + (b[1] - a[1]) * t,
            bearing: routeBearingDegrees(a, b)
        };
    }

    function nearestRouteProgress(longitude, latitude) {
        if (!routeGeometry || routeGeometry.length === 0) return 0;
        var cosLat = Math.cos(latitude * Math.PI / 180);
        var bestIndex = 0;
        var bestDistance = Number.POSITIVE_INFINITY;
        for (var i = 0; i < routeGeometry.length; i++) {
            var dx = (routeGeometry[i][0] - longitude) * cosLat;
            var dy = routeGeometry[i][1] - latitude;
            var distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                bestIndex = i;
            }
        }
        return routeCumulative[bestIndex] || 0;
    }

    function ensureRouteArrowImage() {
        if (!map || map.hasImage(ROUTE_CHEVRON_IMAGE)) return;
        try {
            var size = 36;
            var canvas = document.createElement('canvas');
            canvas.width = size;
            canvas.height = size;
            var ctx = canvas.getContext('2d');
            if (!ctx) return;
            ctx.beginPath();
            ctx.moveTo(18, 4);
            ctx.lineTo(31, 30);
            ctx.lineTo(18, 23);
            ctx.lineTo(5, 30);
            ctx.closePath();
            ctx.fillStyle = '#FFFFFF';
            ctx.strokeStyle = '#0F8B8D';
            ctx.lineWidth = 3;
            ctx.lineJoin = 'round';
            ctx.fill();
            ctx.stroke();
            map.addImage(ROUTE_CHEVRON_IMAGE, ctx.getImageData(0, 0, size, size));
        } catch (error) {
            console.warn('No se pudo crear la flecha de ruta', error);
        }
    }

    function ensureRouteArrowLayer() {
        if (!map || !isReady) return;
        if (!map.getSource(ROUTE_ARROW_SOURCE)) {
            map.addSource(ROUTE_ARROW_SOURCE, {
                type: 'geojson',
                data: { type: 'FeatureCollection', features: [] }
            });
        }
        ensureRouteArrowImage();
        if (!map.getLayer(ROUTE_ARROW_LAYER)) {
            var beforeLayer = findRouteBeforeLayerId();
            try {
                map.addLayer(
                    {
                        id: ROUTE_ARROW_LAYER,
                        type: 'symbol',
                        source: ROUTE_ARROW_SOURCE,
                        layout: {
                            'icon-image': ROUTE_CHEVRON_IMAGE,
                            'icon-size': [
                                'interpolate',
                                ['linear'],
                                ['zoom'],
                                12,
                                0.5,
                                16,
                                0.72,
                                19,
                                0.95
                            ],
                            'icon-rotate': ['get', 'bearing'],
                            'icon-rotation-alignment': 'map',
                            'icon-pitch-alignment': 'map',
                            'icon-allow-overlap': true,
                            'icon-ignore-placement': true,
                            'symbol-placement': 'point'
                        },
                        paint: { 'icon-opacity': 0.98 }
                    },
                    beforeLayer || undefined
                );
            } catch (error) {
                console.warn('No se pudo añadir la flecha animada de ruta', error);
            }
        }
    }

    function updateRouteArrows() {
        if (document.hidden || !routeVisible || !map || !isReady || !routeGeometry || routeGeometry.length < 2) return;
        var source = map.getSource(ROUTE_ARROW_SOURCE);
        if (!source) return;
        var spacing = ROUTE_ARROW_SPACING_METERS;
        var windowStart = 0;
        var windowEnd = routeTotalMeters;
        if (navigationMode && lastLocation) {
            spacing = ROUTE_ARROW_NAV_SPACING_METERS;
            windowStart = Math.max(0, routeArrowNavProgress - 40);
            windowEnd = Math.min(routeTotalMeters, routeArrowNavProgress + ROUTE_NAV_LOOKAHEAD_METERS);
        } else if (routeTotalMeters > spacing * ROUTE_ARROW_MAX_COUNT) {
            spacing = routeTotalMeters / ROUTE_ARROW_MAX_COUNT;
        }
        if (windowEnd - windowStart < 1) return;
        var elapsedSeconds = (Date.now() - routeArrowStartTime) / 1000;
        var offset = (elapsedSeconds * spacing / ROUTE_ARROW_PERIOD_SECONDS) % spacing;
        var features = [];
        for (
            var distance = windowStart + offset;
            distance <= windowEnd && features.length < ROUTE_ARROW_MAX_COUNT;
            distance += spacing
        ) {
            var point = pointAlongRoute(distance);
            if (!point) continue;
            features.push({
                type: 'Feature',
                properties: { bearing: point.bearing },
                geometry: { type: 'Point', coordinates: [point.lon, point.lat] }
            });
        }
        source.setData({ type: 'FeatureCollection', features: features });
    }

    function startRouteArrowAnimation() {
        routeArrowStartTime = Date.now();
        updateRouteArrows();
        if (routeArrowTimerId === null) {
            routeArrowTimerId = window.setInterval(updateRouteArrows, ROUTE_ARROW_INTERVAL_MS);
        }
    }

    function stopRouteArrowAnimation() {
        if (routeArrowTimerId !== null) {
            window.clearInterval(routeArrowTimerId);
            routeArrowTimerId = null;
        }
    }

    function clearRouteTurns() {
        clearDomMarkers(routeTurnMarkers);
        routeTurnPulses = [];
    }

    // Pulso del próximo giro: solo se enciende cuando la maniobra está a
    // menos de TURN_PULSE_METERS por delante del avance actual.
    var TURN_PULSE_METERS = 60;

    function updateTurnPulse() {
        if (!routeTurnPulses.length) return;
        var nearest = -1;
        if (lastLocation && routeGeometry && routeGeometry.length > 1) {
            var userProgress = nearestRouteProgress(lastLocation.longitude, lastLocation.latitude);
            var bestAhead = TURN_PULSE_METERS + 1;
            for (var i = 0; i < routeTurnPulses.length; i++) {
                var ahead = routeTurnPulses[i].progress - userProgress;
                if (ahead < -2 || ahead > TURN_PULSE_METERS) continue;
                if (ahead < bestAhead) {
                    bestAhead = ahead;
                    nearest = i;
                }
            }
        }
        for (var j = 0; j < routeTurnPulses.length; j++) {
            if (j === nearest) routeTurnPulses[j].element.classList.add('nv-turn-marker--imminent');
            else routeTurnPulses[j].element.classList.remove('nv-turn-marker--imminent');
        }
    }

    function routeTurnList(providedTurns) {
        var turns = [];
        if (Array.isArray(providedTurns)) {
            for (var i = 0; i < providedTurns.length && turns.length < 40; i++) {
                var item = providedTurns[i];
                if (!item || !isValidCoordinate(item.lat) || !isValidCoordinate(item.lon)) continue;
                turns.push({
                    lon: item.lon,
                    lat: item.lat,
                    bearing: isValidCoordinate(item.bearing) ? item.bearing : 0
                });
            }
        }
        if (turns.length > 0) return turns;
        if (!routeGeometry || routeGeometry.length < 3) return turns;
        var lastTurnDistance = -1000;
        for (var index = 1; index < routeGeometry.length - 1; index++) {
            var incomingLength = routeCumulative[index] - routeCumulative[index - 1];
            var outgoingLength = routeCumulative[index + 1] - routeCumulative[index];
            if (incomingLength < 3 || outgoingLength < 3) continue;
            var incoming = routeBearingDegrees(routeGeometry[index - 1], routeGeometry[index]);
            var outgoing = routeBearingDegrees(routeGeometry[index], routeGeometry[index + 1]);
            var delta = Math.abs(((outgoing - incoming + 540) % 360) - 180);
            var progress = routeCumulative[index];
            if (
                delta < 28 ||
                progress < 8 ||
                routeTotalMeters - progress < 8 ||
                progress - lastTurnDistance < 25
            ) {
                continue;
            }
            turns.push({
                lon: routeGeometry[index][0],
                lat: routeGeometry[index][1],
                bearing: outgoing
            });
            lastTurnDistance = progress;
            if (turns.length >= 40) break;
        }
        return turns;
    }

    function renderRouteTurns(providedTurns) {
        clearRouteTurns();
        if (!map || !isReady) return;
        var turns = routeTurnList(providedTurns);
        for (var i = 0; i < turns.length; i++) {
            var turn = turns[i];
            var element = document.createElement('div');
            element.className = 'nv-turn-marker';
            element.setAttribute('aria-label', 'Giro');
            var pulse = document.createElement('span');
            pulse.className = 'nv-turn-marker__pulse';
            var badge = document.createElement('span');
            badge.className = 'nv-turn-marker__badge';
            badge.innerHTML =
                '<svg viewBox="0 0 24 24" aria-hidden="true">' +
                '<path d="M12 4 L19 19 L12 15.5 L5 19 Z" fill="#FFFFFF"/>' +
                '</svg>';
            element.appendChild(pulse);
            element.appendChild(badge);
            var marker = new maplibregl.Marker({
                element: element,
                anchor: 'center',
                rotationAlignment: 'map',
                pitchAlignment: 'map'
            })
                .setLngLat([turn.lon, turn.lat])
                .setRotation(turn.bearing)
                .addTo(map);
            routeTurnMarkers.push(marker);
            routeTurnPulses.push({
                element: element,
                progress: nearestRouteProgress(turn.lon, turn.lat)
            });
        }
        updateTurnPulse();
    }

    function showDestination(destination) {
        if (!map || !isReady) return;
        var dest = destination;
        if (typeof dest === 'string') {
            try {
                dest = JSON.parse(dest);
            } catch (error) {
                return;
            }
        }
        if (!dest || !isValidCoordinate(dest.lat) || !isValidCoordinate(dest.lon)) return;
        if (!destinationMarker) {
            var element = document.createElement('div');
            element.className = 'nv-dest-marker';
            element.setAttribute('aria-label', 'Destino');
            if (dest.label) element.setAttribute('title', String(dest.label));
            var pin = document.createElement('span');
            pin.className = 'nv-dest-marker__pin';
            element.appendChild(pin);
            destinationMarker = new maplibregl.Marker({
                element: element,
                anchor: 'bottom'
            });
        }
        destinationMarker.setLngLat([dest.lon, dest.lat]).addTo(map);
    }

    function fitRoute(coordinates) {
        if (!map || !isReady || !coordinates || coordinates.length < 2) return;
        var bounds = new maplibregl.LngLatBounds();
        for (var i = 0; i < coordinates.length; i++) {
            bounds.extend(coordinates[i]);
        }
        map.fitBounds(bounds, {
            padding: ROUTE_FIT_PADDING,
            maxZoom: 16,
            pitch: is3D ? 40 : 0,
            bearing: 0,
            duration: 900,
            essential: true
        });
        if (follow) {
            follow = false;
            stopSmoothFollow();
            callHost('onFollowChanged', false);
        }
    }

    function clearRoute() {
        routeData = null;
        routeVisible = false;
        routeExtras = { cameras: [], speedLimits: [], signals: [] };
        renderRouteExtras();
        if (destinationMarker) {
            destinationMarker.remove();
            destinationMarker = null;
        }
        stopRouteArrowAnimation();
        routeGeometry = null;
        routeCumulative = [];
        routeTotalMeters = 0;
        clearRouteTurns();
        if (!map) return;
        var source = map.getSource(ROUTE_SOURCE);
        if (source) {
            source.setData({ type: 'FeatureCollection', features: [] });
        }
        var arrowSource = map.getSource(ROUTE_ARROW_SOURCE);
        if (arrowSource) {
            arrowSource.setData({ type: 'FeatureCollection', features: [] });
        }
    }

    function showRoute(routeArg, fit) {
        if (!map || !isReady) return;
        if (!routeArg) {
            clearRoute();
            return;
        }
        var parsed = routeArg;
        if (typeof parsed === 'string') {
            try {
                parsed = JSON.parse(parsed);
            } catch (error) {
                console.warn('Ruta no válida', error);
                return;
            }
        }
        var coordinates = parsed && parsed.points;
        if (!coordinates || coordinates.length < 2) {
            clearRoute();
            return;
        }
        ensureRouteLayers();
        var source = map.getSource(ROUTE_SOURCE);
        if (!source) return;
        routeData = {
            type: 'Feature',
            properties: {},
            geometry: { type: 'LineString', coordinates: coordinates }
        };
        source.setData(routeData);
        routeVisible = true;
        prepareRouteGeometry(coordinates);
        routeExtras = {
            cameras: Array.isArray(parsed.cameras) ? parsed.cameras : [],
            speedLimits: Array.isArray(parsed.speedLimits) ? parsed.speedLimits : [],
            signals: Array.isArray(parsed.signals) ? parsed.signals : []
        };
        renderRouteExtras();
        renderRouteTurns(parsed.turns);
        startRouteArrowAnimation();
        if (parsed.destination) showDestination(parsed.destination);
        if (fit) fitRoute(coordinates);
    }

    function startNavigation() {
        setNavigationModeState(true);
        follow = true;
        stopSmoothFollow();
        smoothFollow.lastFixAt = 0;
        syncSmoothFollow();
        callHost('onFollowChanged', true);
        updateWorldLabelVisibility();
        if (!map || !isReady) return;
        if (map.getLayer(HILLSHADE_LAYER)) {
            try {
                // El sombreado del relieve se oculta al navegar para liberar GPU.
                map.setLayoutProperty(HILLSHADE_LAYER, 'visibility', 'none');
            } catch (error) {
                console.warn('No se pudo ocultar el sombreado al navegar', error);
            }
        }
        applyTerrainState();
        if (lastLocation && routeGeometry && routeGeometry.length > 1) {
            routeArrowNavProgress = nearestRouteProgress(lastLocation.longitude, lastLocation.latitude);
        }
        updateTurnPulse();
        ensureRouteLayers();
        updateRouteArrows();
        var center = lastLocation
            ? [lastLocation.longitude, lastLocation.latitude]
            : map.getCenter();
        var options = {
            center: center,
            zoom: navigationZoom(),
            pitch: is3D ? NAV_PITCH : PITCH_2D,
            duration: 800,
            essential: true,
            padding: {
                top: NAV_PADDING_TOP,
                bottom: 0,
                left: 0,
                right: 0
            }
        };
        applyBuildingHeightMode();
        options.bearing = currentBearing();
        map.easeTo(options);
        scheduleExtrasRefresh();
    }

    function stopNavigation() {
        setNavigationModeState(false);
        navigationBearing = null;
        follow = true;
        stopSmoothFollow();
        smoothFollow.lastFixAt = 0;
        syncSmoothFollow();
        callHost('onFollowChanged', true);
        updateWorldLabelVisibility();
        if (!map || !isReady) return;
        if (map.getLayer(HILLSHADE_LAYER)) {
            try {
                map.setLayoutProperty(
                    HILLSHADE_LAYER,
                    'visibility',
                    reliefEnabled && !topoStyleActive && !navigationMode ? 'visible' : 'none'
                );
            } catch (error) {
                console.warn('No se pudo restaurar el sombreado', error);
            }
        }
        applyTerrainState();
        routeArrowNavProgress = 0;
        updateTurnPulse();
        applyBuildingHeightMode();
        var options = {
            center: lastLocation
                ? [lastLocation.longitude, lastLocation.latitude]
                : map.getCenter(),
            zoom: FOLLOW_ZOOM,
            pitch: is3D ? PITCH_3D : PITCH_2D,
            bearing: currentBearing(),
            duration: 700,
            essential: true,
            padding: ZERO_PADDING
        };
        map.easeTo(options);
        scheduleExtrasRefresh();
    }

    function restoreAfterStyleLoad() {
        if (routeData) {
            ensureRouteLayers();
            var source = map.getSource(ROUTE_SOURCE);
            if (source) source.setData(routeData);
            routeVisible = true;
            startRouteArrowAnimation();
        }
        if (zoneSelection) {
            ensureZoneLayers();
            updateZoneCircleGeometry();
        }
        ensureWorldOverlay();
        applyBuildingVisibility();
        refreshStyleState();
    }

    function setTopoMap(enabled) {
        enabled = !!enabled;
        topoMapEnabled = enabled;
        if (!map || !isReady || offlineMode || offlineFallback) return;
        if (topoStyleActive === enabled) return;
        switchBaseStyle();
    }

    function switchBaseStyle() {
        if (!map || !isReady) return;
        var useTopo = topoMapEnabled && !offlineMode && !offlineFallback;
        topoStyleActive = useTopo;
        try {
            map.setStyle(
                offlineMode ? OFFLINE_STYLE_URL : useTopo ? TOPO_STYLE : STYLE_URL,
                { diff: false }
            );
        } catch (error) {
            console.warn('No se pudo cambiar el estilo del mapa', error);
        }
    }

    function setOfflineMode(enabled) {
        enabled = !!enabled;
        if (enabled === offlineMode) return;
        offlineMode = enabled;
        if (!map || !isReady) return;
        switchBaseStyle();
    }

    function destinationPoint(latitude, longitude, bearingDeg, distanceKm) {
        var earthRadiusKm = 6371.0088;
        var latRad = latitude * Math.PI / 180;
        var lonRad = longitude * Math.PI / 180;
        var bearing = bearingDeg * Math.PI / 180;
        var angular = distanceKm / earthRadiusKm;
        var lat2 = Math.asin(
            Math.sin(latRad) * Math.cos(angular) +
                Math.cos(latRad) * Math.sin(angular) * Math.cos(bearing)
        );
        var lon2 =
            lonRad +
            Math.atan2(
                Math.sin(bearing) * Math.sin(angular) * Math.cos(latRad),
                Math.cos(angular) - Math.sin(latRad) * Math.sin(lat2)
            );
        return [lon2 * 180 / Math.PI, lat2 * 180 / Math.PI];
    }

    function buildZoneRing(latitude, longitude, radiusKm) {
        var ring = [];
        var steps = 96;
        for (var i = 0; i <= steps; i++) {
            ring.push(
                destinationPoint(latitude, longitude, (i * 360) / steps, radiusKm)
            );
        }
        return ring;
    }

    function ensureZoneLayers() {
        if (!map || !isReady) return;
        if (!map.getSource(ZONE_SOURCE)) {
            map.addSource(ZONE_SOURCE, {
                type: 'geojson',
                data: { type: 'FeatureCollection', features: [] }
            });
        }
        if (!map.getLayer(ZONE_FILL_LAYER)) {
            map.addLayer({
                id: ZONE_FILL_LAYER,
                type: 'fill',
                source: ZONE_SOURCE,
                paint: { 'fill-color': '#636463', 'fill-opacity': 0.14 }
            });
        }
        if (!map.getLayer(ZONE_LINE_LAYER)) {
            map.addLayer({
                id: ZONE_LINE_LAYER,
                type: 'line',
                source: ZONE_SOURCE,
                paint: { 'line-color': '#2B2B2A', 'line-width': 2.5 }
            });
        }
    }

    function getZonePickPoint() {
        var width = window.innerWidth || 360;
        var height = window.innerHeight || 640;
        var usableHeight = Math.max(
            160,
            height - ZONE_PICK_PADDING.top - ZONE_PICK_PADDING.bottom
        );
        return [width / 2, ZONE_PICK_PADDING.top + usableHeight / 2];
    }

    function getZonePickCenter() {
        if (!map) return null;
        if (zoneSelection && zoneSelection.pickPoint) {
            return map.unproject(zoneSelection.pickPoint);
        }
        return map.getCenter();
    }

    function updateZoneCircleGeometry() {
        if (!map || !isReady || !zoneSelection) return;
        var center = getZonePickCenter();
        if (!center) return;
        var ring = buildZoneRing(center.lat, center.lng, zoneSelection.radiusKm);
        var source = map.getSource(ZONE_SOURCE);
        if (source) {
            source.setData({
                type: 'Feature',
                properties: {},
                geometry: { type: 'Polygon', coordinates: [ring] }
            });
        }
    }

    function scheduleZoneCircleUpdate() {
        if (!zoneSelection || zoneCircleFrameId !== null) return;
        zoneCircleFrameId = window.requestAnimationFrame(function () {
            zoneCircleFrameId = null;
            updateZoneCircleGeometry();
        });
    }

    function fitZoneSelection() {
        if (!map || !isReady || !zoneSelection) return;
        var center = getZonePickCenter();
        if (!center) return;
        var bounds = new maplibregl.LngLatBounds();
        var ring = buildZoneRing(center.lat, center.lng, zoneSelection.radiusKm);
        for (var i = 0; i < ring.length; i++) bounds.extend(ring[i]);
        map.fitBounds(bounds, {
            padding: ZONE_PICK_PADDING,
            maxZoom: 15,
            pitch: 0,
            bearing: 0,
            duration: 550,
            essential: true
        });
        updateZoneCircleGeometry();
    }

    function showZoneSelection(radiusKm) {
        if (!map || !isReady) return;
        var radius = Number(radiusKm);
        if (!isValidCoordinate(radius) || radius <= 0) radius = 5;
        zoneSelection = {
            radiusKm: radius,
            pickPoint: getZonePickPoint()
        };
        if (follow) {
            follow = false;
            stopSmoothFollow();
            callHost('onFollowChanged', false);
        }
        ensureZoneLayers();
        fitZoneSelection();
    }

    function setZoneSelectionRadius(radiusKm) {
        if (!zoneSelection) {
            showZoneSelection(radiusKm);
            return;
        }
        var radius = Number(radiusKm);
        if (!isValidCoordinate(radius) || radius <= 0) return;
        zoneSelection.radiusKm = radius;
        fitZoneSelection();
    }

    function clearZoneSelection() {
        zoneSelection = null;
        if (!map || !isReady) return;
        var source = map.getSource(ZONE_SOURCE);
        if (source) {
            source.setData({ type: 'FeatureCollection', features: [] });
        }
        map.easeTo({
            pitch: is3D ? PITCH_3D : PITCH_2D,
            duration: 450,
            essential: true
        });
    }

    function getCenter() {
        if (!map) {
            return { latitude: DEFAULT_CENTER[1], longitude: DEFAULT_CENTER[0] };
        }
        var center = getZonePickCenter();
        return { latitude: center.lat, longitude: center.lng };
    }

    function notifyMapCenter() {
        if (!map || !isReady) return;
        var center = map.getCenter();
        callHost('onMapCenterChanged', center.lat, center.lng);
    }

    function goToZone(latitude, longitude, radiusKm) {
        if (!map || !isReady) return;
        if (!isValidCoordinate(latitude) || !isValidCoordinate(longitude)) return;
        var radius = Number(radiusKm);
        if (!isValidCoordinate(radius) || radius <= 0) radius = 5;
        if (follow) {
            follow = false;
            stopSmoothFollow();
            callHost('onFollowChanged', false);
        }
        var bounds = new maplibregl.LngLatBounds();
        var ring = buildZoneRing(latitude, longitude, radius);
        for (var i = 0; i < ring.length; i++) bounds.extend(ring[i]);
        map.fitBounds(bounds, {
            padding: { top: 168, bottom: 140, left: 36, right: 36 },
            maxZoom: 14.5,
            pitch: is3D ? 40 : 0,
            bearing: 0,
            duration: 900,
            essential: true
        });
    }

    function assetUrl(name) {
        try {
            return new URL(name, window.location.href).href;
        } catch (error) {
            return name;
        }
    }

    function firstNonBackgroundLayerId() {
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            if (layers[i].id !== 'background') return layers[i].id;
        }
        return undefined;
    }

    function worldLabelAllowed(element, zoom) {
        var rank = parseInt(element.dataset.rank || '3', 10);
        var population = parseFloat(element.dataset.pop || '0');
        if (zoom < 1.25) return rank <= 2 && population >= 90000000;
        if (zoom < 2.4) return rank <= 2;
        return rank <= 3;
    }

    function updateWorldLabelVisibility() {
        var show =
            offlineMode &&
            showPlaceNamesEnabled &&
            !!map &&
            isReady &&
            map.getZoom() < WORLD_LABEL_MAX_ZOOM &&
            !navigationMode;
        var zoom = show ? map.getZoom() : 0;
        for (var i = 0; i < worldLabelMarkers.length; i++) {
            var element = worldLabelMarkers[i].getElement();
            if (!element) continue;
            element.style.display = show && worldLabelAllowed(element, zoom) ? '' : 'none';
        }
    }

    function loadWorldLabels() {
        if (worldLabelsLoaded || worldLabelsLoading || !offlineMode) return;
        worldLabelsLoading = true;
        fetch(assetUrl('world_labels.json'))
            .then(function (response) {
                if (!response.ok) throw new Error('No se pudieron cargar las etiquetas');
                return response.json();
            })
            .then(function (labels) {
                worldLabelsLoaded = true;
                worldLabelsLoading = false;
                if (!map || !Array.isArray(labels)) return;
                for (var i = 0; i < labels.length; i++) {
                    var item = labels[i];
                    if (
                        !item ||
                        !item.n ||
                        !isValidCoordinate(item.lat) ||
                        !isValidCoordinate(item.lon)
                    ) {
                        continue;
                    }
                    var element = document.createElement('div');
                    element.className = 'nv-world-label';
                    element.dataset.rank = String(item.r || 3);
                    element.dataset.pop = String(item.p || 0);
                    element.textContent = String(item.n);
                    var marker = new maplibregl.Marker({
                        element: element,
                        anchor: 'center'
                    })
                        .setLngLat([item.lon, item.lat])
                        .addTo(map);
                    worldLabelMarkers.push(marker);
                }
                updateWorldLabelVisibility();
            })
            .catch(function (error) {
                worldLabelsLoading = false;
                console.warn('No se pudieron cargar las etiquetas del mundo', error);
            });
    }

    // Mapa mundial propio (Natural Earth) para el globo sin conexión.
    function ensureWorldOverlay() {
        if (!map || !isReady || !offlineMode) {
            updateWorldLabelVisibility();
            return;
        }
        try {
            if (!map.getSource(WORLD_SOURCE)) {
                map.addSource(WORLD_SOURCE, {
                    type: 'geojson',
                    data: assetUrl('world.json')
                });
            }
            var beforeId = firstNonBackgroundLayerId();
            if (!map.getLayer(WORLD_LINE_LAYER)) {
                map.addLayer(
                    {
                        id: WORLD_LINE_LAYER,
                        type: 'line',
                        source: WORLD_SOURCE,
                        paint: {
                            'line-color': '#9A9A99',
                            'line-width': [
                                'interpolate',
                                ['linear'],
                                ['zoom'],
                                0,
                                0.4,
                                3,
                                1.1,
                                5,
                                1.8
                            ]
                        }
                    },
                    beforeId
                );
            }
            if (!map.getLayer(WORLD_FILL_LAYER)) {
                map.addLayer(
                    {
                        id: WORLD_FILL_LAYER,
                        type: 'fill',
                        source: WORLD_SOURCE,
                        paint: {
                            'fill-color': '#E9E9E8',
                            'fill-opacity': 0.98
                        }
                    },
                    map.getLayer(WORLD_LINE_LAYER) ? WORLD_LINE_LAYER : beforeId
                );
            }
            loadWorldLabels();
        } catch (error) {
            console.warn('No se pudo dibujar el mundo sin conexión', error);
        }
        updateWorldLabelVisibility();
    }

    // Si no hay ninguna zona descargada (no existe style.json local), se usa
    // un estilo mínimo con el mapa mundial propio para que el globo funcione.
    function useOfflineFallback() {
        if (offlineFallback || !map) return;
        offlineFallback = true;
        try {
            map.setStyle(
                {
                    version: 8,
                    name: 'Noriq mundo sin conexión',
                    sources: {},
                    layers: [
                        {
                            id: 'background',
                            type: 'background',
                            paint: { 'background-color': '#E4E4E3' }
                        }
                    ]
                },
                { diff: false }
            );
        } catch (error) {
            console.warn('No se pudo activar el mapa mundial sin conexión', error);
        }
    }

    function isStyleLoadError(event, message) {
        var status = event && event.error && event.error.status;
        if (status === 404) return true;
        return /style|Failed to fetch|Not Found|404/i.test(String(message || ''));
    }

    function ensureGlobeProjection() {
        if (!map || typeof map.setProjection !== 'function') return;
        try {
            map.setProjection({ type: 'globe' });
        } catch (error) {
            console.warn('Proyección de globo no disponible', error);
        }
    }

    function goToBounds(south, west, north, east, centerLat, centerLon) {
        if (!map || !isReady) return;
        if (
            !isValidCoordinate(south) ||
            !isValidCoordinate(west) ||
            !isValidCoordinate(north) ||
            !isValidCoordinate(east)
        ) {
            return;
        }
        if (follow) {
            follow = false;
            stopSmoothFollow();
            callHost('onFollowChanged', false);
        }
        var bounds = [
            [west, south],
            [east, north]
        ];
        var padding = { top: 168, bottom: 140, left: 36, right: 36 };
        var pitch = is3D ? 40 : 0;
        var hasCenter = isValidCoordinate(centerLat) && isValidCoordinate(centerLon);
        if (hasCenter && typeof map.cameraForBounds === 'function') {
            try {
                var camera = map.cameraForBounds(bounds, {
                    padding: padding,
                    maxZoom: 14.5,
                    pitch: pitch,
                    bearing: 0
                });
                if (camera && isValidCoordinate(camera.zoom)) {
                    // Mantiene el encuadre de la zona y centra el mapa en un punto
                    // interior del contorno, para no quedar fuera de la zona.
                    map.easeTo({
                        center: [centerLon, centerLat],
                        zoom: Math.min(camera.zoom, 14.5),
                        pitch: pitch,
                        bearing: 0,
                        duration: 900,
                        essential: true
                    });
                    return;
                }
            } catch (error) {
                console.warn('No se pudo centrar la zona', error);
            }
        }
        map.fitBounds(bounds, {
            padding: padding,
            maxZoom: 14.5,
            pitch: pitch,
            bearing: 0,
            duration: 900,
            essential: true
        });
    }

    function resetOfflineDemSources() {
        if (!map || !isReady || !offlineMode) return;
        try {
            map.setTerrain(null);
            if (map.getLayer(HILLSHADE_LAYER)) map.removeLayer(HILLSHADE_LAYER);
            if (map.getSource(TERRAIN_SOURCE)) map.removeSource(TERRAIN_SOURCE);
            if (map.getSource(HILLSHADE_SOURCE)) map.removeSource(HILLSHADE_SOURCE);
            addTerrain();
            scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
        } catch (error) {
            console.warn('No se pudo ajustar el relieve sin conexión', error);
        }
    }

    function setOfflineZoomLimit(vectorZoom, demZoom) {
        var vector = Number(vectorZoom);
        var dem = Number(demZoom);
        if (!isValidCoordinate(vector) || vector <= 0) vector = 19;
        vector = Math.max(1, Math.min(19, Math.floor(vector)));
        if (!isValidCoordinate(dem) || dem < 0) dem = OFFLINE_DEM_MAX_ZOOM;
        dem = Math.max(0, Math.min(OFFLINE_DEM_MAX_ZOOM, Math.floor(dem)));
        var demChanged = dem !== offlineDemMaxZoom;
        offlineDemMaxZoom = dem;
        if (map && typeof map.setMaxZoom === 'function') {
            try {
                map.setMaxZoom(vector);
            } catch (error) {
                console.warn('No se pudo limitar el zoom del mapa', error);
            }
        }
        if (demChanged && offlineMode && map && isReady && map.getSource(TERRAIN_SOURCE)) {
            resetOfflineDemSources();
        }
    }

    function parseCssColor(value) {
        if (typeof value !== 'string') return null;
        var text = value.trim().toLowerCase();
        var match = /^#([0-9a-f]{3,8})$/.exec(text);
        if (match) {
            var hex = match[1];
            if (hex.length === 3) {
                hex = hex[0] + hex[0] + hex[1] + hex[1] + hex[2] + hex[2];
            }
            if (hex.length !== 6 && hex.length !== 8) return null;
            return {
                r: parseInt(hex.substr(0, 2), 16),
                g: parseInt(hex.substr(2, 2), 16),
                b: parseInt(hex.substr(4, 2), 16),
                a: hex.length === 8 ? parseInt(hex.substr(6, 2), 16) / 255 : 1,
                format: hex.length === 8 ? 'hex8' : 'hex'
            };
        }
        match = /^rgba?\(([^)]+)\)$/.exec(text);
        if (match) {
            var parts = match[1].split(',');
            if (parts.length < 3) return null;
            var r = Number(parts[0]);
            var g = Number(parts[1]);
            var b = Number(parts[2]);
            if (!isFinite(r) || !isFinite(g) || !isFinite(b)) return null;
            var a = parts.length > 3 ? Number(parts[3]) : 1;
            return {
                r: r,
                g: g,
                b: b,
                a: isFinite(a) ? a : 1,
                format: parts.length > 3 ? 'rgba' : 'rgb'
            };
        }
        return null;
    }

    function rgbToHsl(r, g, b) {
        r /= 255;
        g /= 255;
        b /= 255;
        var max = Math.max(r, g, b);
        var min = Math.min(r, g, b);
        var h = 0;
        var s = 0;
        var l = (max + min) / 2;
        if (max !== min) {
            var d = max - min;
            s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
            if (max === r) h = (g - b) / d + (g < b ? 6 : 0);
            else if (max === g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h /= 6;
        }
        return [h, s, l];
    }

    function hslToRgb(h, s, l) {
        function hue(p, q, t) {
            if (t < 0) t += 1;
            if (t > 1) t -= 1;
            if (t < 1 / 6) return p + (q - p) * 6 * t;
            if (t < 1 / 2) return q;
            if (t < 2 / 3) return p + (q - p) * (2 / 3 - t) * 6;
            return p;
        }
        var r;
        var g;
        var b;
        if (s === 0) {
            r = g = b = l;
        } else {
            var q = l < 0.5 ? l * (1 + s) : l + s - l * s;
            var p = 2 * l - q;
            r = hue(p, q, h + 1 / 3);
            g = hue(p, q, h);
            b = hue(p, q, h - 1 / 3);
        }
        return [Math.round(r * 255), Math.round(g * 255), Math.round(b * 255)];
    }

    function toNightColor(value) {
        var color = parseCssColor(value);
        if (!color) return value;
        var hsl = rgbToHsl(color.r, color.g, color.b);
        var lum = (0.2126 * color.r + 0.7152 * color.g + 0.0722 * color.b) / 255;
        var outL;
        var outS;
        if (lum > 0.42) {
            outL = 0.10 + (1 - lum) * 0.20;
            outS = hsl[1] * 0.55;
        } else {
            outL = 0.90 - lum * 0.25;
            outS = hsl[1] * 0.75;
        }
        var rgb = hslToRgb(hsl[0], outS, outL);
        if (color.format === 'hex' || color.format === 'hex8') {
            return '#' + rgb.map(function (channel) {
                return ('0' + channel.toString(16)).slice(-2);
            }).join('');
        }
        return 'rgba(' + rgb[0] + ',' + rgb[1] + ',' + rgb[2] + ',' + color.a + ')';
    }

    function transformColorValue(value, night) {
        if (typeof value === 'string') return night ? toNightColor(value) : value;
        if (Array.isArray(value)) {
            return value.map(function (item) {
                return transformColorValue(item, night);
            });
        }
        if (value && typeof value === 'object') {
            var result = {};
            for (var key in value) {
                if (Object.prototype.hasOwnProperty.call(value, key)) {
                    result[key] = transformColorValue(value[key], night);
                }
            }
            return result;
        }
        return value;
    }

    function isThemeLayerSkipped(id) {
        return (
            id === ROUTE_CASING_LAYER ||
            id === ROUTE_LINE_LAYER ||
            id === ZONE_FILL_LAYER ||
            id === ZONE_LINE_LAYER ||
            id === TOPO_LAYER
        );
    }

    function computeNight() {
        if (themeMode === 'night') return true;
        if (themeMode === 'day') return false;
        var hour = new Date().getHours();
        return hour >= 20 || hour < 7;
    }

    function applySkyAndLight() {
        if (!map) return;
        try {
            if (typeof map.setSky === 'function') {
                map.setSky(
                    nightActive
                        ? {
                              'sky-color': '#0D131A',
                              'horizon-color': '#18222D',
                              'fog-color': '#161C23',
                              'sky-horizon-blend': 0.55,
                              'horizon-fog-blend': 0.65,
                              'fog-ground-blend': 0.85
                          }
                        : {
                              'sky-color': '#9ECBEA',
                              'horizon-color': '#DCEAF4',
                              'fog-color': '#EEF2F4',
                              'sky-horizon-blend': 0.5,
                              'horizon-fog-blend': 0.68,
                              'fog-ground-blend': 0.9
                          }
                );
            }
        } catch (error) {
            console.warn('Cielo 3D no disponible', error);
        }
        try {
            if (typeof map.setLight === 'function') {
                map.setLight({
                    anchor: 'map',
                    intensity: nightActive ? 0.24 : 0.55,
                    position: [1.4, 210, 45]
                });
            }
        } catch (error) {
            console.warn('Luz 3D no disponible', error);
        }
    }

    function nightLandColor(id) {
        if (id === 'park') return '#163321';
        if (id.indexOf('park_outline') === 0) return '#2a5a3a';
        if (id.indexOf('landcover_wood') === 0) return '#122a1b';
        if (id.indexOf('landcover_grass') === 0) return '#17331f';
        if (id.indexOf('landcover_ice') === 0) return '#2b3a47';
        if (id.indexOf('landcover_wetland') === 0) return '#15303a';
        if (id.indexOf('landcover_sand') === 0) return '#3a3527';
        if (id.indexOf('landuse_residential') === 0) return '#1b222c';
        if (id.indexOf('landuse_pitch') === 0) return '#1a3828';
        if (id.indexOf('landuse_track') === 0) return '#1e2d38';
        if (id.indexOf('landuse_cemetery') === 0) return '#1a2f26';
        if (id.indexOf('landuse_hospital') === 0) return '#2d2433';
        if (id.indexOf('landuse_school') === 0) return '#2d2b1d';
        return '#19232d';
    }

    function nightRoadColor(id, prop) {
        if (prop !== 'line-color' && prop !== 'fill-color') return null;
        var casing = id.indexOf('casing') !== -1;
        if (id.indexOf('rail') !== -1) {
            if (casing) return '#1c222b';
            return id.indexOf('hatching') !== -1 ? '#39424e' : '#434e5c';
        }
        if (id === PROFILE_CYCLE_LAYER) return casing ? '#1c2b24' : '#58b98a';
        if (id === PROFILE_PATH_LAYER) return casing ? '#2c2319' : '#c58f5a';
        if (id.indexOf('path') !== -1 || id.indexOf('pedestrian') !== -1) {
            return casing ? '#1b2129' : '#6d7a88';
        }
        if (id.indexOf('motorway') !== -1) return casing ? '#3a2b18' : '#e0a052';
        if (id.indexOf('trunk') !== -1 || id.indexOf('primary') !== -1) {
            return casing ? '#332718' : '#cf9255';
        }
        if (id.indexOf('secondary') !== -1 || id.indexOf('tertiary') !== -1) {
            return casing ? '#2c2418' : '#b89a6d';
        }
        if (id.indexOf('link') !== -1) return casing ? '#332718' : '#c99255';
        if (
            id.indexOf('minor') !== -1 ||
            id.indexOf('service') !== -1 ||
            id.indexOf('track') !== -1
        ) {
            return casing ? '#202630' : '#7f8a99';
        }
        return casing ? '#1b212b' : '#8a94a3';
    }

    function nightMappedColor(layer, prop) {
        var id = layer.id || '';
        var sourceLayer = layer['source-layer'] || '';
        if (prop === 'text-halo-color') {
            if (id.indexOf('water') !== -1 || sourceLayer === 'waterway') return '#0b1b2a';
            if (id.indexOf('park') !== -1) return '#0f1c14';
            return '#0f1319';
        }
        if (prop === 'text-color') {
            if (
                id.indexOf('water') !== -1 ||
                sourceLayer === 'waterway' ||
                sourceLayer === 'water_name'
            ) {
                return '#93c5ea';
            }
            if (id.indexOf('park') !== -1) return '#a9d9b1';
            if (id === HOUSE_NUMBER_LAYER || sourceLayer === 'housenumber') return '#d0d6de';
            if (id === PEAK_LAYER || sourceLayer === 'mountain_peak') return '#d3bd98';
            return null;
        }
        if (prop === 'background-color') return '#141a22';
        if (sourceLayer === 'building' || id === 'building' || id === 'building-3d') {
            if (prop === 'fill-extrusion-color') {
                return [
                    'interpolate',
                    ['linear'],
                    ['coalesce', ['get', 'render_height'], 0],
                    0,
                    '#29323D',
                    30,
                    '#323F4D',
                    60,
                    '#3A4A5B'
                ];
            }
            if (prop === 'fill-outline-color') return '#3b4552';
            if (prop === 'fill-color') return '#242b35';
            return null;
        }
        if (sourceLayer === 'water') return prop === 'fill-color' ? '#0c2a42' : null;
        if (sourceLayer === 'waterway' || id.indexOf('waterway_') === 0) {
            if (prop === 'line-color') {
                return id.indexOf('tunnel') !== -1 ? '#234d73' : '#2f6d9e';
            }
            return null;
        }
        if (
            sourceLayer === 'park' ||
            sourceLayer === 'landcover' ||
            sourceLayer === 'landuse' ||
            id === 'park' ||
            id.indexOf('landcover_') === 0 ||
            id.indexOf('landuse_') === 0 ||
            id.indexOf('park_') === 0
        ) {
            if (prop === 'fill-color' || prop === 'line-color') return nightLandColor(id);
            return null;
        }
        if (sourceLayer === 'boundary' || id.indexOf('boundary') === 0) {
            if (prop !== 'line-color') return null;
            if (id.indexOf('disputed') !== -1) return '#6b4a52';
            if (id.indexOf('boundary_3') === 0) return '#46566a';
            return '#5d6f85';
        }
        if (sourceLayer === 'aeroway' || id.indexOf('aeroway') === 0) {
            return prop === 'fill-color' ? '#1c232d' : '#586474';
        }
        if (
            sourceLayer === 'transportation' ||
            id.indexOf('road_') === 0 ||
            id.indexOf('bridge_') === 0 ||
            id.indexOf('tunnel_') === 0
        ) {
            return nightRoadColor(id, prop);
        }
        if (prop === 'hillshade-shadow-color') return '#070b11';
        if (prop === 'hillshade-highlight-color') return '#3e4f63';
        if (prop === 'hillshade-accent-color') return '#243141';
        return null;
    }

    function nightPaintValue(layer, prop, original) {
        var mapped = nightMappedColor(layer, prop);
        if (mapped) return mapped;
        if (typeof original === 'string' || Array.isArray(original)) {
            return transformColorValue(original, true);
        }
        return original;
    }

    function applyTopoNightPaint() {
        if (!map || !topoStyleActive) return;
        try {
            if (map.getLayer(TOPO_LAYER)) {
                map.setPaintProperty(TOPO_LAYER, 'raster-brightness-max', nightActive ? 0.68 : 1);
                map.setPaintProperty(TOPO_LAYER, 'raster-saturation', nightActive ? -0.35 : 0);
                map.setPaintProperty(TOPO_LAYER, 'raster-contrast', nightActive ? 0.08 : 0);
            }
        } catch (error) {
            console.warn('No se pudo ajustar el mapa topográfico', error);
        }
    }

    function applyTheme(night, force) {
        night = !!night;
        if (!map || !isReady) {
            nightActive = night;
            return;
        }
        if (!force && night === nightActive) return;
        nightActive = night;
        try {
            document.body.classList.toggle('nv-night', nightActive);
        } catch (error) {
            console.warn('No se pudo marcar el tema nocturno', error);
        }
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (!layer.paint || isThemeLayerSkipped(layer.id)) continue;
            var properties = Object.keys(layer.paint);
            for (var p = 0; p < properties.length; p++) {
                var prop = properties[p];
                if (prop.indexOf('color') === -1) continue;
                var store = originalPaint[layer.id] || (originalPaint[layer.id] = {});
                if (!Object.prototype.hasOwnProperty.call(store, prop)) {
                    store[prop] = layer.paint[prop];
                }
                var original = store[prop];
                try {
                    map.setPaintProperty(
                        layer.id,
                        prop,
                        nightActive ? nightPaintValue(layer, prop, original) : original
                    );
                } catch (error) {
                    console.warn('No se pudo cambiar el color de ' + layer.id, error);
                }
            }
        }
        applySkyAndLight();
        applyTopoNightPaint();
    }

    function setTheme(mode) {
        themeMode = mode === 'night' ? 'night' : mode === 'day' ? 'day' : 'auto';
        if (themeTimerId !== null) {
            window.clearInterval(themeTimerId);
            themeTimerId = null;
        }
        if (themeMode === 'auto') {
            themeTimerId = window.setInterval(function () {
                if (map && isReady) applyTheme(computeNight(), false);
            }, 60000);
        }
        applyTheme(computeNight(), true);
    }

    function isTransitPoiLayer(layer) {
        return String(layer.id || '').indexOf('poi_transit') === 0;
    }

    function applyPoiVisibility() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer['source-layer'] !== 'poi') continue;
            var visible = showPoisEnabled && (!isTransitPoiLayer(layer) || profileShowsTransitStops());
            try {
                map.setLayoutProperty(layer.id, 'visibility', visible ? 'visible' : 'none');
            } catch (error) {
                console.warn('No se pudo cambiar la visibilidad de POI', error);
            }
        }
    }

    function normalizePoiCategories(list) {
        var values = String(list || '').split(',');
        var result = {};
        for (var i = 0; i < values.length; i++) {
            var key = values[i].trim();
            if (poiCategoryClasses.hasOwnProperty(key)) result[key] = true;
        }
        return result;
    }

    function buildPoiCategoryExpression() {
        var categoryFilter = null;
        if (poiCategories !== null) {
            var activeKeys = Object.keys(poiCategories);
            if (activeKeys.length === 0) {
                categoryFilter = ['==', ['get', 'class'], '__nv_no_poi__'];
            } else {
                var activeClasses = [];
                for (var i = 0; i < activeKeys.length; i++) {
                    activeClasses = activeClasses.concat(poiCategoryClasses[activeKeys[i]] || []);
                }
                categoryFilter = [
                    'any',
                    ['in', ['get', 'class'], ['literal', activeClasses]],
                    ['!', ['in', ['get', 'class'], ['literal', allPoiClasses]]]
                ];
            }
        }
        // Fuera del perfil transporte se ocultan las paradas; dentro, las
        // controla la categoría «transit» como al resto de POI.
        if (profileShowsTransitStops()) return categoryFilter;
        var noStopsFilter = ['!', ['in', ['get', 'class'], ['literal', TRANSIT_STOP_CLASSES]]];
        return categoryFilter === null ? noStopsFilter : ['all', categoryFilter, noStopsFilter];
    }

    function applyPoiCategoryFilter() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        var categoryExpression = buildPoiCategoryExpression();
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer['source-layer'] !== 'poi') continue;
            if (!originalPoiFilters.hasOwnProperty(layer.id)) {
                originalPoiFilters[layer.id] = layer.filter
                    ? JSON.parse(JSON.stringify(layer.filter))
                    : null;
            }
            var baseFilter = originalPoiFilters[layer.id];
            var nextFilter;
            if (categoryExpression === null) {
                nextFilter = baseFilter;
            } else if (baseFilter) {
                nextFilter = ['all', baseFilter, categoryExpression];
            } else {
                nextFilter = categoryExpression;
            }
            try {
                map.setFilter(layer.id, nextFilter || undefined);
            } catch (error) {
                console.warn('No se pudo filtrar los POI', error);
            }
        }
    }

    function setPois(enabled) {
        showPoisEnabled = !!enabled;
        applyPoiVisibility();
    }

    function setPoiCategories(categories) {
        var normalized = normalizePoiCategories(categories);
        var count = Object.keys(normalized).length;
        var total = Object.keys(poiCategoryClasses).length;
        poiCategories = count === total ? null : normalized;
        applyPoiCategoryFilter();
    }

    function ensureHouseNumberLayer() {
        if (!map || !isReady) return;
        if (map.getLayer(HOUSE_NUMBER_LAYER)) return;
        if (!map.getSource('openmaptiles')) return;
        try {
            map.addLayer({
                id: HOUSE_NUMBER_LAYER,
                type: 'symbol',
                source: 'openmaptiles',
                'source-layer': 'housenumber',
                minzoom: 17,
                layout: {
                    'text-field': ['to-string', ['get', 'housenumber']],
                    'text-font': ['Noto Sans Bold'],
                    'text-size': ['interpolate', ['linear'], ['zoom'], 17, 10, 19, 13, 20, 14],
                    'text-padding': 2,
                    'text-anchor': 'center',
                    'text-optional': true
                },
                paint: {
                    'text-color': '#3A3A39',
                    'text-halo-color': '#FFFFFF',
                    'text-halo-width': 1.4
                }
            });
        } catch (error) {
            console.warn('No se pudieron añadir los números de casa', error);
        }
    }

    function ensurePeakIcon() {
        if (!map || map.hasImage(PEAK_ICON)) return;
        try {
            var size = 16;
            var canvas = document.createElement('canvas');
            canvas.width = size;
            canvas.height = size;
            var ctx = canvas.getContext('2d');
            if (!ctx) return;
            ctx.beginPath();
            ctx.moveTo(8, 2);
            ctx.lineTo(15, 14);
            ctx.lineTo(1, 14);
            ctx.closePath();
            ctx.fillStyle = '#3A3D40';
            ctx.fill();
            ctx.beginPath();
            ctx.moveTo(8, 2);
            ctx.lineTo(11, 7.5);
            ctx.lineTo(5, 7.5);
            ctx.closePath();
            ctx.fillStyle = '#FFFFFF';
            ctx.fill();
            map.addImage(PEAK_ICON, ctx.getImageData(0, 0, size, size));
        } catch (error) {
            console.warn('No se pudo crear el icono de cumbre', error);
        }
    }

    function ensurePeakLayer() {
        if (!map || !isReady) return;
        if (map.getLayer(PEAK_LAYER)) return;
        if (!map.getSource('openmaptiles')) return;
        ensurePeakIcon();
        var beforeId = map.getLayer('label_other') ? 'label_other' : undefined;
        try {
            map.addLayer(
                {
                    id: PEAK_LAYER,
                    type: 'symbol',
                    source: 'openmaptiles',
                    'source-layer': 'mountain_peak',
                    minzoom: 10,
                    maxzoom: 17,
                    layout: {
                        'icon-image': PEAK_ICON,
                        'icon-size': 0.75,
                        'icon-anchor': 'bottom',
                        'text-field': ['coalesce', ['get', 'name'], ['get', 'name_en'], ''],
                        'text-font': ['Noto Sans Regular'],
                        'text-size': 11,
                        'text-anchor': 'top',
                        'text-offset': [0, 0.2],
                        'text-padding': 2
                    },
                    paint: {
                        'text-color': '#4A4A49',
                        'text-halo-color': '#FFFFFF',
                        'text-halo-width': 1.2
                    }
                },
                beforeId
            );
        } catch (error) {
            console.warn('No se pudo añadir la capa de cumbres', error);
        }
    }

    function applyLabelVisibility() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'symbol') continue;
            var sourceLayer = layer['source-layer'] || '';
            var visible = null;
            if (sourceLayer === 'transportation_name') {
                visible = showStreetNamesEnabled;
            } else if (placeLabelSourceLayers.hasOwnProperty(sourceLayer)) {
                visible = showPlaceNamesEnabled;
            }
            if (visible === null) continue;
            try {
                map.setLayoutProperty(layer.id, 'visibility', visible ? 'visible' : 'none');
            } catch (error) {
                console.warn('No se pudo cambiar la visibilidad de ' + layer.id, error);
            }
        }
        updateWorldLabelVisibility();
    }

    function setStreetNames(enabled) {
        showStreetNamesEnabled = !!enabled;
        applyLabelVisibility();
    }

    function setPlaceNames(enabled) {
        showPlaceNamesEnabled = !!enabled;
        applyLabelVisibility();
    }

    function applyHouseNumberVisibility() {
        if (!map || !isReady) return;
        ensureHouseNumberLayer();
        if (!map.getLayer(HOUSE_NUMBER_LAYER)) return;
        try {
            map.setLayoutProperty(
                HOUSE_NUMBER_LAYER,
                'visibility',
                showHouseNumbersEnabled ? 'visible' : 'none'
            );
        } catch (error) {
            console.warn('No se pudo cambiar la visibilidad de los números de casa', error);
        }
    }

    function setHouseNumbers(enabled) {
        showHouseNumbersEnabled = !!enabled;
        applyHouseNumberVisibility();
    }

    function setTrafficSignalsVisible(enabled) {
        showTrafficSignalsEnabled = !!enabled;
        renderRouteExtras();
    }

    function normalizeVehicleProfile(profile) {
        var key = String(profile || '').toLowerCase();
        if (
            key === 'motorcycle' ||
            key === 'bicycle' ||
            key === 'pedestrian' ||
            key === 'hiking' ||
            key === 'transit'
        ) {
            return key;
        }
        return 'car';
    }

    function profileShowsTransitStops() {
        return activeVehicleProfile === 'transit';
    }

    function profileShowsFootPaths() {
        return activeVehicleProfile === 'pedestrian' || activeVehicleProfile === 'hiking';
    }

    function profileShowsCycleways() {
        return activeVehicleProfile === 'bicycle';
    }

    function profileShowsCrossings() {
        return activeVehicleProfile === 'pedestrian' || activeVehicleProfile === 'hiking';
    }

    function ensureProfileLayers() {
        if (!map || !isReady || !map.getSource('openmaptiles')) return;
        var beforeId = findFirstSymbolLayerId();
        if (!map.getLayer(PROFILE_CYCLE_LAYER)) {
            try {
                map.addLayer(
                    {
                        id: PROFILE_CYCLE_LAYER,
                        type: 'line',
                        source: 'openmaptiles',
                        'source-layer': 'transportation',
                        minzoom: 12,
                        filter: [
                            'all',
                            ['match', ['geometry-type'], ['LineString', 'MultiLineString'], true, false],
                            ['match', ['get', 'class'], ['path'], true, false],
                            [
                                'any',
                                ['==', ['get', 'subclass'], 'cycleway'],
                                ['==', ['get', 'bicycle'], 'designated']
                            ]
                        ],
                        layout: { 'line-cap': 'round', 'line-join': 'round' },
                        paint: {
                            'line-color': '#1F9D6B',
                            'line-width': ['interpolate', ['exponential', 1.4], ['zoom'], 12, 1.4, 15, 2.6, 18, 5],
                            'line-opacity': 0.95
                        }
                    },
                    beforeId || undefined
                );
            } catch (error) {
                console.warn('No se pudo añadir la capa de carriles bici', error);
            }
        }
        if (!map.getLayer(PROFILE_PATH_LAYER)) {
            try {
                map.addLayer(
                    {
                        id: PROFILE_PATH_LAYER,
                        type: 'line',
                        source: 'openmaptiles',
                        'source-layer': 'transportation',
                        minzoom: 12,
                        filter: [
                            'all',
                            ['match', ['geometry-type'], ['LineString', 'MultiLineString'], true, false],
                            ['match', ['get', 'class'], ['path', 'pedestrian'], true, false],
                            ['match', ['get', 'subclass'], ['cycleway'], false, true]
                        ],
                        layout: { 'line-cap': 'round', 'line-join': 'round' },
                        paint: {
                            'line-color': '#B45309',
                            'line-width': ['interpolate', ['exponential', 1.4], ['zoom'], 12, 1.2, 15, 2.2, 18, 4.2],
                            'line-opacity': 0.95,
                            'line-dasharray': [1.6, 1.1]
                        }
                    },
                    beforeId || undefined
                );
            } catch (error) {
                console.warn('No se pudo añadir la capa de senderos', error);
            }
        }
    }

    function applyProfileLayerVisibility() {
        if (!map || !isReady) return;
        var layers = [
            [PROFILE_CYCLE_LAYER, profileShowsCycleways()],
            [PROFILE_PATH_LAYER, profileShowsFootPaths()]
        ];
        for (var i = 0; i < layers.length; i++) {
            var id = layers[i][0];
            if (!map.getLayer(id)) continue;
            try {
                map.setLayoutProperty(id, 'visibility', layers[i][1] ? 'visible' : 'none');
            } catch (error) {
                console.warn('No se pudo ajustar la capa ' + id, error);
            }
        }
    }

    function applyProfileMode() {
        if (!map || !isReady) return;
        ensureProfileLayers();
        applyProfileLayerVisibility();
        applyPoiVisibility();
        applyPoiCategoryFilter();
        applyNavigationRoadWidths();
        if (activeVehicleProfile === 'hiking' && is3D && reliefEnabled && !navigationMode) {
            applyTerrainState();
        }
        renderRouteExtras();
    }

    function setVehicleProfile(profile) {
        activeVehicleProfile = normalizeVehicleProfile(profile);
        applyProfileMode();
    }

    function clearDomMarkers(list) {
        for (var i = 0; i < list.length; i++) {
            try {
                list[i].remove();
            } catch (error) {
                console.warn('No se pudo quitar un marcador', error);
            }
        }
        list.length = 0;
    }

    function mergedExtras(key, max) {
        var seen = {};
        var out = [];
        var limit = max || Infinity;
        var lists = [routeExtras[key], mapExtras[key]];
        for (var li = 0; li < lists.length && out.length < limit; li++) {
            var list = lists[li];
            if (!Array.isArray(list)) continue;
            for (var i = 0; i < list.length && out.length < limit; i++) {
                var item = list[i];
                if (!item || !isValidCoordinate(item.lat) || !isValidCoordinate(item.lon)) {
                    continue;
                }
                var dedup = Math.round(item.lat * 100000) + ',' + Math.round(item.lon * 100000);
                if (seen[dedup]) continue;
                seen[dedup] = true;
                out.push(item);
            }
        }
        return out;
    }

    var RADAR_MARKER_COLORS = {
        fixed: '#e8553e',
        mobile: '#f59e0b',
        'red-light': '#334155',
        'fixed-red-light': '#dc2626',
        'average-speed': '#2563eb',
        restricted: '#475569'
    };

    function radarMarkerClass(type) {
        switch (type) {
            case 'mobile': return 'mobile';
            case 'red_light': return 'red-light';
            case 'fixed_red_light': return 'fixed-red-light';
            case 'average_speed': return 'average-speed';
            case 'restricted': return 'restricted';
            default: return 'fixed';
        }
    }

    function radarMarkerSvg(type) {
        var styleClass = radarMarkerClass(type);
        var bg = RADAR_MARKER_COLORS[styleClass];
        var cameraGlyph =
            '<rect x="4" y="8" width="12" height="8" rx="2" fill="#ffffff"/>' +
            '<rect x="15.5" y="9.5" width="4" height="5" rx="1.2" fill="#ffffff"/>' +
            '<circle cx="9.5" cy="12" r="3" fill="' + bg + '"/>' +
            '<circle cx="9.5" cy="12" r="1.2" fill="#ffffff"/>';
        var glyph;
        if (type === 'mobile') {
            glyph =
                '<rect x="7" y="8" width="11" height="8" rx="2" fill="#ffffff"/>' +
                '<rect x="17.2" y="9.5" width="3.6" height="4.5" rx="1" fill="#ffffff"/>' +
                '<circle cx="12.4" cy="12" r="2.7" fill="' + bg + '"/>' +
                '<circle cx="12.4" cy="12" r="1.1" fill="#ffffff"/>' +
                '<path d="M1.5 9.5h4M1.5 14.5h4" stroke="#ffffff" stroke-width="1.8" stroke-linecap="round"/>';
        } else if (type === 'red_light') {
            glyph =
                '<rect x="8.5" y="2.5" width="7" height="19" rx="2.2" fill="#ffffff"/>' +
                '<circle cx="12" cy="7" r="1.9" fill="' + bg + '"/>' +
                '<circle cx="12" cy="12" r="1.9" fill="' + bg + '"/>' +
                '<circle cx="12" cy="17" r="1.9" fill="' + bg + '"/>';
        } else if (type === 'fixed_red_light') {
            glyph = cameraGlyph +
                '<circle cx="19" cy="5" r="4" fill="#ffffff"/>' +
                '<circle cx="19" cy="5" r="2.2" fill="' + bg + '"/>';
        } else if (type === 'average_speed') {
            glyph =
                '<circle cx="12" cy="12" r="6.6" fill="none" stroke="#ffffff" stroke-width="2.6"/>' +
                '<line x1="7.4" y1="16.6" x2="16.6" y2="7.4" stroke="#ffffff" stroke-width="2.6"/>';
        } else if (type === 'restricted') {
            glyph =
                '<circle cx="12" cy="12" r="8" fill="#ffffff"/>' +
                '<rect x="5" y="10.4" width="14" height="3.2" rx="1.6" fill="' + bg + '"/>';
        } else {
            glyph = cameraGlyph;
        }
        return '<svg viewBox="0 0 24 24" width="15" height="15" aria-hidden="true">' + glyph + '</svg>';
    }

    var extrasFilterAnchor = null;
    var extrasRefreshTimerId = null;

    function extrasDistanceMeters(aLat, aLon, bLat, bLon) {
        var dLat = (bLat - aLat) * 111320;
        var dLon = (bLon - aLon) * 111320 * Math.cos((aLat + bLat) * Math.PI / 360);
        return Math.sqrt(dLat * dLat + dLon * dLon);
    }

    function filterExtrasNearby(items, lat, lon, radius, maxCount, spacingFor, avoid) {
        var candidates = [];
        for (var i = 0; i < items.length; i++) {
            var item = items[i];
            var dist = extrasDistanceMeters(lat, lon, item.lat, item.lon);
            if (dist <= radius) candidates.push({ item: item, dist: dist });
        }
        candidates.sort(function (a, b) { return a.dist - b.dist; });
        var accepted = [];
        for (var j = 0; j < candidates.length && accepted.length < maxCount; j++) {
            var candidate = candidates[j];
            var blocked = false;
            if (avoid) {
                for (var a = 0; a < avoid.length; a++) {
                    if (extrasDistanceMeters(candidate.item.lat, candidate.item.lon, avoid[a].lat, avoid[a].lon) < EXTRAS_LIMIT_SIGNAL_GAP) {
                        blocked = true;
                        break;
                    }
                }
            }
            if (!blocked) {
                for (var k = 0; k < accepted.length; k++) {
                    if (extrasDistanceMeters(candidate.item.lat, candidate.item.lon, accepted[k].item.lat, accepted[k].item.lon) < spacingFor(candidate.item, accepted[k].item)) {
                        blocked = true;
                        break;
                    }
                }
            }
            if (!blocked) accepted.push(candidate);
        }
        var out = [];
        for (var m = 0; m < accepted.length; m++) out.push(accepted[m].item);
        return out;
    }

    function scheduleExtrasRefresh() {
        if (extrasRefreshTimerId !== null) return;
        extrasRefreshTimerId = window.setTimeout(function () {
            extrasRefreshTimerId = null;
            if (!map || !isReady) return;
            var center = map.getCenter();
            var zoomed = map.getZoom() >= EXTRAS_MIN_ZOOM;
            if (
                extrasFilterAnchor &&
                extrasFilterAnchor.zoomed === zoomed &&
                extrasDistanceMeters(extrasFilterAnchor.lat, extrasFilterAnchor.lng, center.lat, center.lng) < EXTRAS_REFRESH_DISTANCE
            ) {
                return;
            }
            renderRouteExtras();
        }, 350);
    }

    function renderRouteExtras() {
        if (!map || !isReady) return;
        clearDomMarkers(radarMarkers);
        clearDomMarkers(speedLimitMarkers);
        clearDomMarkers(signalMarkers);
        clearDomMarkers(crossingMarkers);
        var center = map.getCenter();
        var zoomedIn = map.getZoom() >= EXTRAS_MIN_ZOOM;
        extrasFilterAnchor = { lat: center.lat, lng: center.lng, zoomed: zoomedIn };
        if (showRadarsOnMapEnabled) {
            var cameras = mergedExtras('cameras', 200);
            for (var i = 0; i < cameras.length; i++) {
                var camera = cameras[i];
                var radarElement = document.createElement('div');
                var radarType = typeof camera.type === 'string' ? camera.type : '';
                radarElement.className = 'nv-radar-marker nv-radar-marker--' + radarMarkerClass(radarType);
                radarElement.innerHTML = radarMarkerSvg(radarType);
                if (camera.limit) radarElement.setAttribute('title', String(camera.limit));
                var radarMarker = new maplibregl.Marker({
                    element: radarElement,
                    anchor: 'center'
                })
                    .setLngLat([camera.lon, camera.lat])
                    .addTo(map);
                radarMarkers.push(radarMarker);
            }
        }
        var visibleSignals = [];
        if (showTrafficSignalsEnabled && zoomedIn) {
            var signals = filterExtrasNearby(
                mergedExtras('signals'),
                center.lat,
                center.lng,
                navigationMode ? EXTRAS_SIGNAL_RADIUS_NAV : EXTRAS_SIGNAL_RADIUS_BROWSE,
                navigationMode ? EXTRAS_SIGNAL_MAX_NAV : EXTRAS_SIGNAL_MAX_BROWSE,
                function () { return EXTRAS_SIGNAL_SPACING; },
                null
            );
            visibleSignals = signals;
            for (var k = 0; k < signals.length; k++) {
                var signal = signals[k];
                var signalElement = document.createElement('div');
                signalElement.className = 'nv-signal-marker';
                signalElement.setAttribute('aria-label', 'Semáforo');
                signalElement.innerHTML =
                    '<span class="nv-signal-dot nv-signal-dot--red"></span>' +
                    '<span class="nv-signal-dot nv-signal-dot--amber"></span>' +
                    '<span class="nv-signal-dot nv-signal-dot--green"></span>';
                var signalMarker = new maplibregl.Marker({
                    element: signalElement,
                    anchor: 'center'
                })
                    .setLngLat([signal.lon, signal.lat])
                    .addTo(map);
                signalMarkers.push(signalMarker);
            }
        }
        if (showSpeedLimitsOnMapEnabled && zoomedIn) {
            var speedLimits = filterExtrasNearby(
                mergedExtras('speedLimits'),
                center.lat,
                center.lng,
                navigationMode ? EXTRAS_LIMIT_RADIUS_NAV : EXTRAS_LIMIT_RADIUS_BROWSE,
                navigationMode ? EXTRAS_LIMIT_MAX_NAV : EXTRAS_LIMIT_MAX_BROWSE,
                function (item, other) {
                    return Math.round(item.limit) === Math.round(other.limit)
                        ? EXTRAS_LIMIT_SPACING_SAME
                        : EXTRAS_LIMIT_SPACING_OTHER;
                },
                visibleSignals
            );
            for (var j = 0; j < speedLimits.length; j++) {
                var item = speedLimits[j];
                if (!isValidCoordinate(item.limit)) continue;
                var limitElement = document.createElement('div');
                limitElement.className = 'nv-speed-marker';
                limitElement.textContent = String(Math.round(item.limit));
                var limitMarker = new maplibregl.Marker({
                    element: limitElement,
                    anchor: 'center'
                })
                    .setLngLat([item.lon, item.lat])
                    .addTo(map);
                speedLimitMarkers.push(limitMarker);
            }
        }
        if (profileShowsCrossings() && zoomedIn) {
            var crossings = filterExtrasNearby(
                mergedExtras('crossings'),
                center.lat,
                center.lng,
                PROFILE_CROSSING_RADIUS,
                PROFILE_CROSSING_MAX,
                function () { return PROFILE_CROSSING_SPACING; },
                null
            );
            for (var c = 0; c < crossings.length; c++) {
                var crossing = crossings[c];
                var crossingElement = document.createElement('div');
                crossingElement.className = 'nv-crossing-marker';
                crossingElement.setAttribute('aria-label', 'Paso de cebra');
                crossingElement.innerHTML =
                    '<svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true">' +
                    '<rect x="1" y="4" width="18" height="12" rx="2.5" fill="#2b2f36"/>' +
                    '<rect x="4" y="5.5" width="2.4" height="9" fill="#ffffff"/>' +
                    '<rect x="8.8" y="5.5" width="2.4" height="9" fill="#ffffff"/>' +
                    '<rect x="13.6" y="5.5" width="2.4" height="9" fill="#ffffff"/>' +
                    '</svg>';
                var crossingMarker = new maplibregl.Marker({
                    element: crossingElement,
                    anchor: 'center'
                })
                    .setLngLat([crossing.lon, crossing.lat])
                    .addTo(map);
                crossingMarkers.push(crossingMarker);
            }
        }
    }

    function setRadarMarkersVisible(enabled) {
        showRadarsOnMapEnabled = !!enabled;
        renderRouteExtras();
    }

    function setSpeedLimitMarkersVisible(enabled) {
        showSpeedLimitsOnMapEnabled = !!enabled;
        renderRouteExtras();
    }

    function setMapExtras(extrasArg) {
        var extras = extrasArg;
        if (typeof extras === 'string') {
            try {
                extras = JSON.parse(extras);
            } catch (error) {
                extras = {};
            }
        }
        extras = extras || {};
        mapExtras = {
            cameras: Array.isArray(extras.cameras) ? extras.cameras.slice(0, 200) : [],
            speedLimits: Array.isArray(extras.speedLimits) ? extras.speedLimits.slice(0, 120) : [],
            signals: Array.isArray(extras.signals) ? extras.signals.slice(0, 400) : [],
            crossings: Array.isArray(extras.crossings) ? extras.crossings.slice(0, 200) : []
        };
        renderRouteExtras();
    }

    function setCruiseMarkers(camerasArg) {
        var list = camerasArg;
        if (typeof list === 'string') {
            try {
                list = JSON.parse(list);
            } catch (error) {
                list = [];
            }
        }
        routeExtras.cameras = Array.isArray(list) ? list.slice(0, 200) : [];
        routeExtras.speedLimits = [];
        routeExtras.signals = [];
        renderRouteExtras();
    }

    function setStylePaint(layerId, prop, value) {
        if (!map.getLayer(layerId)) return;
        try {
            map.setPaintProperty(layerId, prop, value);
        } catch (error) {
            console.warn('No se pudo aplicar ' + prop + ' a ' + layerId, error);
        }
    }

    // Multiplica los valores de ancho sin envolver una expresión con zoom:
    // MapLibre solo acepta ['zoom'] como entrada de un 'interpolate' o 'step' de nivel superior.
    function scaleLineWidth(value, factor) {
        if (typeof value === 'number') return value * factor;
        if (!Array.isArray(value) || value.length === 0) return value;
        var operator = value[0];
        var scaled = value.slice();
        if (operator === 'interpolate' || operator === 'interpolate-hcl' || operator === 'interpolate-lab') {
            for (var i = 4; i < scaled.length; i += 2) {
                scaled[i] = scaleLineWidth(scaled[i], factor);
            }
            return scaled;
        }
        if (operator === 'step') {
            scaled[2] = scaleLineWidth(scaled[2], factor);
            for (var j = 4; j < scaled.length; j += 2) {
                scaled[j] = scaleLineWidth(scaled[j], factor);
            }
            return scaled;
        }
        return value;
    }

    function applyNavigationRoadWidths() {
        if (!map || !isReady) return;
        var widen = navigationMode && activeVehicleProfile === 'car';
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'line' || !layer.paint) continue;
            if (!NAV_ROAD_LAYER_RE.test(layer.id)) continue;
            if (!Object.prototype.hasOwnProperty.call(layer.paint, 'line-width')) continue;
            if (!Object.prototype.hasOwnProperty.call(originalRoadWidths, layer.id)) {
                originalRoadWidths[layer.id] = JSON.parse(JSON.stringify(layer.paint['line-width']));
            }
            var original = originalRoadWidths[layer.id];
            var nextWidth = widen ? scaleLineWidth(original, NAV_ROAD_WIDTH_FACTOR) : original;
            try {
                map.setPaintProperty(layer.id, 'line-width', nextWidth);
            } catch (error) {
                console.warn('No se pudo ajustar el ancho de ' + layer.id, error);
            }
        }
    }

    function applyBuildingHeightMode() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'fill-extrusion') continue;
            var buildingHeight = [
                '*',
                ['coalesce', ['get', 'render_height'], 0],
                BUILDING_HEIGHT_SCALE
            ];
            var buildingBase = [
                '*',
                ['coalesce', ['get', 'render_min_height'], 0],
                BUILDING_HEIGHT_SCALE
            ];
            // En navegación se limita la altura para que los edificios cercanos
            // no tapen el coche ni la ruta.
            if (navigationMode) {
                buildingHeight = ['min', buildingHeight, NAV_BUILDING_HEIGHT_CAP];
                buildingBase = ['min', buildingBase, NAV_BUILDING_HEIGHT_CAP];
            }
            setStylePaint(layer.id, 'fill-extrusion-height', buildingHeight);
            setStylePaint(layer.id, 'fill-extrusion-base', buildingBase);
        }
    }

    function applyRealisticMapStyle() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        var buildingColor = [
            'interpolate',
            ['linear'],
            ['coalesce', ['get', 'render_height'], 0],
            0,
            '#E2D5C2',
            12,
            '#D8C6B0',
            30,
            '#CCB79F',
            60,
            '#B9BEC4'
        ];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'fill-extrusion') continue;
            setStylePaint(layer.id, 'fill-extrusion-color', buildingColor);
            setStylePaint(layer.id, 'fill-extrusion-opacity', 0.95);
            setStylePaint(layer.id, 'fill-extrusion-vertical-gradient', true);
        }
        applyBuildingHeightMode();
        setStylePaint('background', 'background-color', '#E8E3DA');
        setStylePaint('building', 'fill-color', '#E1D4C2');
        setStylePaint('building', 'fill-outline-color', 'rgba(118, 105, 91, 0.55)');
        setStylePaint('park', 'fill-color', '#CFE2B4');
        setStylePaint('park', 'fill-opacity', 0.78);
        setStylePaint('park', 'fill-outline-color', 'rgba(95, 150, 80, 0.5)');
        setStylePaint('park_outline', 'line-color', 'rgba(98, 147, 83, 0.5)');
        setStylePaint('landcover_wood', 'fill-color', '#A5C78E');
        setStylePaint('landcover_wood', 'fill-opacity', 0.55);
        setStylePaint('landcover_grass', 'fill-color', '#BAD59F');
        setStylePaint('landcover_grass', 'fill-opacity', 0.45);
        setStylePaint('landuse_residential', 'fill-color', [
            'interpolate',
            ['linear'],
            ['zoom'],
            9,
            'hsla(35, 20%, 84%, 0.78)',
            12,
            'hsla(35, 24%, 89%, 0.55)'
        ]);
        setStylePaint('landuse_pitch', 'fill-color', '#D3DFBD');
        setStylePaint('landuse_track', 'fill-color', '#D3DFBD');
        setStylePaint('landuse_cemetery', 'fill-color', '#D6E1C3');
        setStylePaint('landuse_hospital', 'fill-color', '#F5E4E7');
        setStylePaint('landuse_school', 'fill-color', '#EAE5C6');
        setStylePaint('water', 'fill-color', '#8CC3E0');
        setStylePaint('waterway_river', 'line-color', '#78B1D3');
        setStylePaint('waterway_other', 'line-color', '#78B1D3');
        setStylePaint('road_minor', 'line-color', '#FFFDF8');
        setStylePaint('road_secondary_tertiary', 'line-color', '#F8EBC2');
        setStylePaint('road_trunk_primary', 'line-color', '#F9E3A6');
        setStylePaint('road_motorway', 'line-color', [
            'interpolate',
            ['linear'],
            ['zoom'],
            5,
            '#F0A050',
            6,
            '#F5B76D'
        ]);
    }

    function refreshStyleState() {
        if (!map || !isReady) return;
        originalPaint = {};
        originalPoiFilters = {};
        originalRoadWidths = {};
        ensureHouseNumberLayer();
        ensurePeakLayer();
        ensureProfileLayers();
        applyProfileLayerVisibility();
        applyPoiVisibility();
        applyPoiCategoryFilter();
        applyHouseNumberVisibility();
        applyLabelVisibility();
        applyBuildingVisibility();
        renderRouteExtras();
        var styleLayers = (map.getStyle() && map.getStyle().layers) || [];
        for (var si = 0; si < styleLayers.length; si++) {
            var styleLayer = styleLayers[si];
            if (styleLayer.layout && styleLayer.layout['fill-antialias'] === false) {
                try {
                    map.setLayoutProperty(styleLayer.id, 'fill-antialias', true);
                } catch (error) {
                    console.warn('No se pudo suavizar el relleno de ' + styleLayer.id, error);
                }
            }
        }
        applyRealisticMapStyle();
        applyNavigationRoadWidths();
        applyTheme(computeNight(), true);
    }

    window.NvGps = {
        setLocation: setLocation,
        set3D: set3D,
        setBuildings: setBuildings,
        setRelief: setRelief,
        setTopoMap: setTopoMap,
        setVehicleProfile: setVehicleProfile,
        setTheme: setTheme,
        setLocationMarker: setLocationMarker,
        setPois: setPois,
        setPoiCategories: setPoiCategories,
        setMapOrientation: setMapOrientation,
        zoomIn: zoomIn,
        zoomOut: zoomOut,
        setScale: setScale,
        setHouseNumbers: setHouseNumbers,
        setStreetNames: setStreetNames,
        setPlaceNames: setPlaceNames,
        setRadarMarkersVisible: setRadarMarkersVisible,
        setSpeedLimitMarkersVisible: setSpeedLimitMarkersVisible,
        setTrafficSignalsVisible: setTrafficSignalsVisible,
        setMapExtras: setMapExtras,
        setCruiseMarkers: setCruiseMarkers,
        followUser: followUser,
        resetNorth: resetNorth,
        setFollow: setFollow,
        showRoute: showRoute,
        showDestination: showDestination,
        clearRoute: clearRoute,
        fitRoute: fitRoute,
        startNavigation: startNavigation,
        stopNavigation: stopNavigation,
        setOfflineMode: setOfflineMode,
        getCenter: getCenter,
        showZoneSelection: showZoneSelection,
        setZoneSelectionRadius: setZoneSelectionRadius,
        clearZoneSelection: clearZoneSelection,
        goToZone: goToZone,
        goToBounds: goToBounds,
        setOfflineZoomLimit: setOfflineZoomLimit
    };

    if (!window.maplibregl) {
        fail('No se pudo cargar el motor del mapa.');
        return;
    }

    loadTimeoutId = window.setTimeout(function () {
        if (!isReady) {
            fail('El mapa tardó demasiado en cargar.');
        }
    }, 30000);

    try {
        map = new maplibregl.Map({
            container: 'map',
            style: offlineMode ? OFFLINE_STYLE_URL : topoStyleActive ? TOPO_STYLE : STYLE_URL,
            center: DEFAULT_CENTER,
            zoom: DEFAULT_ZOOM,
            pitch: PITCH_3D,
            bearing: DEFAULT_BEARING,
            minZoom: 0,
            maxZoom: 19,
            maxPitch: 60,
            attributionControl: false,
            pixelRatio: Math.min(window.devicePixelRatio || 1, 2),
            antialias: true,
            fadeDuration: 150,
            dragRotate: true,
            pitchWithRotate: true,
            touchPitch: true,
            refreshExpiredTiles: true
        });
    } catch (error) {
        fail(
            'El dispositivo no pudo iniciar el motor 3D: ' +
                (error && error.message ? error.message : error)
        );
        return;
    }

    map.on('load', onMapLoad);

    map.on('style.load', function () {
        if (!isReady) {
            if (offlineFallback && offlineMode) {
                isReady = true;
                if (loadTimeoutId !== null) {
                    window.clearTimeout(loadTimeoutId);
                    loadTimeoutId = null;
                }
                ensureGlobeProjection();
                ensureWorldOverlay();
                refreshStyleState();
                ensureCar3DLayer();
                ensureWalker3DLayer();
                apply3DMarkerVisibility();
                updateGlobeCentering();
                if (lastLocation) updateUserMarker();
                try {
                    document.body.classList.add('nv-map-ready');
                } catch (error) {
                    console.warn('No se pudo mostrar el mapa', error);
                }
                callHost('onMapReady');
                notifyMapCenter();
                notifyBearing();
                console.log('NvGps mapa mundial sin conexión listo');
            }
            return;
        }
        ensureGlobeProjection();
        try {
            addTerrain();
        } catch (error) {
            console.warn('No se pudo reactivar el relieve Copernicus', error);
        }
        restoreAfterStyleLoad();
        ensureCar3DLayer();
        ensureWalker3DLayer();
        apply3DMarkerVisibility();
        updateGlobeCentering();
        scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
    });

    map.on('error', function (event) {
        var message =
            event && event.error && event.error.message
                ? event.error.message
                : 'Error desconocido del mapa';
        console.error('NvGps MapLibre: ' + message);
        if (!isReady) {
            if (offlineMode && !offlineFallback && isStyleLoadError(event, message)) {
                useOfflineFallback();
                return;
            }
            fail('No se pudo cargar el mapa: ' + message);
        }
    });

    map.on('styleimagemissing', function (event) {
        var id = event && event.id;
        if (id && !map.hasImage(id)) {
            map.addImage(id, { width: 1, height: 1, data: new Uint8Array(4) });
        }
    });

    map.on('move', scheduleZoneCircleUpdate);
    map.on('rotate', scheduleBearingNotify);

    map.on('zoom', function () {
        updateGlobeCentering();
        updateWorldLabelVisibility();
    });

    map.on('moveend', function () {
        if (smoothFollow.active) return;
        if (zoneSelection) {
            updateZoneCircleGeometry();
        }
        updateGlobeCentering();
        updateWorldLabelVisibility();
        notifyMapCenter();
        scheduleExtrasRefresh();
        if (!navigationMode) {
            scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
        }
    });

    map.on('idle', function () {
        if (!navigationMode && elevationSyncTimerId === null) {
            scheduleElevationSync(3);
        }
    });

    map.on('data', function (event) {
        if (
            !navigationMode &&
            event &&
            event.sourceId === TERRAIN_SOURCE &&
            elevationSyncTimerId === null
        ) {
            scheduleElevationSync(4);
        }
    });

    map.on('dragstart', function () {
        if (follow) {
            follow = false;
            stopSmoothFollow();
            callHost('onFollowChanged', false);
        }
    });

    // Al pellizcar para alejar (o con la rueda) se deja de seguir la ubicación
    // para poder alejar el mapa hasta ver el globo terráqueo entero.
    var mapContainer = document.getElementById('map');
    if (mapContainer) {
        mapContainer.addEventListener(
            'touchstart',
            function (event) {
                if (
                    event.touches &&
                    event.touches.length >= 2 &&
                    follow &&
                    !navigationMode
                ) {
                    follow = false;
                    stopSmoothFollow();
                    callHost('onFollowChanged', false);
                }
            },
            { passive: true }
        );
        mapContainer.addEventListener(
            'wheel',
            function (event) {
                if (event.deltaY > 0 && follow && !navigationMode) {
                    follow = false;
                    stopSmoothFollow();
                    callHost('onFollowChanged', false);
                }
            },
            { passive: true }
        );
    }

    map.on('webglcontextlost', function () {
        fail('Se perdió el contexto gráfico del mapa.');
    });

    window.addEventListener('error', function (event) {
        if (!isReady) {
            fail(
                event && event.message
                    ? event.message
                    : 'Error inesperado al cargar el mapa.'
            );
        }
    });
})();
