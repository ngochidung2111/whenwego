package com.whenwego.wwg.feature.decision.repository;

import com.whenwego.wwg.feature.decision.Vote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface VoteRepository extends JpaRepository<Vote, UUID> {
    Optional<Vote> findByPollIdAndEventMemberId(UUID pollId, UUID memberId);
    List<Vote> findByPollId(UUID pollId);
}
