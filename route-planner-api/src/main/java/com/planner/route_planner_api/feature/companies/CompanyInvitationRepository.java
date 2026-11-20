package com.planner.route_planner_api.feature.companies;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, Long> {

    // Inviting again: renew the pending one instead of inserting a second (the partial unique index forbids it)
    Optional<CompanyInvitation> findByCompanyAndEmailAndStatus(Company company, String email, InvitationStatus status);

    // The link in the email: look up by the hash of the token it carries
    @EntityGraph(attributePaths = {"company"})
    Optional<CompanyInvitation> findByTokenHash(String tokenHash);

    // "My invitations" for the logged-in user, by their account's email; expired ones left out.
    // Fetches the company because the response shows its name
    @EntityGraph(attributePaths = {"company"})
    List<CompanyInvitation> findByEmailAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
        String email, InvitationStatus status, Instant now);

    // The owner's list of invitations still waiting for an answer (expired included, so they can renew or revoke)
    List<CompanyInvitation> findByCompanyAndStatusOrderByCreatedAtDesc(Company company, InvitationStatus status);
}
