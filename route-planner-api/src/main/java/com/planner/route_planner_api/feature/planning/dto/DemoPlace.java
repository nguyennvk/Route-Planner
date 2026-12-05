package com.planner.route_planner_api.feature.planning.dto;

// An address search result for the demo: only what's needed to drop a point on the map
public record DemoPlace(String label, double latitude, double longitude) {}
