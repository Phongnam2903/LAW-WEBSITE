package com.lawfirm.backend.invoice;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** {@code lawyer} is the record scope: null sees every invoice, a user id only those of their own cases. */
public interface InvoiceRepository extends JpaRepository<Invoice, String> {

    @Query("""
            select i from Invoice i
            where i.legalCase.deletedAt is null
              and (:lawyer is null or exists (select 1 from i.legalCase.lawyers a where a.id = :lawyer))
              and (:caseId is null or i.legalCase.id = :caseId)
              and (:status is null or i.status = :status)
            """)
    Page<Invoice> search(String lawyer, String caseId, InvoiceStatus status, Pageable pageable);

    @Query("""
            select i from Invoice i
            where i.legalCase.id = :caseId
              and i.status in (com.lawfirm.backend.invoice.InvoiceStatus.SENT, com.lawfirm.backend.invoice.InvoiceStatus.PAID)
            order by i.sentAt desc
            """)
    List<Invoice> findForClient(String caseId);

    /** Locked, so two people cannot settle the same invoice at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> lock(String id);

    @Query("""
            select coalesce(sum(i.amount), 0) from Invoice i
            where i.status = com.lawfirm.backend.invoice.InvoiceStatus.PAID and i.paidAt >= :from and i.paidAt < :to
            """)
    long sumPaid(Instant from, Instant to);

    @Query("""
            select coalesce(sum(i.amount), 0) from Invoice i
            where i.status = com.lawfirm.backend.invoice.InvoiceStatus.SENT
            """)
    long sumOutstanding();
}
