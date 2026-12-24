package com.lawfirm.backend.portal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface PortalSessionRepository extends JpaRepository<PortalSession, String> {

    Optional<PortalSession> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from PortalSession s where s.tokenHash = :tokenHash")
    void deleteByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from PortalSession s where s.expiresAt < :now")
    void deleteExpired(Instant now);
}
