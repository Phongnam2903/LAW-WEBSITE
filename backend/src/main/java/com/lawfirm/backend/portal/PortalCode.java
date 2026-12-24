package com.lawfirm.backend.portal;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** A one-time sign-in code mailed to a client. */
@Getter
@Setter
@Entity
@Table(name = "portal_codes")
public class PortalCode extends BaseEntity {

    private String email;

    private String codeHash;

    private int attempts;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant expiresAt;
}
