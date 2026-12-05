import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Api } from '../../core/api';
import { errorMessage } from '../../core/errors';
import { DemoPlace, DemoRoute, DemoSolveResponse } from '../../core/models';
import { Session } from '../../core/session';
import { Brand } from '../../shared/brand';
import { Icon } from '../../shared/icon';
import { MapDepot, MapRoute, MapStop, RouteMap } from '../../shared/map/route-map';
import { ROUTE_COLORS, decodePath } from '../planning/plan-view';

// A point the visitor added: from the address search, a click on the map, or the example
interface Point { label: string; latitude: number; longitude: number; }

const MAX_STOPS = 25;       // DemoSolveRequest's limit
const VAN_CHOICES = [1, 2, 3];

// One click away from a result: a depot and 20 stops around downtown Toronto, enough that one van can't do them all by noon
const EXAMPLE_DEPOT: Point = { label: 'Depot, Liberty Village', latitude: 43.6383, longitude: -79.4197 };
const EXAMPLE_STOPS: Point[] = [
  { label: 'Downtown', latitude: 43.6532, longitude: -79.3832 },
  { label: "Queen's Park", latitude: 43.6677, longitude: -79.3948 },
  { label: 'Harbourfront', latitude: 43.6426, longitude: -79.3871 },
  { label: 'Yorkville', latitude: 43.6708, longitude: -79.3863 },
  { label: 'Kensington Market', latitude: 43.6547, longitude: -79.4 },
  { label: 'Casa Loma', latitude: 43.6763, longitude: -79.4108 },
  { label: 'St. Lawrence', latitude: 43.6487, longitude: -79.3716 },
  { label: 'Cabbagetown', latitude: 43.6667, longitude: -79.364 },
  { label: 'High Park', latitude: 43.6465, longitude: -79.4637 },
  { label: 'Deer Park', latitude: 43.6876, longitude: -79.3936 },
  { label: 'Dufferin Grove', latitude: 43.6559, longitude: -79.4357 },
  { label: 'The Danforth', latitude: 43.6788, longitude: -79.3448 },
  { label: 'Leslieville', latitude: 43.6626, longitude: -79.333 },
  { label: 'The Junction', latitude: 43.6655, longitude: -79.47 },
  { label: 'Little Italy', latitude: 43.6553, longitude: -79.418 },
  { label: 'Rosedale', latitude: 43.6797, longitude: -79.378 },
  { label: 'Corktown', latitude: 43.6537, longitude: -79.3591 },
  { label: 'Forest Hill', latitude: 43.695, longitude: -79.414 },
  { label: 'Roncesvalles', latitude: 43.648, longitude: -79.449 },
  { label: 'The Annex', latitude: 43.67, longitude: -79.405 },
];

// The landing page's "try it" planner: no account, nothing saved. Same solver as /plan, but the only inputs are
// places and a number of vans; everything else (shift hours, time per stop, prices) is a fixed typical value.
@Component({
  selector: 'app-demo-planner',
  imports: [RouterLink, Brand, Icon, RouteMap],
  templateUrl: './demo-planner.html',
  styleUrl: './demo-planner.css',
})
export class DemoPlanner {
  private readonly api = inject(Api);
  protected readonly session = inject(Session);

  protected readonly maxStops = MAX_STOPS;
  protected readonly vanChoices = VAN_CHOICES;

  protected readonly depot = signal<Point | null>(null);
  protected readonly stops = signal<Point[]>([]);
  protected readonly vehicles = signal(2);
  protected readonly full = computed(() => this.depot() !== null && this.stops().length >= MAX_STOPS);
  protected readonly canPlan = computed(() => this.depot() !== null && this.stops().length > 0);

  // Address search. Runs on submit, not on every keystroke: each search is a paid lookup
  protected readonly query = signal('');
  protected readonly places = signal<DemoPlace[] | null>(null);    // null: nothing searched yet
  protected readonly searching = signal(false);
  protected readonly searchError = signal<string | null>(null);

  protected readonly solving = signal(false);
  protected readonly solveError = signal<string | null>(null);
  protected readonly result = signal<DemoSolveResponse | null>(null);
  protected readonly highlighted = signal<number | null>(null);

  // ---- What the map shows ----

  protected readonly mapDepots = computed((): MapDepot[] => {
    const depot = this.depot();
    return depot ? [{ name: depot.label, latitude: depot.latitude, longitude: depot.longitude }] : [];
  });

  // Each van's stops in driving order, numbered along its route, in its color
  protected readonly mapRoutes = computed((): MapRoute[] => {
    const result = this.result();
    const depot = this.depot();
    if (!result || !depot) return [];
    return result.routes.map((route) => {
      const color = this.color(route.vehicle);
      return {
        id: route.vehicle,
        fill: color.fill,
        ink: color.ink,
        start: [depot.longitude, depot.latitude],
        stops: route.stops.map((index, position): MapStop => ({
          label: String(position + 1),
          title: this.stops()[index].label,
          detail: `Van ${route.vehicle}, arrives ${route.arrivals[position]}`,
          latitude: this.stops()[index].latitude,
          longitude: this.stops()[index].longitude,
        })),
        path: route.geometry ? decodePath(route.geometry) : null,
      };
    });
  });

  // Before planning: every stop, numbered as listed. After: only stops the plan couldn't fit
  protected readonly mapLooseStops = computed((): MapStop[] => {
    const result = this.result();
    const indexes = result ? result.unassigned : this.stops().map((_, index) => index);
    return indexes.map((index) => ({
      label: String(index + 1),
      title: this.stops()[index].label,
      detail: result ? 'Not on any route' : `Stop ${index + 1}`,
      latitude: this.stops()[index].latitude,
      longitude: this.stops()[index].longitude,
    }));
  });

  // Commas, not " · ": the font's middle dot sits so close to the next word that it reads as squashed
  protected readonly totalsLine = computed(() => {
    const result = this.result();
    if (!result) return '';
    const vans = result.routes.length;
    const km = result.routes.reduce((sum, route) => sum + route.distanceKm, 0);
    const back = result.routes.map((route) => route.returns).sort().at(-1);
    return [`${vans} ${vans === 1 ? 'van' : 'vans'}`, `${km.toFixed(1)} km`, `all back by ${back}`].join(', ');
  });

  // Vans that come back after the end of the demo's working day: the plan is still valid, they're paid overtime
  protected readonly overtime = computed(() => {
    const result = this.result();
    if (!result) return null;
    const late = result.routes.filter((route) => route.returns > result.shiftEnd).length;
    if (!late) return null;
    return late === 1
      ? `One van works past ${result.shiftEnd} and is paid overtime. Try one more van.`
      : `${late} vans work past ${result.shiftEnd} and are paid overtime. Try one more van.`;
  });

  // ---- Adding and removing points ----

  // The first point is the depot; after that, stops
  protected addPoint(point: Point): void {
    if (!this.depot()) {
      this.depot.set(point);
    } else if (this.stops().length < MAX_STOPS) {
      this.stops.update((stops) => [...stops, point]);
    } else {
      return;
    }
    this.changed();
  }

  protected pickOnMap(at: { latitude: number; longitude: number }): void {
    const isDepot = !this.depot();
    this.addPoint({ label: isDepot ? 'Depot (pinned)' : `Pinned stop ${this.stops().length + 1}`, ...at });
  }

  protected removeDepot(): void {
    this.depot.set(null);
    this.changed();
  }

  protected removeStop(index: number): void {
    this.stops.update((stops) => stops.filter((_, i) => i !== index));
    this.changed();
  }

  protected clearAll(): void {
    this.depot.set(null);
    this.stops.set([]);
    this.changed();
  }

  protected useExample(): void {
    this.depot.set(EXAMPLE_DEPOT);
    this.stops.set(EXAMPLE_STOPS);
    this.vehicles.set(2);
    this.changed();
  }

  protected setVehicles(count: number): void {
    this.vehicles.set(count);
    this.changed();
  }

  // Any edit makes the routes on screen out of date
  private changed(): void {
    this.result.set(null);
    this.solveError.set(null);
    this.highlighted.set(null);
  }

  // ---- Address search ----

  protected search(event: Event): void {
    event.preventDefault();
    const query = this.query().trim();
    if (!query || this.searching()) return;
    this.searching.set(true);
    this.searchError.set(null);
    this.api.demoPlaces(query).subscribe({
      next: (places) => {
        this.searching.set(false);
        this.places.set(places);
      },
      error: (error: unknown) => {
        this.searching.set(false);
        this.places.set(null);
        this.searchError.set(errorMessage(error));
      },
    });
  }

  protected choosePlace(place: DemoPlace): void {
    this.addPoint({ label: place.label, latitude: place.latitude, longitude: place.longitude });
    this.places.set(null);
    this.query.set('');
  }

  // ---- Planning ----

  protected plan(): void {
    const depot = this.depot();
    if (!depot || !this.stops().length || this.solving()) return;
    this.solving.set(true);
    this.solveError.set(null);
    this.api.demoSolve({
      depot: { latitude: depot.latitude, longitude: depot.longitude },
      stops: this.stops().map(({ latitude, longitude }) => ({ latitude, longitude })),
      vehicles: this.vehicles(),
    }).subscribe({
      next: (result) => {
        this.solving.set(false);
        this.result.set(result);
      },
      error: (error: unknown) => {
        this.solving.set(false);
        this.solveError.set(errorMessage(error));
      },
    });
  }

  // ---- Display helpers ----

  protected color(vehicle: number) { return ROUTE_COLORS[(vehicle - 1) % ROUTE_COLORS.length]; }
  protected stopLabel(index: number): string { return this.stops()[index].label; }
  protected routeFacts(route: DemoRoute): string {
    return [`${route.stops.length} stops`, `${route.distanceKm.toFixed(1)} km`, this.duration(route.minutes)].join(', ');
  }

  protected duration(minutes: number): string {
    const hours = Math.floor(minutes / 60);
    return hours ? `${hours} h ${minutes % 60} min` : `${minutes} min`;
  }
}
