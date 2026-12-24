package com.lawfirm.backend.auth;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "password_reset_codes")
public class PasswordResetCode extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String userId;

    private String codeHash;

    private int attempts;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant expiresAt;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant usedAt;
}
