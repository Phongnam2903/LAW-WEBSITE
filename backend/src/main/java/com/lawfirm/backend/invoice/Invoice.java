package com.lawfirm.backend.invoice;

import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.persistence.UpdatableEntity;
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
import java.time.LocalDate;

/** A fee request on a case. Staff record the payment by hand: no payment gateway is connected. */
@Getter
@Setter
@Entity
@Table(name = "invoices")
public class Invoice extends UpdatableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "case_id", columnDefinition = "CHAR(36)")
    private LegalCase legalCase;

    /** Also the transfer note, which is how a payment is matched to its invoice. */
    private String code;

    private String description;

    /** In dong. */
    private long amount;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant sentAt;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant paidAt;
}
