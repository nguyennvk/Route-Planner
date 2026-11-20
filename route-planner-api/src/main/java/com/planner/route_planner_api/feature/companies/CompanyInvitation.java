package com.planner.route_planner_api.feature.companies;

import java.time.Duration;
import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.planner.route_planner_api.common.error.ConflictException;
import com.planner.route_planner_api.common.error.ResourceNotFoundException;
import com.planner.route_planner_api.common.persistence.BaseEntity;
import com.planner.route_planner_api.feature.auth.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

// An owner's offer for an email to join the company with a role. By email, not user id, so it works the same
// whether or not that email has an account: the owner can't learn who is registered.
// Expired is not a status: it's a pending invitation whose expiresAt has passed (derived, so no job has to flip it)
@Entity
@Table(name = "company_invitations")
@Getter
public class CompanyInvitation extends BaseEntity {

    public static final Duration VALID_FOR = Duration.ofDays(7);

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false, columnDefinition = "citext")
    private String email;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "member_role")
    private MemberRole role;

    // SHA-256 of the token in the email link. The raw token is only in the email, so a database leak can't accept
    @Column(nullable = false, unique = true)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "invitation_status")
    private InvitationStatus status = InvitationStatus.pending;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invited_by")
    private User invitedBy;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant answeredAt;

    protected CompanyInvitation() {}

    // The service makes the raw token (it goes in the email) and passes only its hash
    public CompanyInvitation(Company company, User invitedBy, String email, MemberRole role, String tokenHash) {
        this.company = company;
        this.invitedBy = invitedBy;
        this.email = email.strip();
        this.role = role;
        this.tokenHash = tokenHash;
        this.expiresAt = Instant.now().plus(VALID_FOR);
    }

    public boolean isExpired() {
        return !Instant.now().isBefore(expiresAt);
    }

    // Still waiting for an answer and not expired: the only state that can be accepted or declined
    public boolean isOpen() {
        return status == InvitationStatus.pending && !isExpired();
    }

    // Only the person the email was sent to. Same 404 as a wrong id, so nobody can probe other people's invitations
    public boolean isFor(String userEmail) {
        return userEmail != null && email.equalsIgnoreCase(userEmail.strip());
    }

    // The service then adds the CompanyMember with this.role, in the same transaction
    public void accept(String userEmail) {
        answer(userEmail, InvitationStatus.accepted);
    }

    public void decline(String userEmail) {
        answer(userEmail, InvitationStatus.declined);
    }

    // The owner takes it back before it's answered
    public void revoke() {
        requirePending();
        this.status = InvitationStatus.revoked;
        this.answeredAt = Instant.now();
    }

    // Inviting the same email again while one is pending: new link and a fresh 7 days, instead of a second row.
    // The partial unique index (one pending per company and email) would reject a second row anyway, and an
    // expired one still counts as pending there. The old link stops working because its hash is replaced
    public void renew(MemberRole role, String tokenHash) {
        requirePending();
        this.role = role;
        this.tokenHash = tokenHash;
        this.expiresAt = Instant.now().plus(VALID_FOR);
    }

    private void answer(String userEmail, InvitationStatus answer) {
        if (!isFor(userEmail)) {
            throw new ResourceNotFoundException("Invitation", null);
        }
        requirePending();
        if (isExpired()) {
            throw new ConflictException("This invitation has expired. Ask the owner to invite you again");
        }
        this.status = answer;
        this.answeredAt = Instant.now();
    }

    private void requirePending() {
        if (status != InvitationStatus.pending) {
            throw new ConflictException("This invitation was already " + status);
        }
    }
}
