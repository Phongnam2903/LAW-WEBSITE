package com.lawfirm.backend.portal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface PortalCodeRepository extends JpaRepository<PortalCode, String> {

    /** Locked, so parallel guesses cannot slip past the attempt counter. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PortalCode c where c.email = :email")
    List<PortalCode> lockByEmail(String email);

    @Modifying
    @Query("delete from PortalCode c where c.email = :email")
    void deleteByEmail(String email);

    @Modifying
    @Query("delete from PortalCode c where c.expiresAt < :now")
    void deleteExpired(Instant now);
}
