package com.planner.route_planner_api.feature.companies.invitation;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationRequest;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationResponse;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationPreviewResponse;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationTokenRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    // ---------- Owner: invitations sent by a company ----------

    @PostMapping("/companies/{companyId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse invite(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long companyId,
        @Valid @RequestBody InvitationRequest request
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        return invitationService.invite(userId, companyId, request);
    }

    @GetMapping("/companies/{companyId}/invitations")
    public List<InvitationResponse> pendingInvitations(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long companyId
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        return invitationService.pendingInvitations(userId, companyId);
    }

    @DeleteMapping("/companies/{companyId}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long companyId,
        @PathVariable Long invitationId
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        invitationService.revoke(userId, companyId, invitationId);
    }

    // ---------- Whoever holds the email link (the token is the permission) ----------

    // No login needed, so the page can say who invited you before you log in or sign up
    @PostMapping("/invitations/preview")
    public InvitationPreviewResponse preview(@Valid @RequestBody InvitationTokenRequest request) {
        return invitationService.preview(request.token());
    }

    @PostMapping("/invitations/accept")
    public InvitationPreviewResponse accept(
        @AuthenticationPrincipal Jwt jwt,
        @Valid @RequestBody InvitationTokenRequest request
    ) {
        Long userId = Long.valueOf(jwt.getSubject());
        return invitationService.accept(userId, request.token());
    }

    @PostMapping("/invitations/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@Valid @RequestBody InvitationTokenRequest request) {
        invitationService.decline(request.token());
    }
}
