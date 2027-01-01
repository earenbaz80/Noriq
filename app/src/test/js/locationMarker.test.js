import { beforeAll, describe, expect, test } from 'bun:test';
import { readFileSync } from 'node:fs';

let MockMap;
let Marker;
const markers = [];

function setupDom() {
    const canvasContext = {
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
            return {
                addEventListener() {},
                style: {},
            };
        },
        createElement(tag) {
            if (tag === 'canvas') {
                return { width: 0, height: 0, getContext: () => canvasContext };
            }
            return {
                className: '',
                innerHTML: '',
                children: [],
                style: {},
                attributes: {},
                setAttribute(name, value) {
                    this.attributes[name] = value;
                },
                appendChild(child) {
                    this.children.push(child);
                },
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
            this.layers = [];
            this.zoom = 14.6;
            this.pitch = 55;
            this.bearing = 0;
            this.center = { lat: 19.4326, lng: -99.1332 };
            this.maxPitch = 60;
            this.padding = { top: 0, bottom: 0, left: 0, right: 0 };
            this.terrain = null;
            this.images = {};
            this.controls = [];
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
                sources: { ...this.sources },
                layers: this.layers.map((layer) => ({ ...layer })),
            };
        }
        getLayer(id) {
            return this.layers.find((layer) => layer.id === id);
        }
        getSource(id) {
            return this.sources[id];
        }
        addSource(id, spec) {
            this.sources[id] = { ...spec, setData() {} };
        }
        removeSource(id) {
            delete this.sources[id];
        }
        addLayer(layer) {
            if (this.getLayer(layer.id)) return;
            this.layers.push({ ...layer });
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
            else layer.filter = filter;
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
        easeTo() {}
        jumpTo() {}
        fitBounds() {}
        setStyle() {}
        resize() {}
    };
    Marker = class {
        constructor(options) {
            this.options = options;
            this.element = options.element;
            this.rotation = null;
            this.removed = false;
            markers.push(this);
        }
        setLngLat() {
            return this;
        }
        addTo(map) {
            this.map = map;
            return this;
        }
        remove() {
            this.removed = true;
        }
        getElement() {
            return this.element;
        }
        setRotation(degrees) {
            this.rotation = degrees;
        }
    };
    globalThis.maplibregl = {
        Map: MockMap,
        Marker,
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

function applyMarkerStyle(style) {
    // Force a change so the map always rebuilds the marker.
    window.NvGps.setLocationMarker(style === 'dot' ? 'arrow' : 'dot');
    window.NvGps.setLocationMarker(style);
    return markers[markers.length - 1];
}

beforeAll(() => {
    setupDom();
    setupMaplibre();
    const iconsScript = readFileSync(
        new URL('../../main/assets/map/markers3d.js', import.meta.url),
        'utf8'
    );
    new Function(iconsScript)();
    const mapScript = readFileSync(
        new URL('../../main/assets/map/map.js', import.meta.url),
        'utf8'
    );
    // Run the script fresh so this test does not share the module cache with other map tests.
    new Function(mapScript)();
    MockMap.instance.emit('load');
    expect(window.NvGps).toBeDefined();
});

describe('Location marker style mapping', () => {
    test('car is a fixed style and unknown styles fall back to arrow', () => {
        const car = applyMarkerStyle('car');
        expect(car.element.className).toBe('nv-user-marker nv-user-marker--car');

        const unknown = applyMarkerStyle('unknown');
        expect(unknown.element.className).toBe('nv-user-marker nv-user-marker--arrow');
        expect(unknown.element.children[0].innerHTML).toContain('id="nva-left"');
    });

    test('each style uses its own icon and marker anchoring', () => {
        const expectations = [
            { style: 'arrow', icon: 'id="nva-left"', anchor: 'center', rotationAlignment: 'map' },
            { style: 'car', icon: 'id="nv3c-body"', anchor: 'bottom', rotationAlignment: 'map', pitchAlignment: 'viewport' },
            { style: 'motorcycle', icon: 'id="nv3m-body"', anchor: 'center', rotationAlignment: 'map' },
            { style: 'bicycle', icon: 'id="nv3b-frame"', anchor: 'center', rotationAlignment: 'map' },
            { style: 'scooter', icon: 'id="nvs-deck"', anchor: 'bottom', rotationAlignment: 'viewport' },
            { style: 'transit', icon: 'id="nv3t-body"', anchor: 'bottom', rotationAlignment: 'viewport' },
            { style: 'hiking', icon: 'id="nvh-jacket"', anchor: 'bottom', rotationAlignment: 'viewport' },
            { style: 'person', icon: 'id="nv3p-jacket"', anchor: 'bottom', rotationAlignment: 'viewport' },
        ];

        for (const expected of expectations) {
            const marker = applyMarkerStyle(expected.style);
            expect(marker.element.className).toBe(
                'nv-user-marker nv-user-marker--' + expected.style
            );
            expect(marker.options.anchor).toBe(expected.anchor);
            expect(marker.options.rotationAlignment).toBe(expected.rotationAlignment);
            expect(marker.options.pitchAlignment).toBe(expected.pitchAlignment || expected.rotationAlignment);
            const icon = marker.element.children[0];
            expect(icon.className).toBe('nv-user-marker__icon');
            expect(icon.innerHTML).toContain(expected.icon);
        }
    });

    test('transit stops create tappable markers and clear with the route', () => {
        window.NvGps.showTransitStops([
            { id: 'stop-1', name: 'Parada 1', lat: 47.07, lon: 15.44 },
            { id: 'stop-2', name: 'Parada 2', lat: 47.071, lon: 15.441 },
        ]);
        const stopMarkers = markers.filter(
            (marker) => marker.element && marker.element.className === 'nv-transit-stop-marker'
        );
        expect(stopMarkers.length).toBe(2);
        expect(stopMarkers[0].options.anchor).toBe('center');
        expect(stopMarkers[0].element.attributes['aria-label']).toBe('Parada 1');
        expect(stopMarkers[0].element.attributes.role).toBe('button');

        window.NvGps.clearRoute();
        expect(stopMarkers.every((marker) => marker.removed)).toBe(true);
    });

    test('dot style builds the pulse dot without an icon', () => {
        const marker = applyMarkerStyle('dot');
        expect(marker.element.className).toBe('nv-user-marker nv-user-marker--dot');
        expect(marker.options.anchor).toBe('center');
        expect(marker.options.rotationAlignment).toBe('viewport');
        expect(marker.options.pitchAlignment).toBe('viewport');
        expect(marker.element.children.map((child) => child.className)).toEqual([
            'nv-user-marker__pulse',
            'nv-user-marker__dot',
        ]);
    });
});
