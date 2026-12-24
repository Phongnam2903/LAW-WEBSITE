package com.lawfirm.backend.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Transient;
import lombok.Getter;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Application-assigned UUID key. {@link Persistable} keeps {@code save()} an INSERT, not a SELECT + merge. */
@Getter
@MappedSuperclass
public abstract class BaseEntity implements Persistable<String> {

    @Id
    @Column(columnDefinition = "CHAR(36)")
    private String id = UUID.randomUUID().toString();

    @Column(name = "created_at", updatable = false, columnDefinition = "TIMESTAMP")
    private Instant createdAt;

    @Transient
    private boolean isNew = true;

    @PrePersist
    void stampCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        }
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }
}
