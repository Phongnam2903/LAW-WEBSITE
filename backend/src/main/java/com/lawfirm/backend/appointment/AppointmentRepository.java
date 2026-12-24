package com.lawfirm.backend.appointment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** {@code lawyer} is the record scope: null sees all, a user id only appointments of their leads and cases. */
public interface AppointmentRepository extends JpaRepository<Appointment, String> {

    String IN_SCOPE = """
            (:lawyer is null or l.assignedTo.id = :lawyer
             or exists (select 1 from c.lawyers a where a.id = :lawyer))
            """;

    @Query("select a from Appointment a left join a.lead l left join a.legalCase c where " + IN_SCOPE + """
              and (:status is null or a.status = :status)
              and (:leadId is null or l.id = :leadId)
              and (:caseId is null or c.id = :caseId)
              and (:from is null or a.scheduledAt >= :from)
              and (:to is null or a.scheduledAt < :to)
            """)
    Page<Appointment> search(String lawyer, AppointmentStatus status, String leadId, String caseId,
                             Instant from, Instant to, Pageable pageable);

    @Query("select a.status, count(a) from Appointment a left join a.lead l left join a.legalCase c where "
            + IN_SCOPE + " group by a.status")
    List<Object[]> countByStatus(String lawyer);

    /** Open appointments of any of the {@code staff} that start inside the window. */
    @Query("""
            select distinct a from Appointment a left join a.lead l left join a.legalCase c left join c.lawyers w
            where a.status in (com.lawfirm.backend.appointment.AppointmentStatus.PENDING,
                               com.lawfirm.backend.appointment.AppointmentStatus.CONFIRMED)
              and (l.assignedTo.id in :staff or w.id in :staff)
              and a.scheduledAt > :from and a.scheduledAt < :to
            order by a.scheduledAt
            """)
    List<Appointment> findBooked(Collection<String> staff, Instant from, Instant to);

    @Query("""
            select a from Appointment a
            where a.status = com.lawfirm.backend.appointment.AppointmentStatus.CONFIRMED
              and a.remindedAt is null and a.scheduledAt > :now and a.scheduledAt <= :until
            """)
    List<Appointment> findUnreminded(Instant now, Instant until);

    @Modifying
    @Query("update Appointment a set a.remindedAt = :now where a.id = :id and a.remindedAt is null")
    int claimReminder(String id, Instant now);

    @Query("""
            select a from Appointment a left join a.lead l left join a.legalCase c
            where (l.id = :leadId or c.id = :caseId) and a.status <> com.lawfirm.backend.appointment.AppointmentStatus.PENDING
            order by a.scheduledAt desc
            """)
    List<Appointment> findForClient(String leadId, String caseId);
}
