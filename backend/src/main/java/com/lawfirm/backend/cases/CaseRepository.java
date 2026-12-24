package com.lawfirm.backend.cases;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** {@code lawyer} is the record scope: null sees every case, a user id only the cases assigned to them. */
public interface CaseRepository extends JpaRepository<LegalCase, String> {

    @Query("""
            select c from LegalCase c
            where c.deletedAt is null
              and (:lawyer is null or exists (select 1 from c.lawyers a where a.id = :lawyer))
              and (:status is null or c.status = :status)
              and (:q is null or c.title like concat('%', :q, '%') or c.lead.fullName like concat('%', :q, '%')
                   or c.lead.referenceCode like concat('%', :q, '%'))
            """)
    Page<LegalCase> search(String lawyer, CaseStatus status, String q, Pageable pageable);

    @Query("select c from LegalCase c where c.id = :id and c.deletedAt is null")
    Optional<LegalCase> findActive(String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from LegalCase c where c.id = :id and c.deletedAt is null")
    Optional<LegalCase> lockActive(String id);

    @Query("select c.id from LegalCase c where c.lead.id = :leadId and c.deletedAt is null")
    Optional<String> findIdByLeadId(String leadId);

    @Query("""
            select c.status, count(c) from LegalCase c
            where c.deletedAt is null
              and (:lawyer is null or exists (select 1 from c.lawyers a where a.id = :lawyer))
            group by c.status
            """)
    List<Object[]> countByStatus(String lawyer);
}
