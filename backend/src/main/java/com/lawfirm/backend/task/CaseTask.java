package com.lawfirm.backend.task;

import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.persistence.UpdatableEntity;
import com.lawfirm.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Something to do on a case by a certain time: a plain task, a procedural deadline or a hearing. */
@Getter
@Setter
@Entity
@Table(name = "case_tasks")
public class CaseTask extends UpdatableEntity {

    public enum Kind {
        TASK, DEADLINE, HEARING
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id", columnDefinition = "CHAR(36)")
    private LegalCase legalCase;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Kind kind;

    private String title;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant dueAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to", columnDefinition = "CHAR(36)")
    private User assignedTo;

    private boolean clientVisible;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant completedAt;

    /** How many of the reminders in {@link TaskReminder} have gone out. */
    private int reminderStage;
}
