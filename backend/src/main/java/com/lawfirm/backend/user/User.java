package com.lawfirm.backend.user;

import com.lawfirm.backend.common.persistence.UpdatableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User extends UpdatableEntity {

    private String email;

    private String fullName;

    private String passwordHash;

    /** Encrypted; see TwoFactorService. Without {@link #totpEnabledAt}, the setup was never finished. */
    private String totpSecret;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant totpEnabledAt;

    @Column(updatable = false)
    private long totpLastStep;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "role_id", length = 50)
    private RoleName role;

    @Column(name = "is_active")
    private boolean active = true;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant deletedAt;

    public boolean isTwoFactorEnabled() {
        return totpEnabledAt != null;
    }

    public boolean canSignIn() {
        return active && deletedAt == null;
    }
}
