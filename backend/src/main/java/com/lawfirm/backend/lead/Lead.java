package com.lawfirm.backend.lead;

import com.lawfirm.backend.appointment.AppointmentType;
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

@Getter
@Setter
@Entity
@Table(name = "leads")
public class Lead extends UpdatableEntity {

    /** What the guest quotes when calling the firm; the id itself is never shown publicly. */
    private String referenceCode;

    private String fullName;

    private String email;

    private String phone;

    @Column(columnDefinition = "TEXT")
    private String issueDescription;

    private String practiceArea;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private AppointmentType preferredType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private LeadUrgency urgency = LeadUrgency.NORMAL;

    private String preferredTime;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private LeadSource source;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private LeadStatus status = LeadStatus.NEW;

    private String lostReason;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant consentAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to", columnDefinition = "CHAR(36)")
    private User assignedTo;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant deletedAt;
}
