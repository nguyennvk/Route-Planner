package com.planner.route_planner_api.feature.companies.invitation.dto;

import java.time.Instant;

import com.planner.route_planner_api.feature.companies.CompanyInvitation;
import com.planner.route_planner_api.feature.companies.MemberRole;

// An invitation waiting for the logged-in user: which company, as what, until when
public record MyInvitationResponse(
    Long invitationId,
    Long companyId,
    String companyName,
    MemberRole role,
    Instant expiresAt
) {
    public static MyInvitationResponse from(CompanyInvitation invitation) {
        return new MyInvitationResponse(
            invitation.getId(),
            invitation.getCompany().getId(),
            invitation.getCompany().getName(),
            invitation.getRole(),
            invitation.getExpiresAt());
    }
}
