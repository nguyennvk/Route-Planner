package com.planner.route_planner_api.feature.planning.optimizer;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.planner.route_planner_api.feature.planning.CostSettings;
import com.planner.route_planner_api.feature.planning.constraints.MyConstraintProvider;

import ai.timefold.solver.core.api.domain.solution.ConstraintWeightOverrides;
import ai.timefold.solver.core.api.solver.Solver;
import ai.timefold.solver.core.api.solver.SolverFactory;
import ai.timefold.solver.core.config.solver.SolverConfig;

// Plain unit tests: no Spring, no database, no OSRM. Travel times are straight-line distance at 30 km/h,
// on a flat grid where 1 unit of "latitude/longitude" is 1 km
class SweepStartTest {

    private static final LocalDateTime EIGHT = LocalDateTime.of(2026, 12, 7, 8, 0);
    private static final LocalDateTime TEN = EIGHT.plusHours(2);

    @Test
    void sendsEachStopToItsNearestDepotThenSlicesByDirection() {
        Location depotA = new Location(0, 0);
        Location depotA2 = new Location(0, 0);                 // a second van at A: its own object, same place
        Location depotB = new Location(0, 10);
        PlannedVehicle a1 = van(1, depotA), a2 = van(2, depotA2), b1 = van(3, depotB);

        Visit southOfA = visit(1, -1, 0), southOfA2 = visit(2, -2, 0.1);
        Visit northOfA = visit(3, 1, 0), northOfA2 = visit(4, 2, -0.1);
        Visit nearB = visit(5, 0.5, 9.5);
        List<Visit> visits = List.of(northOfA, nearB, southOfA, northOfA2, southOfA2);
        table(List.of(depotA, depotA2, depotB), visits);

        SweepStart.apply(List.of(a1, a2, b1), visits);

        // The sweep starts due west and turns through south, east, north: A's south stops form the first slice
        assertThat(a1.getVisits()).containsExactlyInAnyOrder(southOfA, southOfA2);
        assertThat(a2.getVisits()).containsExactlyInAnyOrder(northOfA, northOfA2);
        assertThat(b1.getVisits()).containsExactly(nearB);
    }

    @Test
    void leavesExtraVansEmptyWhenThereAreFewStops() {
        Location depot = new Location(0, 0);
        PlannedVehicle v1 = van(1, depot), v2 = van(2, depot), v3 = van(3, depot);
        List<Visit> visits = List.of(visit(1, 1, 1), visit(2, -1, 1));
        table(List.of(depot), visits);

        SweepStart.apply(List.of(v1, v2, v3), visits);

        assertThat(v1.getVisits().size() + v2.getVisits().size() + v3.getVisits().size()).isEqualTo(2);
    }

    // The case that got stuck: 20 stops in a ring around one depot, two vans, a short shift. One van alone works
    // ~46 minutes of overtime; two vans finish early for a few extra kilometres. From an empty start the solver
    // kept everything on one van; from the sweep start it must use both and finish without overtime
    @Test
    void solverUsesTwoVansInsteadOfOvertimeFromTheSweepStart() {
        Location depot = new Location(0, 0);
        List<PlannedVehicle> vans = new ArrayList<>(List.of(van(1, depot), van(2, depot)));
        List<Visit> visits = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            double angle = 2 * Math.PI * i / 20;
            visits.add(visit(i, 4 * Math.sin(angle), 4 * Math.cos(angle)));
        }
        List<Location> all = new ArrayList<>(List.of(depot));
        table(all, visits);

        SweepStart.apply(vans, visits);
        VehicleRoutePlan problem = new VehicleRoutePlan("ring", EIGHT, TEN, vans, visits);
        problem.setCostSettings(new CostSettings(
            Map.of(1L, 20L, 2L, 20L), Map.of(1L, 2_000L, 2L, 2_000L), Map.of(1L, 3_000L, 2L, 3_000L)));
        problem.setConstraintWeightOverrides(ConstraintWeightOverrides.none());

        Solver<VehicleRoutePlan> solver = SolverFactory.<VehicleRoutePlan>create(new SolverConfig()
            .withSolutionClass(VehicleRoutePlan.class)
            .withEntityClasses(PlannedVehicle.class, Visit.class)
            .withConstraintProviderClass(MyConstraintProvider.class)
            .withTerminationSpentLimit(Duration.ofSeconds(3))).buildSolver();
        VehicleRoutePlan solved = solver.solve(problem);

        assertThat(solved.getVehicles()).allSatisfy(van -> {
            assertThat(van.getVisits()).isNotEmpty();
            assertThat(van.getOvertimeSeconds()).isZero();
        });
        assertThat(solved.getVisits()).allSatisfy(visit -> assertThat(visit.getVehicle()).isNotNull());
    }

    // ---- helpers ----

    private static PlannedVehicle van(long id, Location home) {
        return new PlannedVehicle(id, id, 1_000, home, EIGHT, TEN);
    }

    private static Visit visit(long id, double north, double east) {
        return new Visit(id, "stop " + id, new Location(north, east), 1, null, null, false, Duration.ofMinutes(5));
    }

    // Fills every Location's travel maps like PlanningService.populateDistanceTable does with OSRM's answer
    private static void table(List<Location> depots, List<Visit> visits) {
        List<Location> points = new ArrayList<>(depots);
        visits.forEach(visit -> points.add(visit.getLocation()));
        for (Location from : points) {
            Map<Location, Long> seconds = new HashMap<>();
            Map<Location, Long> meters = new HashMap<>();
            for (Location to : points) {
                double km = Math.hypot(from.getLattitude() - to.getLattitude(), from.getLongitude() - to.getLongitude());
                seconds.put(to, Math.round(km * 120));       // 30 km/h
                meters.put(to, Math.round(km * 1000));
            }
            from.setDrivingTimeInSeconds(seconds);
            from.setDrivingDistanceMeter(meters);
        }
    }
}
