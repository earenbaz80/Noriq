(function () {
    'use strict';

    var STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';
    var OFFLINE_STYLE_URL = 'https://appassets.androidplatform.net/offline/style.json';
    var OFFLINE_DEM_TILES = 'https://appassets.androidplatform.net/offline/tiles/dem/{z}/{x}/{y}.webp';
    var OFFLINE_DEM_MAX_ZOOM = 12;
    var offlineDemMaxZoom = OFFLINE_DEM_MAX_ZOOM;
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
    var PITCH_3D = 55;
    var PITCH_2D = 0;
    var MAX_PITCH = 60;
    var GLOBE_CENTER_MAX_ZOOM = 3;
    var TERRAIN_EXAGGERATION = 0.45;
    var FOLLOW_ZOOM = 16.5;
    var MIN_SPEED_FOR_HEADING = 1.5;
    var ROUTE_SOURCE = 'nv-route';
    var ROUTE_CASING_LAYER = 'nv-route-casing';
    var ROUTE_LINE_LAYER = 'nv-route-line';
    var NAV_ZOOM = 17.2;
    var NAV_PITCH = 55;
    var NAV_PADDING_TOP = 156;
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

    var map = null;
    var userMarker = null;
    var lastLocation = null;
    var follow = true;
    var is3D = true;
    var buildingsEnabled = true;
    var reliefEnabled = true;
    var isReady = false;
    var hasFailed = false;
    var loadTimeoutId = null;
    var elevationSyncTimerId = null;
    var ELEVATION_SYNC_INTERVAL_MS = 500;
    var ELEVATION_SYNC_ATTEMPTS = 16;
    var destinationMarker = null;
    var routeVisible = false;
    var navigationMode = false;
    var navigationBearing = null;
    var hiddenExtrusionLayers = [];
    var routeData = null;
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
        bearingFrameId = window.requestAnimationFrame(function () {
            bearingFrameId = null;
            notifyBearing();
        });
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
    }

    function ensureUserMarker() {
        if (userMarker || !map) return;
        var element = document.createElement('div');
        element.className = 'nv-user-marker';
        element.setAttribute('aria-label', 'Tu ubicación');

        var pulse = document.createElement('span');
        pulse.className = 'nv-user-marker__pulse';
        var dot = document.createElement('span');
        dot.className = 'nv-user-marker__dot';

        element.appendChild(pulse);
        element.appendChild(dot);

        userMarker = new maplibregl.Marker({
            element: element,
            anchor: 'center'
        })
            .setLngLat(
                lastLocation
                    ? [lastLocation.longitude, lastLocation.latitude]
                    : DEFAULT_CENTER
            )
            .addTo(map);
    }

    function updateUserMarker() {
        if (!map || !lastLocation) return;
        ensureUserMarker();
        if (userMarker) {
            userMarker.setLngLat([lastLocation.longitude, lastLocation.latitude]);
        }
    }

    function followCamera(animate) {
        if (!map || !isReady || !follow || !lastLocation) return;
        if (navigationMode) {
            var navOptions = {
                center: [lastLocation.longitude, lastLocation.latitude],
                zoom: Math.max(map.getZoom(), NAV_ZOOM),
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
            if (isValidHeading(navigationBearing)) {
                navOptions.bearing = navigationBearing;
            } else if (is3D && isMoving() && isValidHeading(lastLocation.heading)) {
                navOptions.bearing = lastLocation.heading;
            }
            map.easeTo(navOptions);
            return;
        }
        var options = {
            center: [lastLocation.longitude, lastLocation.latitude],
            zoom: Math.max(map.getZoom(), FOLLOW_ZOOM),
            pitch: is3D ? PITCH_3D : PITCH_2D,
            duration: animate ? 700 : 0,
            essential: true,
            padding: ZERO_PADDING
        };
        if (is3D && isMoving() && isValidHeading(lastLocation.heading)) {
            options.bearing = lastLocation.heading;
        }
        map.easeTo(options);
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
        updateUserMarker();
        followCamera(true);
    }

    function followUser() {
        follow = true;
        callHost('onFollowChanged', true);
        if (!map || !isReady) return;

        if (!lastLocation) {
            map.easeTo({
                center: DEFAULT_CENTER,
                zoom: Math.max(map.getZoom(), DEFAULT_ZOOM),
                pitch: is3D ? PITCH_3D : PITCH_2D,
                bearing: is3D ? DEFAULT_BEARING : 0,
                duration: 700,
                essential: true,
                padding: ZERO_PADDING
            });
            return;
        }

        if (navigationMode) {
            var navOptions = {
                center: [lastLocation.longitude, lastLocation.latitude],
                zoom: NAV_ZOOM,
                pitch: is3D ? NAV_PITCH : PITCH_2D,
                duration: 700,
                essential: true,
                padding: {
                    top: NAV_PADDING_TOP,
                    bottom: 0,
                    left: 0,
                    right: 0
                }
            };
            if (isValidHeading(navigationBearing)) {
                navOptions.bearing = navigationBearing;
            } else if (is3D && isMoving() && isValidHeading(lastLocation.heading)) {
                navOptions.bearing = lastLocation.heading;
            } else if (is3D) {
                navOptions.bearing = 0;
            }
            map.easeTo(navOptions);
            return;
        }

        var options = {
            center: [lastLocation.longitude, lastLocation.latitude],
            zoom: Math.max(map.getZoom(), FOLLOW_ZOOM),
            pitch: is3D ? PITCH_3D : PITCH_2D,
            duration: 700,
            essential: true,
            padding: ZERO_PADDING
        };
        if (is3D && isMoving() && isValidHeading(lastLocation.heading)) {
            options.bearing = lastLocation.heading;
        } else if (is3D) {
            options.bearing = 0;
        }
        map.easeTo(options);
    }

    function set3D(enabled) {
        is3D = !!enabled;
        if (!map || !isReady) return;

        if (map.getZoom() < GLOBE_CENTER_MAX_ZOOM) {
            globeTiltPending = is3D && !navigationMode;
        } else {
            globeTiltPending = false;
        }

        try {
            if (is3D && reliefEnabled) {
                map.setTerrain({
                    source: TERRAIN_SOURCE,
                    exaggeration: TERRAIN_EXAGGERATION
                });
                stabilizeTerrainElevationLookup();
            } else {
                map.setTerrain(null);
            }
        } catch (error) {
            console.warn('No se pudo cambiar el relieve 3D', error);
        }

        map.easeTo({
            pitch: is3D ? PITCH_3D : PITCH_2D,
            bearing: is3D ? map.getBearing() : 0,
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
                reliefEnabled ? 'visible' : 'none'
            );
        }
        try {
            if (is3D && reliefEnabled) {
                map.setTerrain({
                    source: TERRAIN_SOURCE,
                    exaggeration: TERRAIN_EXAGGERATION
                });
                stabilizeTerrainElevationLookup();
            } else {
                map.setTerrain(null);
            }
        } catch (error) {
            console.warn('No se pudo cambiar el relieve 3D', error);
        }
    }

    function applyBuildingVisibility() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'fill-extrusion') continue;
            var hideByRoute = hiddenExtrusionLayers.indexOf(layer.id) !== -1;
            map.setLayoutProperty(
                layer.id,
                'visibility',
                !buildingsEnabled || hideByRoute ? 'none' : 'visible'
            );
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
        if (elevationSyncTimerId !== null) {
            window.clearTimeout(elevationSyncTimerId);
            elevationSyncTimerId = null;
        }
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
                        'hillshade-exaggeration': 0.32,
                        'hillshade-shadow-color': '#5E5E5D',
                        'hillshade-highlight-color': '#ffffff',
                        'hillshade-accent-color': '#A8A8A7',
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
                reliefEnabled ? 'visible' : 'none'
            );
        }

        if (is3D && reliefEnabled) {
            map.setTerrain({
                source: TERRAIN_SOURCE,
                exaggeration: TERRAIN_EXAGGERATION
            });
            stabilizeTerrainElevationLookup();
        } else {
            map.setTerrain(null);
        }

        try {
            if (typeof map.setSky === 'function') {
                map.setSky({
                    'sky-color': '#D9D9D8',
                    'horizon-color': '#EFEFEE',
                    'fog-color': '#F5F5F4',
                    'sky-horizon-blend': 0.55,
                    'horizon-fog-blend': 0.6,
                    'fog-ground-blend': 0.85
                });
            }
        } catch (error) {
            console.warn('Cielo 3D no disponible', error);
        }

        try {
            if (typeof map.setLight === 'function') {
                map.setLight({
                    anchor: 'map',
                    intensity: 0.25,
                    position: [1.4, 210, 45]
                });
            }
        } catch (error) {
            console.warn('Luz 3D no disponible', error);
        }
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
        updateGlobeCentering();
        if (loadTimeoutId !== null) {
            window.clearTimeout(loadTimeoutId);
            loadTimeoutId = null;
        }
        if (lastLocation) {
            updateUserMarker();
            followCamera(false);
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

    // Los edificios extruidos se dibujan en la pasada 3D por encima de la ruta
    // y la ocultan en calles densas. Los ocultamos mientras haya una ruta.
    function hideExtrusionLayers() {
        if (!map || !isReady) return;
        var layers = (map.getStyle() && map.getStyle().layers) || [];
        for (var i = 0; i < layers.length; i++) {
            var layer = layers[i];
            if (layer.type !== 'fill-extrusion') continue;
            if (hiddenExtrusionLayers.indexOf(layer.id) === -1) {
                hiddenExtrusionLayers.push(layer.id);
            }
        }
        applyBuildingVisibility();
    }

    function restoreExtrusionLayers() {
        hiddenExtrusionLayers = [];
        applyBuildingVisibility();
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
                        'line-color': '#2B2B2A',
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
            callHost('onFollowChanged', false);
        }
    }

    function clearRoute() {
        routeData = null;
        routeVisible = false;
        if (destinationMarker) {
            destinationMarker.remove();
            destinationMarker = null;
        }
        restoreExtrusionLayers();
        if (!map) return;
        var source = map.getSource(ROUTE_SOURCE);
        if (source) {
            source.setData({ type: 'FeatureCollection', features: [] });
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
        hideExtrusionLayers();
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
        if (parsed.destination) showDestination(parsed.destination);
        if (fit) fitRoute(coordinates);
    }

    function startNavigation() {
        navigationMode = true;
        follow = true;
        callHost('onFollowChanged', true);
        updateWorldLabelVisibility();
        if (!map || !isReady) return;
        hideExtrusionLayers();
        ensureRouteLayers();
        var center = lastLocation
            ? [lastLocation.longitude, lastLocation.latitude]
            : map.getCenter();
        var options = {
            center: center,
            zoom: NAV_ZOOM,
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
        if (isValidHeading(navigationBearing)) {
            options.bearing = navigationBearing;
        } else if (is3D && lastLocation && isMoving() && isValidHeading(lastLocation.heading)) {
            options.bearing = lastLocation.heading;
        }
        map.easeTo(options);
    }

    function stopNavigation() {
        navigationMode = false;
        navigationBearing = null;
        follow = true;
        callHost('onFollowChanged', true);
        updateWorldLabelVisibility();
        if (!map || !isReady) return;
        var options = {
            center: lastLocation
                ? [lastLocation.longitude, lastLocation.latitude]
                : map.getCenter(),
            zoom: FOLLOW_ZOOM,
            pitch: is3D ? PITCH_3D : PITCH_2D,
            bearing:
                is3D && lastLocation && isMoving() && isValidHeading(lastLocation.heading)
                    ? lastLocation.heading
                    : 0,
            duration: 700,
            essential: true,
            padding: ZERO_PADDING
        };
        map.easeTo(options);
    }

    function restoreAfterStyleLoad() {
        hiddenExtrusionLayers = [];
        if (routeData) {
            hideExtrusionLayers();
            ensureRouteLayers();
            var source = map.getSource(ROUTE_SOURCE);
            if (source) source.setData(routeData);
            routeVisible = true;
        }
        if (zoneSelection) {
            ensureZoneLayers();
            updateZoneCircleGeometry();
        }
        ensureWorldOverlay();
        applyBuildingVisibility();
    }

    function setOfflineMode(enabled) {
        enabled = !!enabled;
        if (enabled === offlineMode) return;
        offlineMode = enabled;
        if (!map || !isReady) return;
        try {
            map.setStyle(offlineMode ? OFFLINE_STYLE_URL : STYLE_URL, { diff: false });
        } catch (error) {
            console.warn('No se pudo cambiar el estilo del mapa', error);
        }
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

    window.NvGps = {
        setLocation: setLocation,
        set3D: set3D,
        setBuildings: setBuildings,
        setRelief: setRelief,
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
            style: offlineMode ? OFFLINE_STYLE_URL : STYLE_URL,
            center: DEFAULT_CENTER,
            zoom: DEFAULT_ZOOM,
            pitch: PITCH_3D,
            bearing: DEFAULT_BEARING,
            minZoom: 0,
            maxZoom: 19,
            maxPitch: 60,
            attributionControl: false,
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
                updateGlobeCentering();
                if (lastLocation) updateUserMarker();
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
        if (zoneSelection) {
            updateZoneCircleGeometry();
        }
        updateGlobeCentering();
        updateWorldLabelVisibility();
        notifyMapCenter();
        scheduleElevationSync(ELEVATION_SYNC_ATTEMPTS);
    });

    map.on('idle', function () {
        if (elevationSyncTimerId === null) {
            scheduleElevationSync(6);
        }
    });

    map.on('data', function (event) {
        if (
            event &&
            event.sourceId === TERRAIN_SOURCE &&
            elevationSyncTimerId === null
        ) {
            scheduleElevationSync(8);
        }
    });

    map.on('dragstart', function () {
        if (follow) {
            follow = false;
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
