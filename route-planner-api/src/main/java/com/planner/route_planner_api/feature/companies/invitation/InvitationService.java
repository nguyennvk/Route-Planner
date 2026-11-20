package com.planner.route_planner_api.feature.companies.invitation;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.planner.route_planner_api.common.error.ConflictException;
import com.planner.route_planner_api.common.error.ResourceNotFoundException;
import com.planner.route_planner_api.feature.auth.User;
import com.planner.route_planner_api.feature.auth.UserRepository;
import com.planner.route_planner_api.feature.auth.token.RefreshTokenService;
import com.planner.route_planner_api.feature.companies.Company;
import com.planner.route_planner_api.feature.companies.CompanyAccess;
import com.planner.route_planner_api.feature.companies.CompanyInvitation;
import com.planner.route_planner_api.feature.companies.CompanyInvitationRepository;
import com.planner.route_planner_api.feature.companies.CompanyMember;
import com.planner.route_planner_api.feature.companies.CompanyMemberId;
import com.planner.route_planner_api.feature.companies.CompanyMemberRepository;
import com.planner.route_planner_api.feature.companies.InvitationStatus;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationRequest;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationResponse;
import com.planner.route_planner_api.feature.companies.invitation.dto.MyInvitationResponse;

// Joining a company takes two steps: an owner invites an email, and the person with that email accepts.
// Inviting never looks up whether the email has an account, so the owner gets the same answer either way
@Service
public class InvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final CompanyInvitationRepository invitationRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyAccess companyAccess;

    public InvitationService(
            CompanyInvitationRepository invitationRepository,
            CompanyMemberRepository companyMemberRepository,
            UserRepository userRepository,
            CompanyAccess companyAccess) {
        this.invitationRepository = invitationRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.userRepository = userRepository;
        this.companyAccess = companyAccess;
    }

    // ---------- Owner side ----------

    @Transactional
    public InvitationResponse invite(Long userId, Long companyId, InvitationRequest request) {
        CompanyMember owner = companyAccess.requireMember(companyId, userId);
        companyAccess.requireOwner(owner);
        Company company = owner.getCompany();
        String email = normalize(request.email());

        if (companyMemberRepository.existsByCompany_IdAndUser_EmailAndActiveTrue(companyId, email)) {
            throw new ConflictException("This person is already a member of the company");
        }

        // Invited before and not answered yet (expired counts): renew that one. A second pending row would break
        // the one-pending-per-email index
        String tokenHash = RefreshTokenService.hash(newToken());   // the raw token will go in the email, later
        CompanyInvitation invitation = invitationRepository
            .findByCompanyAndEmailAndStatus(company, email, InvitationStatus.pending)
            .map(existing -> {
                existing.renew(request.role(), tokenHash);
                return existing;
            })
            .orElseGet(() -> invitationRepository.save(
                new CompanyInvitation(company, owner.getUser(), email, request.role(), tokenHash)));

        // flush: a race with another invite for the same email fails here (unique index -> 409), inside this request
        invitationRepository.flush();
        return InvitationResponse.from(invitation);
    }

    // Waiting for an answer, newest first. Expired ones are included so the owner can invite again or revoke
    @Transactional(readOnly = true)
    public List<InvitationResponse> pendingInvitations(Long userId, Long companyId) {
        CompanyMember owner = companyAccess.requireMember(companyId, userId);
        companyAccess.requireOwner(owner);
        return invitationRepository
            .findByCompanyAndStatusOrderByCreatedAtDesc(owner.getCompany(), InvitationStatus.pending)
            .stream().map(InvitationResponse::from).toList();
    }

    @Transactional
    public void revoke(Long userId, Long companyId, Long invitationId) {
        CompanyMember owner = companyAccess.requireMember(companyId, userId);
        companyAccess.requireOwner(owner);
        CompanyInvitation invitation = invitationRepository.findById(invitationId)
            .filter(found -> found.getCompany().getId().equals(companyId))   // another company's id: same 404
            .orElseThrow(() -> new ResourceNotFoundException("Invitation", invitationId));
        invitation.revoke();
    }

    // ---------- Invitee side ----------

    // Open invitations for the logged-in user's email. Expired ones are left out: they can't be accepted
    @Transactional(readOnly = true)
    public List<MyInvitationResponse> myInvitations(Long userId) {
        User user = requireUser(userId);
        return invitationRepository
            .findByEmailAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                normalize(user.getEmail()), InvitationStatus.pending, Instant.now())
            .stream().map(MyInvitationResponse::from).toList();
    }

    @Transactional
    public void accept(Long userId, Long invitationId) {
        User user = requireUser(userId);
        CompanyInvitation invitation = requireInvitation(invitationId);
        invitation.accept(user.getEmail());     // checks it's theirs, pending and not expired

        Company company = invitation.getCompany();
        // Someone removed earlier keeps a deactivated row (same primary key), so bring it back instead of inserting
        companyMemberRepository.findById(new CompanyMemberId(company.getId(), user.getId()))
            .ifPresentOrElse(
                member -> {
                    if (member.isActive()) {
                        throw new ConflictException("You are already a member of this company");
                    }
                    member.changeRole(invitation.getRole());
                    member.activate();
                },
                () -> companyMemberRepository.save(new CompanyMember(company, user, invitation.getRole())));
    }

    @Transactional
    public void decline(Long userId, Long invitationId) {
        User user = requireUser(userId);
        requireInvitation(invitationId).decline(user.getEmail());
    }

    // ---------- Helpers ----------

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    private CompanyInvitation requireInvitation(Long invitationId) {
        return invitationRepository.findById(invitationId)
            .orElseThrow(() -> new ResourceNotFoundException("Invitation", null));
    }

    // Same rule as registration and addMember, so "Bob@X.com " and "bob@x.com" are one invitation
    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    // 32 random bytes, URL-safe: the secret for the email link. Only its hash is stored
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
