import { beforeAll, describe, expect, test } from 'bun:test';
import { readFileSync } from 'node:fs';

let MockMap;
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
            return { addEventListener() {}, style: {} };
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
                listeners: {},
                addEventListener(type, handler) {
                    (this.listeners[type] || (this.listeners[type] = [])).push(handler);
                },
                classList: { add() {}, remove() {}, toggle() {} },
            };
        },
    };
}

function setupMaplibre() {
    MockMap = class {
        constructor() {
            this.handlers = {};
            this.sources = { openmaptiles: { type: 'vector', setData() {} } };
            this.layers = [];
            this.zoom = 14.6;
            this.pitch = 55;
            this.bearing = 0;
            this.center = { lat: 47.07, lng: 15.44 };
            this.maxPitch = 60;
            this.padding = { top: 0, bottom: 0, left: 0, right: 0 };
            this.terrain = null;
            this.images = {};
            this.controls = [];
            this.easeCalls = [];
            MockMap.instance = this;
        }
        on(event, handler) {
            (this.handlers[event] || (this.handlers[event] = [])).push(handler);
        }
        emit(event) {
            (this.handlers[event] || []).forEach((handler) => handler({}));
        }
        getStyle() {
            return { sources: { ...this.sources }, layers: this.layers.map((layer) => ({ ...layer })) };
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
        easeTo(options) {
            this.easeCalls.push(options);
        }
        jumpTo() {}
        fitBounds() {}
        setStyle() {}
        resize() {}
    };
    globalThis.maplibregl = {
        Map: MockMap,
        Marker: class {
            constructor(options) {
                this.options = options;
                this.element = options.element;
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
        Popup: class {
            setLngLat() {
                return this;
            }
            setDOMContent() {
                return this;
            }
            addTo() {
                return this;
            }
            remove() {}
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

beforeAll(() => {
    setupDom();
    setupMaplibre();
    const mapScript = readFileSync(
        new URL('../../main/assets/map/map.js', import.meta.url),
        'utf8'
    );
    new Function(mapScript)();
    MockMap.instance.emit('load');
    expect(window.NvGps).toBeDefined();
});

describe('Autozoom', () => {
    test('calculates zoom from speed and maneuver distance', () => {
        const zoom = window.NvGps.autozoomZoom;
        expect(zoom(18, 0, null, true)).toBeCloseTo(17.6, 5);
        expect(zoom(18, 30, null, true)).toBeCloseTo(17.6, 5);
        expect(zoom(18, 110, null, true)).toBeCloseTo(15.6, 5);
        expect(zoom(18, 70, null, true)).toBeCloseTo(16.6, 5);
        expect(zoom(18, 30, 100, true)).toBeCloseTo(18.2, 5);
        expect(zoom(18, 110, 100, true)).toBeCloseTo(16.2, 5);
        expect(zoom(18, 110, 400, true)).toBeCloseTo(15.6, 5);
        expect(zoom(18, 40, null, false)).toBe(18);
        expect(zoom(17.2, 110, 100, false)).toBe(17.2);
    });

    test('applies autozoom at navigation start only when enabled with context', () => {
        const map = MockMap.instance;
        window.NvGps.setVehicleProfile('car');
        window.NvGps.setAutozoom(true);
        window.NvGps.setNavigationContext(110, null);
        window.NvGps.startNavigation();
        expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBeCloseTo(15.6, 5);
        window.NvGps.stopNavigation();

        window.NvGps.setAutozoom(false);
        window.NvGps.setNavigationContext(110, null);
        window.NvGps.startNavigation();
        expect(map.easeCalls[map.easeCalls.length - 1].zoom).toBe(18);
        window.NvGps.stopNavigation();
        window.NvGps.setAutozoom(true);
    });
});

describe('Traffic sign markers', () => {
    test('shows stop and give way markers and clears them when updated or hidden', () => {
        window.NvGps.setTrafficSigns([
            { id: 1, lat: 47.07, lon: 15.44, kind: 'stop' },
            { id: 2, lat: 47.08, lon: 15.45, kind: 'give_way' },
            { id: 3, lat: 47.09, lon: 15.46, kind: 'unknown' },
        ]);
        const signMarkers = () => markers.filter(
            (marker) => marker.element && marker.element.className.includes('nv-traffic-sign-marker')
        );
        expect(signMarkers().length).toBe(2);
        expect(signMarkers()[0].element.className).toBe('nv-traffic-sign-marker nv-traffic-sign-marker--stop');
        expect(signMarkers()[1].element.className).toBe('nv-traffic-sign-marker nv-traffic-sign-marker--give_way');
        expect(signMarkers()[0].element.innerHTML).toContain('<svg');
        expect(signMarkers()[1].element.attributes['aria-label']).toBe('Ceda el paso');

        window.NvGps.setTrafficSigns([
            { id: 4, lat: 47.1, lon: 15.5, kind: 'stop' },
        ]);
        expect(signMarkers().filter((marker) => !marker.removed).length).toBe(1);

        window.NvGps.setTrafficSignsVisible(false);
        expect(signMarkers().every((marker) => marker.removed)).toBe(true);

        window.NvGps.setTrafficSignsVisible(true);
        expect(signMarkers().filter((marker) => !marker.removed).length).toBe(1);

        window.NvGps.setTrafficSigns([]);
        expect(signMarkers().every((marker) => marker.removed)).toBe(true);
    });
});
