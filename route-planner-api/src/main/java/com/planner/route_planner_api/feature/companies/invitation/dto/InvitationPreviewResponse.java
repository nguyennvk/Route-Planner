package com.planner.route_planner_api.feature.companies.invitation.dto;

import java.time.Instant;

import com.planner.route_planner_api.feature.companies.CompanyInvitation;
import com.planner.route_planner_api.feature.companies.MemberRole;

// What the invitation page shows to whoever holds the link: which company, as what, until when.
// The email is the one it was sent to, so the page can suggest it at sign-up. Holding the token already
// proves access to that inbox, so this reveals nothing new
public record InvitationPreviewResponse(
    Long companyId,
    String companyName,
    String invitedByName,
    String email,
    MemberRole role,
    Instant expiresAt
) {
    public static InvitationPreviewResponse from(CompanyInvitation invitation) {
        return new InvitationPreviewResponse(
            invitation.getCompany().getId(),
            invitation.getCompany().getName(),
            invitation.getInvitedBy().getFullName(),
            invitation.getEmail(),
            invitation.getRole(),
            invitation.getExpiresAt());
    }
}
