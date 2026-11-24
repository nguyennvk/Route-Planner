package com.planner.route_planner_api.feature.companies.invitation;

import java.time.Instant;

import com.planner.route_planner_api.feature.companies.MemberRole;

// Published by InvitationService.invite; InvitationMailer sends it once the transaction has committed.
// Holds the raw token: the only place it exists besides the email itself
public record InvitationEmail(
    String to,
    String companyName,
    String invitedByName,
    MemberRole role,
    String link,
    Instant expiresAt
) {}
