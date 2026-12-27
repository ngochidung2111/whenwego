package com.whenwego.wwg.feature.planning.repository;

import com.whenwego.wwg.feature.planning.Activity;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {
    List<Activity> findAllByEventIdOrderBySortOrderAscActivityDateAscStartTimeAsc(UUID eventId);
}
