package com.planner.route_planner_api.feature.planning.geo_provider;

import org.springframework.boot.context.properties.ConfigurationProperties;

// apiKey: sent as the X-API-Key header on every OSRM request when set. Optional: blank sends no header,
// for servers that don't check one (the public demo server, or a private OSRM on a local network)
@ConfigurationProperties (prefix = "routing.osrm")
public record OsrmProperties(String baseUrl, String apiKey) {}
