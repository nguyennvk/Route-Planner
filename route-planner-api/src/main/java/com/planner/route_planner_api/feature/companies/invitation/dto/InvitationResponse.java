package com.planner.route_planner_api.feature.companies.invitation.dto;

import java.time.Instant;

import com.planner.route_planner_api.feature.companies.CompanyInvitation;
import com.planner.route_planner_api.feature.companies.InvitationStatus;
import com.planner.route_planner_api.feature.companies.MemberRole;

// What the owner sees about an invitation they sent. Only what they typed and its state: nothing about whether
// the email has an account, so the response is the same either way
public record InvitationResponse(
    Long invitationId,
    String email,
    MemberRole role,
    InvitationStatus status,
    boolean expired,
    Instant expiresAt,
    Instant createdAt
) {
    public static InvitationResponse from(CompanyInvitation invitation) {
        return new InvitationResponse(
            invitation.getId(),
            invitation.getEmail(),
            invitation.getRole(),
            invitation.getStatus(),
            invitation.isExpired(),
            invitation.getExpiresAt(),
            invitation.getCreatedAt());
    }
}
