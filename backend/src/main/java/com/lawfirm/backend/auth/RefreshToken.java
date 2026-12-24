package com.lawfirm.backend.auth;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@Table(name = "refresh_tokens")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String userId;

    /** SHA-256 of the token: a database leak must not hand out usable sessions. */
    @Column(name = "token")
    private String tokenHash;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant expiresAt;
}
