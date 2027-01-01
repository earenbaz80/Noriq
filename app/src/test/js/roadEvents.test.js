import { beforeAll, describe, expect, test } from 'bun:test';
import { readFileSync } from 'node:fs';

let MockMap;
const markers = [];
const popups = [];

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
                click() {
                    (this.listeners.click || []).forEach((handler) =>
                        handler({ stopPropagation() {} })
                    );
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
        easeTo() {}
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
            constructor(options) {
                this.options = options;
                this.removed = false;
                popups.push(this);
            }
            setLngLat(coords) {
                this.lngLat = coords;
                return this;
            }
            setDOMContent(node) {
                this.content = node;
                return this;
            }
            addTo(map) {
                this.map = map;
                this.open = true;
                return this;
            }
            remove() {
                this.removed = true;
                this.open = false;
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

describe('Roadworks and closures layer', () => {
    test('shows markers for works and closures with their labels', () => {
        window.NvGps.setRoadEvents([
            { id: 1, kind: 'closure', lat: 47.07, lon: 15.44, label: 'Corte', name: 'Raubergasse', detail: 'Reapertura: 2027-05' },
            { id: 2, kind: 'works', lat: 47.08, lon: 15.45, label: 'Obras', name: 'Schörgelgasse', detail: '' },
        ]);
        const roadMarkers = markers.filter(
            (marker) => marker.element && marker.element.className.includes('nv-road-event-marker')
        );
        expect(roadMarkers.length).toBe(2);
        expect(roadMarkers[0].element.className).toBe('nv-road-event-marker nv-road-event-marker--closure');
        expect(roadMarkers[0].element.attributes['aria-label']).toBe('Corte · Raubergasse · Reapertura: 2027-05');
        expect(roadMarkers[1].element.className).toBe('nv-road-event-marker nv-road-event-marker--works');
        expect(roadMarkers[1].element.innerHTML).toContain('<svg');
    });

    test('shows only the next turn marker and advances it with location updates', () => {
        window.NvGps.showRoute({
            points: [
                [15.44, 47.07],
                [15.45, 47.07],
                [15.45, 47.08],
            ],
            turns: [
                { lat: 47.07, lon: 15.45, bearing: 90, type: 10 },
                { lat: 47.08, lon: 15.45, bearing: 0, type: 15 },
            ],
            cameras: [],
            speedLimits: [],
            signals: [],
        }, false);
        const turnMarkers = markers.filter(
            (marker) => marker.element && marker.element.className === 'nv-turn-marker'
        );
        expect(turnMarkers.length).toBe(2);
        expect(turnMarkers.filter((marker) => marker.element.style.display !== 'none').length).toBe(1);
        expect(turnMarkers[0].element.style.display).not.toBe('none');
        expect(turnMarkers[1].element.style.display).toBe('none');

        // Al pasar el primer giro, se muestra el segundo y se oculta el primero.
        window.NvGps.setLocation(47.078, 15.45, 5, 5, 0);
        expect(turnMarkers[0].element.style.display).toBe('none');
        expect(turnMarkers[1].element.style.display).not.toBe('none');
    });

    test('hides markers when the layer is off and removes them on empty data', () => {
        window.NvGps.setRoadEvents([
            { id: 1, kind: 'closure', lat: 47.07, lon: 15.44, label: 'Corte', name: 'Raubergasse', detail: '' },
        ]);
        window.NvGps.setRoadEventsVisible(false);
        const hidden = markers.filter(
            (marker) => marker.element && marker.element.className.includes('nv-road-event-marker')
        );
        expect(hidden.every((marker) => marker.removed)).toBe(true);

        window.NvGps.setRoadEventsVisible(true);
        const visible = markers.filter(
            (marker) => marker.element && marker.element.className.includes('nv-road-event-marker') && !marker.removed
        );
        expect(visible.length).toBe(1);

        window.NvGps.setRoadEvents([]);
        expect(visible.every((marker) => marker.removed)).toBe(true);
    });

    test('opens a popup with kind, street and note when a marker is tapped', () => {
        window.NvGps.setRoadEvents([
            { id: 1, kind: 'closure', lat: 47.07, lon: 15.44, label: 'Corte', name: 'Raubergasse', detail: 'Reapertura: 2027-05' },
            { id: 2, kind: 'works', lat: 47.08, lon: 15.45, label: 'Obras', name: 'Schörgelgasse', detail: '' },
        ]);
        const roadMarkers = markers.filter(
            (marker) => marker.element && marker.element.className.includes('nv-road-event-marker') && !marker.removed
        );
        expect(roadMarkers.length).toBe(2);
        expect(roadMarkers[0].element.attributes.role).toBe('button');

        roadMarkers[0].element.click();
        expect(popups.length).toBe(1);
        const first = popups[0];
        expect(first.open).toBe(true);
        expect(first.lngLat).toEqual([15.44, 47.07]);
        expect(first.content.className).toBe('nv-road-event-popup');
        expect(first.content.children[0].textContent).toBe('Corte · Raubergasse');
        expect(first.content.children[1].textContent).toBe('Reapertura: 2027-05');

        // Al tocar otro marcador se cierra el popup anterior y se abre el nuevo.
        roadMarkers[1].element.click();
        expect(first.removed).toBe(true);
        expect(popups.length).toBe(2);
        expect(popups[1].content.children.length).toBe(1);
        expect(popups[1].content.children[0].textContent).toBe('Obras · Schörgelgasse');

        // Al ocultar la capa se cierra el popup abierto.
        window.NvGps.setRoadEventsVisible(false);
        expect(popups[1].removed).toBe(true);
        window.NvGps.setRoadEventsVisible(true);
    });
});
