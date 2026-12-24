package com.lawfirm.backend.portal;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Proves control of an email address. Clients have no account and no password. */
@Getter
@Entity
@Table(name = "portal_sessions")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PortalSession extends BaseEntity {

    private String email;

    private String tokenHash;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant expiresAt;
}
