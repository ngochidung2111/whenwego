package com.whenwego.wwg.feature.operations.repository;

import com.whenwego.wwg.feature.operations.Notification;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByRecipientUserIdOrderByCreatedAtDesc(UUID userId);
    long countByRecipientUserIdAndReadAtIsNull(UUID userId);
}
