package com.planner.route_planner_api.feature.companies.invitation;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.planner.route_planner_api.common.error.ConflictException;
import com.planner.route_planner_api.common.error.ResourceNotFoundException;
import com.planner.route_planner_api.common.error.TooManyRequestsException;
import com.planner.route_planner_api.common.websocket.FrontendProperties;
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
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationPreviewResponse;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationRequest;
import com.planner.route_planner_api.feature.companies.invitation.dto.InvitationResponse;
import com.planner.route_planner_api.rate_limit.RateLimiter;

// Joining a company takes two steps: an owner invites an email, and whoever opens the link in that email accepts.
// The link's token is the proof of owning the inbox; the account's email isn't, because registering never
// checks it. Inviting never looks up whether the email has an account, so the owner gets the same answer either way
@Service
public class InvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    // Each invitation is an email sent from our account, so an owner can't use it to spam: 20 an hour
    private static final int INVITES_PER_HOUR = 20;

    private final CompanyInvitationRepository invitationRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyAccess companyAccess;
    private final RateLimiter rateLimiter;
    private final ApplicationEventPublisher events;
    private final FrontendProperties frontend;

    public InvitationService(
            CompanyInvitationRepository invitationRepository,
            CompanyMemberRepository companyMemberRepository,
            UserRepository userRepository,
            CompanyAccess companyAccess,
            RateLimiter rateLimiter,
            ApplicationEventPublisher events,
            FrontendProperties frontend) {
        this.invitationRepository = invitationRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.userRepository = userRepository;
        this.companyAccess = companyAccess;
        this.rateLimiter = rateLimiter;
        this.events = events;
        this.frontend = frontend;
    }

    // ---------- Owner side ----------

    @Transactional
    public InvitationResponse invite(Long userId, Long companyId, InvitationRequest request) {
        CompanyMember owner = companyAccess.requireMember(companyId, userId);
        companyAccess.requireOwner(owner);
        Company company = owner.getCompany();
        String email = normalize(request.email());

        long wait = rateLimiter.rateAllow("rl:invite:" + userId, 3600, INVITES_PER_HOUR);
        if (wait > 0) throw new TooManyRequestsException(wait);

        if (companyMemberRepository.existsByCompany_IdAndUser_EmailAndActiveTrue(companyId, email)) {
            throw new ConflictException("This person is already a member of the company");
        }

        // Invited before and not answered yet (expired counts): renew that one. A second pending row would break
        // the one-pending-per-email index
        String token = newToken();                                 // raw: only in the email
        String tokenHash = RefreshTokenService.hash(token);       // stored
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

        // Sent by InvitationMailer after this transaction commits
        events.publishEvent(new InvitationEmail(
            email, company.getName(), owner.getUser().getFullName(), invitation.getRole(),
            inviteLink(token), invitation.getExpiresAt()));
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

    // ---------- Whoever holds the link ----------

    // The invitation page, before logging in: which company, as what. Wrong, replaced or used links get the
    // same answers as accepting would (404, or 409 when answered or expired)
    @Transactional(readOnly = true)
    public InvitationPreviewResponse preview(String token) {
        CompanyInvitation invitation = requireByToken(token);
        invitation.requireAnswerable();
        return InvitationPreviewResponse.from(invitation);
    }

    // Joins whichever account is logged in: the token proves they got the email, whatever address they signed
    // up with. Returns the company so the page can open it
    @Transactional
    public InvitationPreviewResponse accept(Long userId, String token) {
        User user = requireUser(userId);
        CompanyInvitation invitation = requireByToken(token);
        invitation.accept();                // pending and not expired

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
        return InvitationPreviewResponse.from(invitation);
    }

    @Transactional
    public void decline(String token) {
        requireByToken(token).decline();
    }

    // ---------- Helpers ----------

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    // Never the id in the error: a guessed token learns nothing
    private CompanyInvitation requireByToken(String token) {
        return invitationRepository.findByTokenHash(RefreshTokenService.hash(token.strip()))
            .orElseThrow(() -> new ResourceNotFoundException("Invitation", null));
    }

    private String inviteLink(String token) {
        String base = frontend.baseUrl().replaceAll("/+$", "");
        return base + "/invite/" + token;
    }

    // Same rule as registration, so "Bob@X.com " and "bob@x.com" are one invitation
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
