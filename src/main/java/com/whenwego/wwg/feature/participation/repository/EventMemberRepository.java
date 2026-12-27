package com.whenwego.wwg.feature.participation.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import com.whenwego.wwg.feature.participation.EventMember;

public interface EventMemberRepository extends JpaRepository<EventMember, UUID> {
    Optional<EventMember> findByEventIdAndUserId(UUID eventId, UUID userId);
    @EntityGraph(attributePaths = "user")
    java.util.List<EventMember> findByEventId(UUID eventId);
}
