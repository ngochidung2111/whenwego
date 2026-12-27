package com.whenwego.wwg.feature.decision.repository;

import com.whenwego.wwg.feature.decision.Poll;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PollRepository extends JpaRepository<Poll, UUID> {
    List<Poll> findByEventIdOrderByCreatedAtDesc(UUID eventId);
}
