package com.planner.route_planner_api.feature.companies.invitation.dto;

import com.planner.route_planner_api.feature.companies.MemberRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InvitationRequest(
    @NotBlank @Email @Size(max = 254)
    String email,

    @NotNull
    MemberRole role
) {}
