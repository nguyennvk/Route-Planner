package com.planner.route_planner_api.feature.planning.optimizer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A starting split of the visits over the vehicles, for the solver to improve ("sweep").
 *
 * Why: left to itself, the solver starts by putting stops wherever they're cheapest one at a time, which loads
 * everything onto one van. It then gets stuck: moving one stop to an empty van costs that van a whole depot round
 * trip, more than the one stop saves, so no single step looks better, even when two vans would be cheaper overall
 * (less overtime). From a split start it can still merge routes back into fewer vans when that really is cheaper.
 *
 * How, in two steps:
 *  1. Each visit goes to the depot it's quickest to drive to from, among the depots this plan's vans start from.
 *  2. Around each depot, its visits are sorted by direction (like a clock hand going round) and dealt out to that
 *     depot's vans in equal slices, so each van starts with a pie slice of neighbouring stops.
 *
 * Needs the travel table first: depot → visit times come from Location.getDrivingTimeTo.
 * Capacity, time windows and shift hours are ignored here; the solver fixes whatever the start gets wrong.
 */
public final class SweepStart {

    private SweepStart() {}

    public static void apply(List<PlannedVehicle> vehicles, List<Visit> visits) {
        if (vehicles.isEmpty() || visits.isEmpty()) return;

        // Vans from the same depot each have their own Location object, so group them by coordinates
        Map<String, List<PlannedVehicle>> vansByDepot = new LinkedHashMap<>();
        for (PlannedVehicle vehicle : vehicles) {
            vansByDepot.computeIfAbsent(key(vehicle.getHomeLocation()), k -> new ArrayList<>()).add(vehicle);
        }

        // Step 1: each visit to its nearest depot, by driving time
        Map<String, List<Visit>> visitsByDepot = new LinkedHashMap<>();
        for (Visit visit : visits) {
            String nearest = null;
            long best = Long.MAX_VALUE;
            for (List<PlannedVehicle> vans : vansByDepot.values()) {
                Location depot = vans.get(0).getHomeLocation();
                long seconds = depot.getDrivingTimeTo(visit.getLocation());
                if (seconds < best) {
                    best = seconds;
                    nearest = key(depot);
                }
            }
            visitsByDepot.computeIfAbsent(nearest, k -> new ArrayList<>()).add(visit);
        }

        // Step 2: around each depot, sort by direction and slice
        visitsByDepot.forEach((depotKey, depotVisits) -> {
            List<PlannedVehicle> vans = vansByDepot.get(depotKey);
            Location depot = vans.get(0).getHomeLocation();
            depotVisits.sort(Comparator.comparingDouble(visit -> angle(depot, visit.getLocation())));
            int perVan = (int) Math.ceil(depotVisits.size() / (double) vans.size());
            for (int i = 0; i < depotVisits.size(); i++) {
                vans.get(i / perVan).getVisits().add(depotVisits.get(i));
            }
        });
    }

    // Direction of the stop seen from the depot, in radians from -π to π (east 0, north π/2, west ±π).
    // Degrees of longitude are shorter than degrees of latitude away from the equator, which bends these angles,
    // but stretching one axis never changes their order, and the order is all the sort uses
    static double angle(Location depot, Location stop) {
        return Math.atan2(stop.getLattitude() - depot.getLattitude(), stop.getLongitude() - depot.getLongitude());
    }

    private static String key(Location location) {
        return location.getLattitude() + "," + location.getLongitude();
    }
}
