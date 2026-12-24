package com.lawfirm.backend.lead;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** {@code assignee} is the record scope: null sees every lead, a user id sees only that user's. */
public interface LeadRepository extends JpaRepository<Lead, String> {

    @EntityGraph(attributePaths = "assignedTo")
    @Query("""
            select l from Lead l
            where l.deletedAt is null
              and (:assignee is null or l.assignedTo.id = :assignee)
              and (:status is null or l.status = :status)
              and (:source is null or l.source = :source)
              and (:q is null or l.fullName like concat('%', :q, '%') or l.phone like concat('%', :q, '%')
                   or l.email like concat('%', :q, '%') or l.referenceCode like concat('%', :q, '%'))
            """)
    Page<Lead> search(String assignee, LeadStatus status, LeadSource source, String q, Pageable pageable);

    @EntityGraph(attributePaths = "assignedTo")
    @Query("select l from Lead l where l.id = :id and l.deletedAt is null")
    Optional<Lead> findActive(String id);

    /** Locked while its status changes, so two staff members cannot convert the same lead at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lead l where l.id = :id and l.deletedAt is null")
    Optional<Lead> lockActive(String id);

    boolean existsByEmailAndDeletedAtIsNull(String email);

    List<Lead> findByEmailAndDeletedAtIsNullOrderByCreatedAtDesc(String email);

    /** Other leads with the same phone or email: shown as a hint, never merged automatically. */
    @Query("""
            select l from Lead l
            where l.deletedAt is null and l.id <> :id
              and ((:phone is not null and l.phone = :phone) or (:email is not null and l.email = :email))
            order by l.createdAt desc
            """)
    List<Lead> findPossibleDuplicates(String id, String phone, String email, Pageable limit);

    @Query("""
            select l.status, count(l) from Lead l
            where l.deletedAt is null and (:assignee is null or l.assignedTo.id = :assignee) group by l.status
            """)
    List<Object[]> countByStatus(String assignee);

    @Query("""
            select l.source, count(l) from Lead l
            where l.deletedAt is null and (:assignee is null or l.assignedTo.id = :assignee) group by l.source
            """)
    List<Object[]> countBySource(String assignee);

    @Query("""
            select l.createdAt from Lead l
            where l.deletedAt is null and l.createdAt >= :since and (:assignee is null or l.assignedTo.id = :assignee)
            """)
    List<Instant> findCreationTimesSince(String assignee, Instant since);
}
