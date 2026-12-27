package com.whenwego.wwg.feature.identity.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.whenwego.wwg.feature.identity.entity.RefreshSession;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, java.util.UUID> {

    Optional<RefreshSession> findByTokenHash(String tokenHash);
}
