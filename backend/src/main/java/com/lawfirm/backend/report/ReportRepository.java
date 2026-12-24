package com.lawfirm.backend.report;

import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.user.User;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.List;

/** Read-only queries across modules for {@link ReportController}. */
public interface ReportRepository extends Repository<Lead, String> {

    @EntityGraph(attributePaths = "assignedTo")
    @Query("""
            select l from Lead l where l.deletedAt is null and l.createdAt >= :from and l.createdAt < :to
            order by l.createdAt desc
            """)
    List<Lead> findLeads(Instant from, Instant to, Limit limit);

    @Query("select count(c) from LegalCase c where c.deletedAt is null and c.openedAt >= :from and c.openedAt < :to")
    long countOpened(Instant from, Instant to);

    @Query("select count(c) from LegalCase c where c.deletedAt is null and c.closedAt >= :from and c.closedAt < :to")
    long countClosed(Instant from, Instant to);

    @Query("""
            select u from User u
            where u.role = com.lawfirm.backend.user.RoleName.LAWYER and u.active = true and u.deletedAt is null
            order by u.fullName
            """)
    List<User> findLawyers();

    @Query("""
            select count(c) from LegalCase c join c.lawyers w
            where w.id = :lawyer and c.deletedAt is null and c.status <> com.lawfirm.backend.cases.CaseStatus.CLOSED
            """)
    long countOpenOf(String lawyer);

    @Query("""
            select count(c) from LegalCase c join c.lawyers w
            where w.id = :lawyer and c.deletedAt is null and c.closedAt >= :from and c.closedAt < :to
            """)
    long countClosedOf(String lawyer, Instant from, Instant to);
}
