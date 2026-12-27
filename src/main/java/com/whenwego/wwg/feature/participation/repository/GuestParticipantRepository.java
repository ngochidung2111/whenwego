package com.whenwego.wwg.feature.participation.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.whenwego.wwg.feature.participation.GuestParticipant;

public interface GuestParticipantRepository extends JpaRepository<GuestParticipant, UUID> {
    java.util.List<GuestParticipant> findByEventId(UUID eventId);

    @EntityGraph(attributePaths = { "event", "claimedByUser" })
    Optional<GuestParticipant> findByAccessTokenHash(String accessTokenHash);
}
