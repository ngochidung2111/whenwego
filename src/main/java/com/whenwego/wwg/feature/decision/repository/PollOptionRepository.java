package com.whenwego.wwg.feature.decision.repository;

import com.whenwego.wwg.feature.decision.PollOption;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PollOptionRepository extends JpaRepository<PollOption, UUID> {
    List<PollOption> findByPollIdOrderByRankPosition(UUID pollId);
    Optional<PollOption> findByIdAndPollId(UUID id, UUID pollId);
}
