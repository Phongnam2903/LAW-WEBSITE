package com.lawfirm.backend.auth;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Signs a user in once when their authenticator is lost. */
@Getter
@Entity
@Table(name = "recovery_codes")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecoveryCode extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String userId;

    private String codeHash;
}
