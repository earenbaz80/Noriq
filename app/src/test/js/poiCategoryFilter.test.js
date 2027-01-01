import { beforeAll, describe, expect, test } from 'bun:test';

const ALL_CATEGORIES = 'food,fuel,parking,lodging,health,shopping,transit,leisure';

const ORIGINAL_LAYERS = [
    {
        id: 'background',
        type: 'background',
        paint: { 'background-color': '#f8f4f0' },
    },
    {
        id: 'park',
        type: 'fill',
        'source-layer': 'park',
        paint: { 'fill-color': '#d8e8c8' },
    },
    {
        id: 'road_minor',
        type: 'line',
        'source-layer': 'transportation',
        paint: { 'line-color': '#fff', 'line-width': 2 },
    },
    {
        id: 'road_secondary_tertiary',
        type: 'line',
        'source-layer': 'transportation',
        paint: {
            'line-color': '#fff',
            'line-width': ['interpolate', ['linear'], ['zoom'], 12, 1, 18, 4],
        },
    },
    {
        id: 'building',
        type: 'fill',
        'source-layer': 'building',
        paint: { 'fill-color': 'hsl(35,8%,85%)', 'fill-outline-color': 'hsl(35,6%,79%)' },
    },
    {
        id: 'poi_r20',
        type: 'symbol',
        'source-layer': 'poi',
        filter: ['!=', ['get', 'class'], 'railway'],
        layout: { visibility: 'visible' },
        paint: { 'text-color': '#666', 'text-halo-color': 'rgba(255,255,255,0.8)' },
    },
    {
        id: 'poi_r1',
        type: 'symbol',
        'source-layer': 'poi',
        layout: { visibility: 'visible' },
        paint: { 'text-color': '#666' },
    },
    {
        id: 'poi_transit',
        type: 'symbol',
        'source-layer': 'poi',
        layout: { visibility: 'visible' },
        paint: { 'text-color': '#666' },
    },
    {
        id: 'label_city',
        type: 'symbol',
        'source-layer': 'place',
        paint: { 'text-color': '#333' },
    },
    {
        id: 'road_label',
        type: 'symbol',
        'source-layer': 'transportation_name',
        layout: { visibility: 'visible' },
        paint: { 'text-color': '#444' },
    },
    {
        id: 'water_label',
        type: 'symbol',
        'source-layer': 'water_name',
        layout: { visibility: 'visible' },
        paint: { 'text-color': '#356' },
    },
];

let MockMap;

function clone(value) {
    return value === undefined ? undefined : JSON.parse(JSON.stringify(value));
}

function setupDom() {
    const context = {
        beginPath() {},
        moveTo() {},
        lineTo() {},
        closePath() {},
        fill() {},
        stroke() {},
        fillStyle: '',
        strokeStyle: '',
        lineWidth: 0,
        lineJoin: '',
        getImageData() {
            return { width: 16, height: 16, data: new Uint8Array(16 * 16 * 4) };
        },
    };
    globalThis.document = {
        body: { classList: { toggle() {}, add() {}, remove() {} } },
        getElementById() {
            return { addEventListener() {}, style: {} };
        },
        createElement(tag) {
            if (tag === 'canvas') {
                return { width: 0, height: 0, getContext: () => context };
            }
            return {
                className: '',
                textContent: '',
                style: {},
                setAttribute() {},
                appendChild() {},
                addEventListener() {},
                classList: { add() {}, remove() {}, toggle() {} },
            };
        },
    };
}

function setupMaplibre() {
    MockMap = class {
        constructor() {
            this.handlers = {};
            this.sources = {
                openmaptiles: { type: 'vector', setData() {} },
            };
            this.layers = clone(ORIGINAL_LAYERS);
            this.zoom = 14.6;
            this.pitch = 55;
            this.bearing = 0;
            this.center = { lat: 19.4326, lng: -99.1332 };
            this.maxPitch = 60;
            this.padding = { top: 0, bottom: 0, left: 0, right: 0 };
            this.terrain = null;
            this.images = {};
            this.controls = [];
            this.easeCalls = [];
            this.jumpCalls = [];
            MockMap.instance = this;
        }
        on(event, handler) {
            (this.handlers[event] || (this.handlers[event] = [])).push(handler);
        }
        emit(event) {
            (this.handlers[event] || []).forEach((handler) => handler({}));
        }
        getStyle() {
            return {
                sources: clone(this.sources),
                layers: clone(this.layers),
            };
        }
        getLayer(id) {
            return this.layers.find((layer) => layer.id === id);
        }
        getSource(id) {
            return this.sources[id];
        }
        addSource(id, spec) {
            this.sources[id] = {
                ...clone(spec),
                setData() {},
            };
        }
        removeSource(id) {
            delete this.sources[id];
        }
        addLayer(layer) {
            if (this.getLayer(layer.id)) return;
            this.layers.push(clone(layer));
        }
        removeLayer(id) {
            this.layers = this.layers.filter((layer) => layer.id !== id);
        }
        setLayoutProperty(id, prop, value) {
            const layer = this.getLayer(id);
            if (!layer) return;
            layer.layout = layer.layout || {};
            layer.layout[prop] = value;
        }
        getLayoutProperty(id, prop) {
            const layer = this.getLayer(id);
            return layer && layer.layout ? layer.layout[prop] : undefined;
        }
        setPaintProperty(id, prop, value) {
            const layer = this.getLayer(id);
            if (!layer) return;
            layer.paint = layer.paint || {};
            layer.paint[prop] = value;
        }
        getPaintProperty(id, prop) {
            const layer = this.getLayer(id);
            return layer && layer.paint ? layer.paint[prop] : undefined;
        }
        setFilter(id, filter) {
            const layer = this.getLayer(id);
            if (!layer) return;
            if (filter === undefined || filter === null) delete layer.filter;
            else layer.filter = clone(filter);
        }
        getFilter(id) {
            const layer = this.getLayer(id);
            return layer ? layer.filter : undefined;
        }
        hasImage(id) {
            return !!this.images[id];
        }
        addImage(id, image) {
            this.images[id] = image;
        }
        addControl(control, position) {
            this.controls.push({ control, position });
        }
        removeControl(control) {
            this.controls = this.controls.filter((item) => item.control !== control);
        }
        getZoom() {
            return this.zoom;
        }
        getPitch() {
            return this.pitch;
        }
        getBearing() {
            return this.bearing;
        }
        getCenter() {
            return this.center;
        }
        getMaxPitch() {
            return this.maxPitch;
        }
        setMaxPitch(value) {
            this.maxPitch = value;
        }
        isMoving() {
            return false;
        }
        getPadding() {
            return this.padding;
        }
        setPadding(value) {
            this.padding = value;
        }
        setTerrain(value) {
            this.terrain = value;
        }
        setProjection() {}
        setSky() {}
        setLight() {}
        easeTo(options) {
            this.easeCalls.push(options);
        }
        jumpTo(options) {
            this.jumpCalls.push(options);
        }
        fitBounds() {}
        setStyle() {}
        resize() {}
    };
    globalThis.maplibregl = {
        Map: MockMap,
        Marker: class {
            setLngLat() {
                return this;
            }
            addTo() {
                return this;
            }
            remove() {}
            getElement() {
                return null;
            }
        },
        LngLatBounds: class {
            extend() {
                return this;
            }
        },
        ScaleControl: class {
            constructor(options) {
                this.options = options;
            }
        },
    };
    globalThis.window = {
        maplibregl: globalThis.maplibregl,
        location: { href: 'https://appassets.androidplatform.net/assets/map/index.html' },
        setTimeout: () => 1,
        clearTimeout() {},
        setInterval: () => 1,
        clearInterval() {},
        requestAnimationFrame: () => 1,
        addEventListener() {},
    };
}

function matchesFilter(expression, properties) {
    if (typeof expression === 'boolean') return expression;
    if (!Array.isArray(expression)) return false;
    const [op, ...args] = expression;
    if (op === 'all') return args.every((item) => matchesFilter(item, properties));
    if (op === 'any') return args.some((item) => matchesFilter(item, properties));
    if (op === '!') return !matchesFilter(args[0], properties);
    if (op === 'get') return properties[args[0]];
    if (op === 'literal') return args[0];
    if (op === 'in') {
        const needle = resolveValue(args[0], properties);
        const haystack = resolveValue(args[1], properties);
        return Array.isArray(haystack) && haystack.includes(needle);
    }
    if (op === '==') return resolveValue(args[0], properties) === resolveValue(args[1], properties);
    if (op === '!=') return resolveValue(args[0], properties) !== resolveValue(args[1], properties);
    throw new Error('Unsupported filter operator: ' + op);
}

function resolveValue(expression, properties) {
    if (Array.isArray(expression)) {
        const [op, ...args] = expression;
        if (op === 'get') return properties[args[0]];
        if (op === 'literal') return args[0];
        throw new Error('Unsupported value operator: ' + op);
    }
    return expression;
}

function poiMatches(map, layerId, poiClass) {
    return matchesFilter(map.getLayer(layerId).filter, { class: poiClass });
}

beforeAll(async () => {
    setupDom();
    setupMaplibre();
    await import('../../main/assets/map/map.js');
    MockMap.instance.emit('load');
    expect(window.NvGps).toBeDefined();
});

describe('POI category filter with day and night themes', () => {
    test('day mode filters POI classes and restores base filters when all categories are active', () => {
        window.NvGps.setTheme('day');
        window.NvGps.setPoiCategories('food');

        const map = MockMap.instance;
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'fuel')).toBe(false);
        // Classes without a category stay visible; the layer base filter still applies.
        expect(poiMatches(map, 'poi_r20', 'police')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'railway')).toBe(false);
        expect(poiMatches(map, 'poi_r1', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r1', 'fuel')).toBe(false);

        window.NvGps.setPoiCategories('');
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(false);
        expect(poiMatches(map, 'poi_r1', 'fuel')).toBe(false);

        window.NvGps.setPoiCategories(ALL_CATEGORIES);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'railway')).toBe(false);
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(false);
        expect(poiMatches(map, 'poi_r1', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r1', 'bus')).toBe(false);
        expect(map.getPaintProperty('poi_r1', 'text-color')).toBe('#666');
        expect(map.getPaintProperty('park', 'fill-color')).toBe('#CFE2B4');
    });

    test('night mode keeps the category filter and changes colors; day mode restores both', () => {
        const map = MockMap.instance;
        window.NvGps.setTheme('day');
        window.NvGps.setPoiCategories('fuel');

        const dayFilter20 = map.getLayer('poi_r20').filter;
        const dayFilter1 = map.getLayer('poi_r1').filter;
        expect(poiMatches(map, 'poi_r20', 'fuel')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(false);

        window.NvGps.setTheme('night');

        expect(map.getLayer('poi_r20').filter).toEqual(dayFilter20);
        expect(map.getLayer('poi_r1').filter).toEqual(dayFilter1);
        expect(poiMatches(map, 'poi_r20', 'fuel')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(false);
        expect(poiMatches(map, 'poi_r1', 'fuel')).toBe(true);
        expect(poiMatches(map, 'poi_r1', 'restaurant')).toBe(false);

        expect(map.getPaintProperty('poi_r20', 'text-color')).not.toBe('#666');
        expect(map.getPaintProperty('park', 'fill-color')).toBe('#163321');
        expect(map.getPaintProperty('road_minor', 'line-color')).toBe('#7f8a99');

        // The filter still works while night mode is active.
        window.NvGps.setPoiCategories('leisure');
        const nightLeisureFilter20 = clone(map.getLayer('poi_r20').filter);
        const nightLeisureFilter1 = clone(map.getLayer('poi_r1').filter);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(false);
        expect(poiMatches(map, 'poi_r20', 'park')).toBe(true);
        expect(map.getPaintProperty('poi_r20', 'text-color')).not.toBe('#666');

        window.NvGps.setTheme('day');
        expect(map.getLayer('poi_r20').filter).toEqual(nightLeisureFilter20);
        expect(map.getLayer('poi_r1').filter).toEqual(nightLeisureFilter1);
        expect(poiMatches(map, 'poi_r20', 'park')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(false);
        expect(map.getPaintProperty('poi_r1', 'text-color')).toBe('#666');
        expect(map.getPaintProperty('park', 'fill-color')).toBe('#CFE2B4');

        window.NvGps.setPoiCategories(ALL_CATEGORIES);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'railway')).toBe(false);
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(false);
        expect(poiMatches(map, 'poi_r1', 'restaurant')).toBe(true);
        expect(poiMatches(map, 'poi_r1', 'bus')).toBe(false);
    });

    test('street and place names can be hidden without affecting POIs', () => {
        const map = MockMap.instance;
        window.NvGps.setStreetNames(true);
        window.NvGps.setPlaceNames(true);
        expect(map.getLayoutProperty('road_label', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('label_city', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('water_label', 'visibility')).toBe('visible');

        window.NvGps.setStreetNames(false);
        expect(map.getLayoutProperty('road_label', 'visibility')).toBe('none');
        expect(map.getLayoutProperty('label_city', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('water_label', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('poi_r20', 'visibility')).toBe('visible');

        window.NvGps.setStreetNames(true);
        window.NvGps.setPlaceNames(false);
        expect(map.getLayoutProperty('road_label', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('label_city', 'visibility')).toBe('none');
        expect(map.getLayoutProperty('water_label', 'visibility')).toBe('none');
        expect(map.getLayoutProperty('poi_r1', 'visibility')).toBe('visible');

        window.NvGps.setPlaceNames(true);
        expect(map.getLayoutProperty('label_city', 'visibility')).toBe('visible');
        expect(map.getLayoutProperty('water_label', 'visibility')).toBe('visible');
    });

    test('transit stops show only in the transit profile', () => {
        const map = MockMap.instance;
        window.NvGps.setPois(true);
        window.NvGps.setPoiCategories(ALL_CATEGORIES);

        window.NvGps.setVehicleProfile('car');
        expect(map.getLayoutProperty('poi_transit', 'visibility')).toBe('none');
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(false);

        window.NvGps.setVehicleProfile('transit');
        expect(map.getLayoutProperty('poi_transit', 'visibility')).toBe('visible');
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(true);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(true);

        // En el perfil transporte las paradas siguen la categoría «transit».
        window.NvGps.setPoiCategories('food');
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(false);
        expect(poiMatches(map, 'poi_r20', 'restaurant')).toBe(true);
        window.NvGps.setPoiCategories(ALL_CATEGORIES);
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(true);

        window.NvGps.setVehicleProfile('car');
        expect(map.getLayoutProperty('poi_transit', 'visibility')).toBe('none');
        expect(poiMatches(map, 'poi_r20', 'bus')).toBe(false);
    });

    test('car navigation widens roads and restores them on stop', () => {
        const map = MockMap.instance;
        window.NvGps.setVehicleProfile('car');
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
        const zoomWidth = ['interpolate', ['linear'], ['zoom'], 12, 1, 18, 4];
        expect(map.getPaintProperty('road_secondary_tertiary', 'line-width')).toEqual(zoomWidth);

        window.NvGps.startNavigation();
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(3.6);
        // Una expresión con zoom sigue siendo un 'interpolate' de nivel superior.
        expect(map.getPaintProperty('road_secondary_tertiary', 'line-width')).toEqual([
            'interpolate', ['linear'], ['zoom'], 12, 1.8, 18, 7.2,
        ]);

        window.NvGps.stopNavigation();
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
        expect(map.getPaintProperty('road_secondary_tertiary', 'line-width')).toEqual(zoomWidth);
    });

    test('road widening stays off for other profiles even while navigating', () => {
        const map = MockMap.instance;

        for (const profile of ['motorcycle', 'bicycle', 'pedestrian', 'hiking', 'transit']) {
            window.NvGps.setVehicleProfile(profile);
            expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
            expect(map.getPaintProperty('road_secondary_tertiary', 'line-width')[4]).toBe(1);
            window.NvGps.startNavigation();
            expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
            expect(map.getPaintProperty('road_secondary_tertiary', 'line-width')[4]).toBe(1);
            window.NvGps.stopNavigation();
            expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
        }
    });

    test('road widening follows the profile when it changes during navigation', () => {
        const map = MockMap.instance;
        window.NvGps.setVehicleProfile('car');
        window.NvGps.startNavigation();
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(3.6);

        window.NvGps.setVehicleProfile('bicycle');
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);

        window.NvGps.setVehicleProfile('car');
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(3.6);

        window.NvGps.stopNavigation();
        expect(map.getPaintProperty('road_minor', 'line-width')).toBe(2);
    });

    test('navigation zoom boost applies only to the car profile', () => {
        const map = MockMap.instance;

        for (const profile of ['motorcycle', 'bicycle', 'pedestrian', 'hiking', 'transit']) {
            map.easeCalls.length = 0;
            window.NvGps.setVehicleProfile(profile);
            window.NvGps.startNavigation();
            expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBe(17.2);
            window.NvGps.stopNavigation();
            expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBe(16.5);
        }

        map.easeCalls.length = 0;
        window.NvGps.setVehicleProfile('car');
        window.NvGps.startNavigation();
        expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBe(18);
        window.NvGps.stopNavigation();
        expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBe(16.5);
    });

    test('scale control can be shown, hidden and changes units', () => {
        const map = MockMap.instance;
        window.NvGps.setScale(true, 'metric');
        expect(map.controls).toHaveLength(1);
        expect(map.controls[0].position).toBe('bottom-left');
        expect(map.controls[0].control.options.unit).toBe('metric');

        window.NvGps.setScale(false, 'metric');
        expect(map.controls).toHaveLength(0);

        window.NvGps.setScale(true, 'imperial');
        expect(map.controls).toHaveLength(1);
        expect(map.controls[0].control.options.unit).toBe('imperial');
    });
});
