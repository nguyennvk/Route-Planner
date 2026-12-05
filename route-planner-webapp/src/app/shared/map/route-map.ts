import { Component, DestroyRef, ElementRef, afterNextRender, computed, effect, inject, input, output, signal, untracked, viewChild } from '@angular/core';
import type { Marker, Popup } from 'maplibre-gl';
import { DEFAULT_CENTER, MAP_STYLE, MapLibreMap, loadMapLibre } from './maplibre-loader';

// detail is one line of popup text, or several (e.g. address, then arrival)
export interface MapStop { label: string; title: string; detail: string | string[]; latitude: number; longitude: number; }
export interface MapRoute { id: number; fill: string; ink: string; start: [number, number] | null; stops: MapStop[]; path: [number, number][] | null; }
export interface MapDepot { name: string; latitude: number; longitude: number; }
// A van's live position. id matches its route's MapRoute id, so highlighting a route dims the other vans.
export interface MapVehicle { id: number; fill: string; ink: string; title: string; detail: string; latitude: number; longitude: number; }

type Maplibre = typeof import('maplibre-gl');
const LINE_SOURCE = 'route-lines';

// Draws routes, loose stops and depots. A route with a road path follows the roads; one without (an older
// saved plan, or OSRM couldn't route it) joins its stops in visiting order with straight segments.
@Component({
  selector: 'app-route-map',
  template: `
    <div #container class="map" role="img" [attr.aria-label]="summary()"></div>
    @if (failed()) { <p class="failed">The map couldn't load. Every stop is still listed below.</p> }
  `,
  styles: `
    :host { display: block; position: relative; }
    .map { height: var(--map-height, 420px); border-radius: var(--radius-l); border: 1px solid var(--line); background: var(--surface-sunken); overflow: hidden; }
    .failed { position: absolute; inset: 50% 0 auto; text-align: center; color: var(--ink-muted); }
  `,
})
export class RouteMap {
  readonly routes = input<MapRoute[]>([]);
  readonly looseStops = input<MapStop[]>([]);
  readonly depots = input<MapDepot[]>([]);
  readonly vehicles = input<MapVehicle[]>([]);
  // Frame vans together with the stops. Off for the planner (vans move all day and the camera would chase them);
  // on for the customer's page, where the van only shows up when it's coming to them and they want to see both
  readonly fitVehicles = input(false);
  readonly highlighted = input<number | null>(null);
  // Click-to-place (the demo planner): a click on the map itself, not on a pin, emits its coordinates.
  // While on, the camera only moves when a point is off screen, so it doesn't jump on every click
  readonly pickable = input(false);
  readonly pick = output<{ latitude: number; longitude: number }>();

  protected readonly failed = signal(false);
  protected readonly summary = computed(() => {
    const routes = this.routes();
    return routes.length ? `Map of ${routes.length} routes. Each stop is also listed on this page.` : `Map of ${this.looseStops().length} delivery stops.`;
  });

  private readonly container = viewChild.required<ElementRef<HTMLElement>>('container');
  private readonly ready = signal(false);
  private maplibre: Maplibre | null = null;
  private map: MapLibreMap | null = null;
  private markers: { routeId: number | null; marker: Marker; element: HTMLElement }[] = [];
  private popups: Popup[] = [];
  private vans = new Map<number, { marker: Marker; element: HTMLElement }>();
  private framed: [number, number][] = [];      // stops, depots and paths from the last draw(), for fitCamera()
  private lastFit = '';
  private lastFramedCount = 0;

  constructor() {
    inject(DestroyRef).onDestroy(() => this.map?.remove());
    afterNextRender(() => void this.init());

    effect(() => {
      const routes = this.routes();
      const loose = this.looseStops();
      const depots = this.depots();
      if (this.ready()) this.draw(routes, loose, depots);
    });

    // Vans have their own effect: they move every few seconds, and redrawing every stop and line for that
    // would flicker. Positions don't move the camera either, so the map doesn't jump while someone reads it.
    effect(() => {
      const vehicles = this.vehicles();
      if (this.ready()) this.drawVans(vehicles);
    });

    effect(() => {
      const pickable = this.pickable();
      if (this.ready()) this.map!.getCanvas().style.cursor = pickable ? 'crosshair' : '';
    });

    effect(() => {
      const highlighted = this.highlighted();
      if (this.ready()) this.applyHighlight(highlighted);
    });
  }

  private async init(): Promise<void> {
    try {
      this.maplibre = await loadMapLibre();
      const map = new this.maplibre.Map({
        container: this.container().nativeElement,
        style: MAP_STYLE,
        center: DEFAULT_CENTER,
        zoom: 10,
        attributionControl: { compact: true },
      });
      this.map = map;
      map.addControl(new this.maplibre.NavigationControl({ showCompass: false }));
      map.on('click', (event) => {
        // Pins are HTML on top of the canvas; a click on one bubbles here too, and shouldn't add a point
        if (!this.pickable() || (event.originalEvent.target as HTMLElement).tagName !== 'CANVAS') return;
        this.pick.emit({ latitude: event.lngLat.lat, longitude: event.lngLat.lng });
      });
      map.on('load', () => {
        map.addSource(LINE_SOURCE, { type: 'geojson', data: { type: 'FeatureCollection', features: [] } });
        // White casing under each line keeps crossing routes readable
        map.addLayer({ id: 'route-casing', type: 'line', source: LINE_SOURCE, layout: { 'line-join': 'round', 'line-cap': 'round' }, paint: { 'line-color': '#ffffff', 'line-width': 6, 'line-opacity': ['get', 'opacity'] } });
        map.addLayer({ id: 'route-line', type: 'line', source: LINE_SOURCE, layout: { 'line-join': 'round', 'line-cap': 'round' }, paint: { 'line-color': ['get', 'color'], 'line-width': 3, 'line-opacity': ['get', 'opacity'] } });
        this.ready.set(true);
      });
    } catch {
      this.failed.set(true);
    }
  }

  private draw(routes: MapRoute[], loose: MapStop[], depots: MapDepot[]): void {
    const { map, maplibre } = this;
    if (!map || !maplibre) return;

    this.markers.forEach(({ marker }) => marker.remove());
    this.popups.forEach((popup) => popup.remove());
    this.markers = [];
    this.popups = [];
    const framed: [number, number][] = [];

    const addMarker = (element: HTMLElement, routeId: number | null, lng: number, lat: number, stop?: MapStop) => {
      const marker = new maplibre.Marker({ element }).setLngLat([lng, lat]).addTo(map);
      if (stop) {
        const popup = new maplibre.Popup({ offset: 16, closeButton: false, maxWidth: '260px' }).setDOMContent(popupContent(stop));
        marker.setPopup(popup);
        this.popups.push(popup);
      }
      this.markers.push({ routeId, marker, element });
      framed.push([lng, lat]);
    };

    for (const depot of depots) {
      addMarker(depotElement(depot.name), null, depot.longitude, depot.latitude);
    }
    for (const stop of loose) {
      addMarker(stopElement(stop, '#ffffff', '#101c18', true), null, stop.longitude, stop.latitude, stop);
    }
    for (const route of routes) {
      for (const stop of route.stops) {
        addMarker(stopElement(stop, route.fill, route.ink, false), route.id, stop.longitude, stop.latitude, stop);
      }
      // The share page has a road path but no pins to frame
      framed.push(...(route.path ?? []));
    }
    // untracked: reading highlighted() here would make the draw effect rebuild every marker on each hover
    this.setLines(routes, untracked(this.highlighted));

    this.framed = framed;
    this.fitCamera();
  }

  // One place decides the camera, so draw() and drawVans() can't undo each other's framing.
  // Only moves when the set of points changes, not on every redraw
  private fitCamera(): void {
    const { map, maplibre } = this;
    if (!map || !maplibre) return;
    const bounds = new maplibre.LngLatBounds();
    for (const point of this.framed) bounds.extend(point);
    if (untracked(this.fitVehicles)) {
      for (const { marker } of this.vans.values()) bounds.extend(marker.getLngLat());
    }
    const fitKey = bounds.isEmpty() ? '' : bounds.toArray().flat().join();
    if (fitKey && fitKey !== this.lastFit) {
      this.lastFit = fitKey;
      // While picking, one added or removed point that's already on screen leaves the camera alone;
      // anything bigger (an example loaded, routes drawn) frames everything as usual
      const onePointChange = Math.abs(this.framed.length - this.lastFramedCount) === 1;
      this.lastFramedCount = this.framed.length;
      if (untracked(this.pickable) && onePointChange && this.framed.every((point) => map.getBounds().contains(point))) return;
      map.fitBounds(bounds, { padding: 56, maxZoom: 14, duration: 0 });
    }
  }

  private setLines(routes: MapRoute[], highlighted: number | null): void {
    const source = this.map?.getSource(LINE_SOURCE) as import('maplibre-gl').GeoJSONSource | undefined;
    source?.setData({
      type: 'FeatureCollection',
      features: routes.map((route) => {
        const stops = route.stops.map((stop): [number, number] => [stop.longitude, stop.latitude]);
        const coordinates = route.path ?? (route.start ? [route.start, ...stops, route.start] : stops);
        return {
          type: 'Feature',
          properties: { color: route.fill, opacity: highlighted === null || highlighted === route.id ? 0.95 : 0.15 },
          geometry: { type: 'LineString', coordinates },
        };
      }),
    });
  }

  // Moves existing van markers instead of recreating them, so an open popup stays open as the van moves
  private drawVans(vehicles: MapVehicle[]): void {
    const { map, maplibre } = this;
    if (!map || !maplibre) return;
    const seen = new Set<number>();
    for (const vehicle of vehicles) {
      seen.add(vehicle.id);
      const existing = this.vans.get(vehicle.id);
      if (existing) {
        existing.marker.setLngLat([vehicle.longitude, vehicle.latitude]);
        existing.marker.getPopup()?.setDOMContent(popupContent(vehicle));
        existing.element.setAttribute('aria-label', `${vehicle.title}, ${vehicle.detail}`);
        continue;
      }
      const element = vanElement(vehicle);
      const popup = new maplibre.Popup({ offset: 18, closeButton: false, maxWidth: '260px' }).setDOMContent(popupContent(vehicle));
      const marker = new maplibre.Marker({ element }).setLngLat([vehicle.longitude, vehicle.latitude]).setPopup(popup).addTo(map);
      this.vans.set(vehicle.id, { marker, element });
    }
    for (const [id, { marker }] of this.vans) {
      if (!seen.has(id)) {
        marker.remove();
        this.vans.delete(id);
      }
    }
    this.applyHighlight(untracked(this.highlighted));
    if (untracked(this.fitVehicles)) this.fitCamera();
  }

  private applyHighlight(highlighted: number | null): void {
    this.setLines(this.routes(), highlighted);
    for (const { routeId, element } of this.markers) {
      element.style.opacity = highlighted === null || routeId === null || routeId === highlighted ? '1' : '0.25';
    }
    for (const [id, { element }] of this.vans) {
      element.style.opacity = highlighted === null || id === highlighted ? '1' : '0.25';
    }
  }
}

// Text goes in through textContent: customer names are user data and must never be parsed as HTML
function popupContent(item: { title: string; detail: string | string[] }): HTMLElement {
  const root = document.createElement('div');
  root.className = 'map-popup';
  const title = document.createElement('strong');
  title.textContent = item.title;
  root.append(title);
  for (const line of lines(item.detail)) {
    const detail = document.createElement('span');
    detail.textContent = line;
    root.append(detail);
  }
  return root;
}

function lines(detail: string | string[]): string[] {
  return (Array.isArray(detail) ? detail : [detail]).filter((line) => line !== '');
}

function stopElement(stop: MapStop, fill: string, ink: string, loose: boolean): HTMLElement {
  const element = document.createElement('button');
  element.type = 'button';
  element.textContent = stop.label;
  element.setAttribute('aria-label', [stop.title, ...lines(stop.detail)].join(', '));
  element.style.cssText = `width:${loose ? 18 : 26}px;height:${loose ? 18 : 26}px;padding:2px 0 0;border-radius:50%;cursor:pointer;`
    + `background:${fill};color:${ink};border:2px solid ${loose ? '#55645e' : '#ffffff'};`
    + `font:700 12px/1 var(--font);box-shadow:0 1px 3px rgb(0 0 0 / 35%);transition:opacity 150ms;`;
  return element;
}

// A rounded square with a van glyph, bigger than a stop and drawn above it, so it reads as "the vehicle is here"
function vanElement(vehicle: MapVehicle): HTMLElement {
  const element = document.createElement('button');
  element.type = 'button';
  element.textContent = '🚚';
  element.setAttribute('aria-label', `${vehicle.title}, ${vehicle.detail}`);
  element.style.cssText = `width:32px;height:32px;padding:0;border-radius:9px;cursor:pointer;z-index:2;`
    + `background:${vehicle.fill};color:${vehicle.ink};border:3px solid #ffffff;`
    + `font:16px/1 var(--font);box-shadow:0 2px 6px rgb(0 0 0 / 40%);transition:opacity 150ms;`;
  return element;
}

// A parking sign: white P on a dark square. Kept dark rather than parking-sign blue, so it can't be
// mistaken for the first route's blue. The P is decoration; the label says what it is
function depotElement(name: string): HTMLElement {
  const element = document.createElement('div');
  element.title = `Depot: ${name}`;
  element.setAttribute('role', 'img');
  element.setAttribute('aria-label', `Depot: ${name}`);
  element.textContent = 'P';
  element.style.cssText = 'width:24px;height:24px;display:flex;align-items:center;justify-content:center;padding-top:2px;'
    + 'border-radius:5px;background:#101c18;border:2px solid #ffffff;box-shadow:0 1px 3px rgb(0 0 0 / 35%);'
    + 'color:#ffffff;font:800 14px/1 var(--font);';
  return element;
}
