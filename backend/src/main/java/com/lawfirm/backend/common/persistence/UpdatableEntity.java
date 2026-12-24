package com.lawfirm.backend.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.Getter;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Getter
@MappedSuperclass
public abstract class UpdatableEntity extends BaseEntity {

    @Column(name = "updated_at", columnDefinition = "TIMESTAMP")
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void stampUpdatedAt() {
        updatedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }
}
