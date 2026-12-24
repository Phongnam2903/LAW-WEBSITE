package com.lawfirm.backend.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;

/** Deliberately offers no update or delete: audit rows are insert-only. */
public interface AuditLogRepository extends Repository<AuditLog, String> {

    AuditLog save(AuditLog log);

    @Query("""
            select a from AuditLog a
            where (:userId is null or a.userId = :userId)
              and (:action is null or a.action = :action)
              and (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:from is null or a.createdAt >= :from)
              and (:to is null or a.createdAt < :to)
            """)
    Page<AuditLog> search(String userId, String action, String entityType, String entityId,
                          Instant from, Instant to, Pageable pageable);
}
