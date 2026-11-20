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
import com.planner.route_planner_api.feature.companies.invitation.dto.MyInvitationResponse;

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

    // ---------- Invitee: invitations for the logged-in user ----------

    @GetMapping("/invitations")
    public List<MyInvitationResponse> myInvitations(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return invitationService.myInvitations(userId);
    }

    @PostMapping("/invitations/{invitationId}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Long invitationId) {
        Long userId = Long.valueOf(jwt.getSubject());
        invitationService.accept(userId, invitationId);
    }

    @PostMapping("/invitations/{invitationId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@AuthenticationPrincipal Jwt jwt, @PathVariable Long invitationId) {
        Long userId = Long.valueOf(jwt.getSubject());
        invitationService.decline(userId, invitationId);
    }
}
