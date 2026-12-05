package com.planner.route_planner_api.feature.planning.dto;

import java.util.List;

// Stops are referred to by their position in the request's stops list (0-based), so the client
// can match them to what it drew without the server knowing any names. Times are "HH:mm"
public record DemoSolveResponse(
    List<Route> routes,
    List<Integer> unassigned,
    String shiftStart,
    String shiftEnd,
    int serviceMinutes
) {
    public record Route(
        int vehicle,                 // 1, 2, 3: "Van 1"
        List<Integer> stops,         // indexes into the request's stops, in driving order
        List<String> arrivals,       // arrival time at each of those stops
        String leaves,               // leaves the depot
        String returns,              // back at the depot
        double distanceKm,
        int minutes,
        String geometry              // OSRM encoded polyline depot → stops → depot; null if OSRM couldn't route it
    ) {}
}
