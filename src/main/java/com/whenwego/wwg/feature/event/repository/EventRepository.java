package com.whenwego.wwg.feature.event.repository;

import com.whenwego.wwg.feature.event.Event;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, UUID> {
    @Query("select distinct e from Event e left join e.members m where e.host.id = :userId or m.user.id = :userId")
    List<Event> findAccessibleByUserId(@Param("userId") UUID userId);
}
