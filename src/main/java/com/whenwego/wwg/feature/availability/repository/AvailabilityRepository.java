package com.whenwego.wwg.feature.availability.repository;

import com.whenwego.wwg.feature.availability.AvailabilityResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AvailabilityRepository extends JpaRepository<AvailabilityResponse, UUID> {
    List<AvailabilityResponse> findByEvent_Id(UUID eventId);
    List<AvailabilityResponse> findByEvent_IdAndEventMember_Id(UUID eventId, UUID memberId);
    Optional<AvailabilityResponse> findByEventMember_IdAndDateAndSlot(UUID memberId, java.time.LocalDate date, String slot);
}
