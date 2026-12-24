package com.lawfirm.backend.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecoveryCodeRepository extends JpaRepository<RecoveryCode, String> {

    /** Returns 0 when the code is unknown or already used. */
    @Modifying
    @Query("delete from RecoveryCode c where c.userId = :userId and c.codeHash = :codeHash")
    int use(String userId, String codeHash);

    @Modifying
    @Query("delete from RecoveryCode c where c.userId = :userId")
    void deleteByUserId(String userId);
}
