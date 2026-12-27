package com.whenwego.wwg.feature.decision.repository;

import com.whenwego.wwg.feature.decision.DateFinderRun;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DateFinderRunRepository extends JpaRepository<DateFinderRun, UUID> {
    List<DateFinderRun> findByEventIdOrderByCreatedAtDesc(UUID eventId);
}
