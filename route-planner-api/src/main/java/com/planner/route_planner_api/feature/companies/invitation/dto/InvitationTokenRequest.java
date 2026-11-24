package com.planner.route_planner_api.feature.companies.invitation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The token from the email link. In the body, not the URL, so it stays out of access logs
public record InvitationTokenRequest(
    @NotBlank @Size(max = 100)
    String token
) {}
