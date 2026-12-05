package com.planner.route_planner_api.feature.planning;

import java.util.List;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.planner.route_planner_api.feature.planning.dto.DemoPlace;
import com.planner.route_planner_api.feature.planning.dto.DemoSolveRequest;
import com.planner.route_planner_api.feature.planning.dto.DemoSolveResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The landing page's "try it" planner. No login (SecurityConfig permits both), rate-limited per IP (RateLimitInterceptor)
@RestController
@RequestMapping("/api/v1/demo")
@Validated
public class DemoController {

    private final DemoPlanningService demoPlanningService;

    public DemoController(DemoPlanningService demoPlanningService) {
        this.demoPlanningService = demoPlanningService;
    }

    @PostMapping("/solve")
    public DemoSolveResponse solve(@Valid @RequestBody DemoSolveRequest request) {
        return demoPlanningService.solve(request);
    }

    @GetMapping("/places")
    public List<DemoPlace> places(@RequestParam @NotBlank @Size(max = 200) String query) {
        return demoPlanningService.searchPlaces(query);
    }
}
