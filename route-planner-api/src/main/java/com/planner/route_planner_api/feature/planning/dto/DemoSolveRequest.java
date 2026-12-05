package com.planner.route_planner_api.feature.planning.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// The public demo planner: a depot, some stops and how many vans. Nothing else, nothing saved.
// The limits keep one anonymous request cheap: one OSRM table of at most 26 points and a short solve
public record DemoSolveRequest(
    @NotNull @Valid
    Point depot,

    @NotEmpty @Size(max = 25, message = "The demo plans at most 25 stops")
    List<@NotNull @Valid Point> stops,

    @Min(1) @Max(3)
    int vehicles
) {
    public record Point(
        @DecimalMin("-90") @DecimalMax("90") double latitude,
        @DecimalMin("-180") @DecimalMax("180") double longitude
    ) {}
}
