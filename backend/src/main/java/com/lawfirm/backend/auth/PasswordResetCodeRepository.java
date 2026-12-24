package com.lawfirm.backend.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PasswordResetCodeRepository extends JpaRepository<PasswordResetCode, String> {

    /** Locked, so parallel guesses cannot slip past the attempt counter. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from PasswordResetCode c where c.userId = :userId and c.usedAt is null")
    List<PasswordResetCode> lockOpenCodes(String userId);

    @Modifying
    @Query("delete from PasswordResetCode c where c.userId = :userId")
    void deleteByUserId(String userId);
}
