import { AssignmentStatus, Depot, PlanRoute, StopStatus, Vehicle } from '../../core/models';
import { companyLocalToInstant, dateInZone } from '../../core/time';
import { nextStopId } from '../../shared/stop-actions';
import { decodePath } from '../planning/plan-view';

export interface DriverStopView {
  stopId: number;
  sequence: number;
  address: string;
  latitude: number | null;
  longitude: number | null;
  arrival: string | null;
  departure: string | null;
  minutesLate: number;
  status: StopStatus;
  failureReason: string | null;
}

export interface DriverRouteView {
  routeId: number;
  vehicleName: string;
  depot: Depot | null;
  date: string | null;            // the company's calendar day of the first stop
  firstArrival: string | null;
  lastDeparture: string | null;
  stops: DriverStopView[];
  path: [number, number][] | null;
  lateCount: number;
  unplacedCount: number;          // stops with no pin, listed but not on the map
  openCount: number;              // stops still waiting for the driver's answer
  nextStopId: number | null;      // the stop to drive to now; null unless the route is in progress
  assignmentStatus: AssignmentStatus;
  rejectionReason: string | null;
  answerOpen: boolean;
  startedAt: string | null;       // company wall clock, as the API sends it
  finishedAt: string | null;
}

export interface DriverLookups {
  vehicles: Vehicle[];
  depots: Depot[];
}

// GET /drivers/me/routes covers every company the driver works for, and a route carries ids, not the company.
// A route belongs to this company when its vehicle is one of the company's. Each stop brings its own address
// text and pin, so the driver never needs the company's full address list (owners only)
export function buildDriverRoutes(routes: PlanRoute[], { vehicles, depots }: DriverLookups, zone: string): DriverRouteView[] {
  const vehicleById = new Map(vehicles.map((vehicle) => [vehicle.id, vehicle]));
  const depotById = new Map(depots.map((depot) => [depot.id, depot]));

  return routes.filter((route) => vehicleById.has(route.vehicleId)).map((route): DriverRouteView => {
    const vehicle = vehicleById.get(route.vehicleId)!;
    const stops = [...route.stops].sort((a, b) => a.sequence - b.sequence).map((stop): DriverStopView => {
      return {
        stopId: stop.stopId,
        sequence: stop.sequence,
        address: stop.name,
        latitude: stop.latitude,
        longitude: stop.longitude,
        arrival: companyLocalToInstant(stop.arrivalTime, zone),
        departure: companyLocalToInstant(stop.departureTime, zone),
        minutesLate: stop.minutesLate,
        status: stop.status,
        failureReason: stop.failureReason,
      };
    });
    const firstArrival = stops[0]?.arrival ?? null;
    return {
      routeId: route.routeId,
      vehicleName: vehicle.name,
      depot: depotById.get(vehicle.homeDepotId) ?? null,
      date: firstArrival ? dateInZone(firstArrival, zone) : null,
      firstArrival,
      lastDeparture: stops.at(-1)?.departure ?? null,
      stops,
      path: route.geometry ? decodePath(route.geometry) : null,
      lateCount: stops.filter((stop) => stop.minutesLate > 0).length,
      unplacedCount: stops.filter((stop) => stop.latitude === null).length,
      openCount: stops.filter((stop) => stop.status === 'pending' || stop.status === 'arrived').length,
      nextStopId: nextStopId(stops, !!route.startedAt && !route.finishedAt),
      assignmentStatus: route.assignmentStatus,
      rejectionReason: route.rejectionReason,
      answerOpen: route.answerOpen,
      startedAt: route.startedAt,
      finishedAt: route.finishedAt,
    };
  });
}
