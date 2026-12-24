package com.lawfirm.backend.invoice;

import com.lawfirm.backend.common.config.AppProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class InvoiceDtos {

    private InvoiceDtos() {
    }

    public record CreateInvoiceRequest(@NotBlank @Size(max = 500) String description,
                                       @NotNull @Min(1000) @Max(100_000_000_000L) Long amount, LocalDate dueDate) {
    }

    /** Absent fields stay unchanged. Only a draft may change its content. */
    public record UpdateInvoiceRequest(@Size(min = 1, max = 500) String description,
                                       @Min(1000) @Max(100_000_000_000L) Long amount, LocalDate dueDate,
                                       InvoiceStatus status) {
        boolean changesContent() {
            return description != null || amount != null || dueDate != null;
        }
    }

    /** Where to transfer the money; {@code qr} is the text to draw as a QR code. */
    public record PaymentInfo(String bankName, String accountNumber, String accountName, String note, String qr) {
    }

    /** {@code payment} is present only while the invoice waits for a transfer and the account is configured. */
    public record InvoiceResponse(String id, String caseId, String caseTitle, String clientName, String code,
                                  String description, long amount, LocalDate dueDate, InvoiceStatus status,
                                  Instant sentAt, Instant paidAt, Instant createdAt, PaymentInfo payment) {
        public static InvoiceResponse of(Invoice i, AppProperties.Payment account) {
            PaymentInfo payment = i.getStatus() != InvoiceStatus.SENT || !account.isConfigured() ? null
                    : new PaymentInfo(account.bankName(), account.accountNumber(), account.accountName(), i.getCode(),
                    VietQr.of(account.bankBin(), account.accountNumber(), i.getAmount(), i.getCode()));
            return new InvoiceResponse(i.getId(), i.getLegalCase().getId(), i.getLegalCase().getTitle(),
                    i.getLegalCase().getLead().getFullName(), i.getCode(), i.getDescription(), i.getAmount(),
                    i.getDueDate(), i.getStatus(), i.getSentAt(), i.getPaidAt(), i.getCreatedAt(), payment);
        }
    }
}
