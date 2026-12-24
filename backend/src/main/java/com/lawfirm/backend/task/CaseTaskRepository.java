package com.lawfirm.backend.task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

/** {@code lawyer} is the record scope: null sees every task, a user id only those on their own cases. */
public interface CaseTaskRepository extends JpaRepository<CaseTask, String> {

    @EntityGraph(attributePaths = {"legalCase", "assignedTo"})
    @Query("""
            select t from CaseTask t
            where t.legalCase.deletedAt is null
              and (:lawyer is null or exists (select 1 from t.legalCase.lawyers a where a.id = :lawyer))
              and (:caseId is null or t.legalCase.id = :caseId)
              and (:assignee is null or t.assignedTo.id = :assignee)
              and (:open is null or (:open = true and t.completedAt is null) or (:open = false and t.completedAt is not null))
              and (:from is null or t.dueAt >= :from)
              and (:to is null or t.dueAt < :to)
            """)
    Page<CaseTask> search(String lawyer, String caseId, String assignee, Boolean open, Instant from, Instant to,
                          Pageable pageable);

    List<CaseTask> findByLegalCaseIdAndClientVisibleTrueOrderByDueAt(String caseId);

    @Query("""
            select t from CaseTask t
            where t.completedAt is null and t.reminderStage < 3 and t.dueAt <= :until
              and t.legalCase.deletedAt is null
              and t.legalCase.status <> com.lawfirm.backend.cases.CaseStatus.CLOSED
            """)
    List<CaseTask> findNeedingReminder(Instant until);

    @Modifying
    @Query("update CaseTask t set t.reminderStage = :stage where t.id = :id and t.reminderStage < :stage")
    int claimReminder(String id, int stage);
}
