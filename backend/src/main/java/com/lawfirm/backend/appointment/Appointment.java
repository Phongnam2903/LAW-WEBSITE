package com.lawfirm.backend.appointment;

import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.persistence.UpdatableEntity;
import com.lawfirm.backend.lead.Lead;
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
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;

/** Belongs to exactly one of a lead or a case. */
@Getter
@Setter
@Entity
@Table(name = "appointments")
public class Appointment extends UpdatableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id", columnDefinition = "CHAR(36)")
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id", columnDefinition = "CHAR(36)")
    private LegalCase legalCase;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "appointment_type")
    private AppointmentType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant scheduledAt;

    private int durationMinutes = 60;

    private String locationOrLink;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant remindedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", columnDefinition = "CHAR(36)")
    private User createdBy;

    public Instant endsAt() {
        return scheduledAt.plus(durationMinutes, ChronoUnit.MINUTES);
    }

    /** The lead behind the appointment, whether it is booked on the lead itself or on its case. */
    public Lead client() {
        return lead != null ? lead : legalCase.getLead();
    }

    /** The staff who attend. */
    public Collection<User> attendees() {
        if (legalCase != null) {
            return legalCase.getLawyers();
        }
        return lead.getAssignedTo() == null ? List.of() : List.of(lead.getAssignedTo());
    }
}
