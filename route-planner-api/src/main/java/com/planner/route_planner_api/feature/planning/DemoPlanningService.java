package com.planner.route_planner_api.feature.planning;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.planner.route_planner_api.common.error.ServiceUnavailableException;
import com.planner.route_planner_api.feature.addresses.address_api.AddressAPI;
import com.planner.route_planner_api.feature.planning.dto.DemoPlace;
import com.planner.route_planner_api.feature.planning.dto.DemoSolveRequest;
import com.planner.route_planner_api.feature.planning.dto.DemoSolveResponse;
import com.planner.route_planner_api.feature.planning.geo_provider.OsrmAPI;
import com.planner.route_planner_api.feature.planning.geo_provider.OsrmTableResponse;
import com.planner.route_planner_api.feature.planning.optimizer.Location;
import com.planner.route_planner_api.feature.planning.optimizer.PlannedVehicle;
import com.planner.route_planner_api.feature.planning.optimizer.SweepStart;
import com.planner.route_planner_api.feature.planning.optimizer.VehicleRoutePlan;
import com.planner.route_planner_api.feature.planning.optimizer.Visit;

import ai.timefold.solver.core.api.domain.solution.ConstraintWeightOverrides;
import ai.timefold.solver.core.api.solver.SolverConfigOverride;
import ai.timefold.solver.core.api.solver.SolverManager;
import ai.timefold.solver.core.config.solver.termination.TerminationConfig;

/**
 * The public "try it" planner: the same solver and travel times as a real plan, fed from a few points on a map
 * instead of orders, vehicles and shifts. Nothing is read from or written to the database.
 *
 * Everything a real plan asks for is filled with fixed, typical values: each van works 08:00–10:00 at typical
 * prices, each stop takes 5 minutes, there are no time windows and no weights. The solver then decides how many
 * of the vans are worth using, as it would for a real plan.
 */
@Service
public class DemoPlanningService {

    private static final Logger log = LoggerFactory.getLogger(DemoPlanningService.class);

    private static final LocalTime SHIFT_START = LocalTime.of(8, 0);
    // A short morning run: long enough for about a dozen stops per van, short enough that the 20-stop example needs two
    private static final LocalTime SHIFT_END = LocalTime.of(10, 0);
    private static final int SERVICE_MINUTES = 5;
    private static final int CAPACITY_KG = 1_000;           // every stop weighs 1 kg: capacity never matters
    private static final long FUEL_CENTS_PER_KM = 20;
    private static final long WAGE_CENTS_PER_HOUR = 2_000;
    private static final long OVERTIME_CENTS_PER_HOUR = 3_000;
    // Much shorter than a real solve (application.properties): a visitor is waiting, and 25 stops don't need more
    private static final Duration SPENT_LIMIT = Duration.ofSeconds(5);
    private static final Duration UNIMPROVED_LIMIT = Duration.ofSeconds(2);
    private static final int MAX_PLACES = 5;
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final SolverManager<VehicleRoutePlan> solverManager;
    private final OsrmAPI osrmAPI;
    private final AddressAPI addressAPI;

    public DemoPlanningService(SolverManager<VehicleRoutePlan> solverManager, OsrmAPI osrmAPI, AddressAPI addressAPI) {
        this.solverManager = solverManager;
        this.osrmAPI = osrmAPI;
        this.addressAPI = addressAPI;
    }

    public List<DemoPlace> searchPlaces(String query) {
        return addressAPI.geocode(query.strip(), MAX_PLACES).stream()
            .map(candidate -> new DemoPlace(candidate.formattedAddress(), candidate.latitude(), candidate.longitude()))
            .toList();
    }

    public DemoSolveResponse solve(DemoSolveRequest request) {
        LocalDate day = LocalDate.now();
        LocalDateTime start = day.atTime(SHIFT_START);
        LocalDateTime end = day.atTime(SHIFT_END);

        // One depot Location shared by every van: the travel table needs it only once
        Location depot = new Location(request.depot().latitude(), request.depot().longitude());
        List<PlannedVehicle> vans = new ArrayList<>();
        Map<Long, Long> fuel = new HashMap<>();
        Map<Long, Long> wage = new HashMap<>();
        Map<Long, Long> overtime = new HashMap<>();
        for (long van = 1; van <= request.vehicles(); van++) {
            vans.add(new PlannedVehicle(van, van, CAPACITY_KG, depot, start, end));
            fuel.put(van, FUEL_CENTS_PER_KM);
            wage.put(van, WAGE_CENTS_PER_HOUR);
            overtime.put(van, OVERTIME_CENTS_PER_HOUR);
        }

        // Visit ids are the stops' positions in the request, so the answer maps straight back
        List<Visit> visits = new ArrayList<>();
        List<Location> locations = new ArrayList<>(List.of(depot));
        for (int i = 0; i < request.stops().size(); i++) {
            DemoSolveRequest.Point point = request.stops().get(i);
            Location location = new Location(point.latitude(), point.longitude());
            locations.add(location);
            visits.add(new Visit((long) i, "Stop " + (i + 1), location, 1, null, null, false, Duration.ofMinutes(SERVICE_MINUTES)));
        }

        Double[][] lngLat = PlanningService.getLongLatLists(locations);
        OsrmTableResponse table = osrmAPI.generateDistanceTable(lngLat[0], lngLat[1]);
        PlanningService.populateDistanceTable(locations, table);

        SweepStart.apply(vans, visits);     // a split start, so the solver doesn't get stuck on one van

        VehicleRoutePlan problem = new VehicleRoutePlan("Demo plan", start, end, vans, visits);
        problem.setCostSettings(new CostSettings(fuel, wage, overtime));
        problem.setConstraintWeightOverrides(ConstraintWeightOverrides.none());

        VehicleRoutePlan solved;
        try {
            solved = solverManager.solveBuilder()
                .withProblemId(UUID.randomUUID())
                .withProblem(problem)
                .withConfigOverride(new SolverConfigOverride().withTerminationConfig(
                    new TerminationConfig().withSpentLimit(SPENT_LIMIT).withUnimprovedSpentLimit(UNIMPROVED_LIMIT)))
                .run()
                .getFinalBestSolution();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Solving was interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Solving failed", e.getCause());
        }

        List<DemoSolveResponse.Route> routes = new ArrayList<>();
        for (PlannedVehicle van : solved.getVehicles()) {
            if (van.getVisits().isEmpty()) continue;       // the solver decided this van wasn't worth sending
            routes.add(new DemoSolveResponse.Route(
                van.getShiftId().intValue(),
                van.getVisits().stream().map(visit -> visit.getOrderId().intValue()).toList(),
                van.getVisits().stream().map(visit -> time(visit.getArrivalTime())).toList(),
                time(van.getStartTime()),
                time(van.getReturnTime()),
                van.getTotalMeters() / 1000.0,
                van.getTotalMinutes(),
                geometry(van)));
        }
        List<Integer> unassigned = solved.getVisits().stream()
            .filter(visit -> visit.getVehicle() == null)
            .map(visit -> visit.getOrderId().intValue())
            .toList();
        return new DemoSolveResponse(routes, unassigned, SHIFT_START.format(HH_MM), SHIFT_END.format(HH_MM), SERVICE_MINUTES);
    }

    // The road path for the map. Without it the page joins the stops with straight lines, so a failure isn't fatal
    private String geometry(PlannedVehicle van) {
        try {
            return osrmAPI.getRoute(van);
        } catch (ServiceUnavailableException e) {
            log.warn("No road geometry for demo van {}", van.getShiftId(), e);
            return null;
        }
    }

    private static String time(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.format(HH_MM);
    }
}
