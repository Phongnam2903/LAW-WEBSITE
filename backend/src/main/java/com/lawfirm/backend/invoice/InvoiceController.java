package com.lawfirm.backend.invoice;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cases.CaseAccess;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.util.OfficeTime;
import com.lawfirm.backend.common.util.ReferenceCodes;
import com.lawfirm.backend.invoice.InvoiceDtos.CreateInvoiceRequest;
import com.lawfirm.backend.invoice.InvoiceDtos.InvoiceResponse;
import com.lawfirm.backend.invoice.InvoiceDtos.UpdateInvoiceRequest;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.notification.MailOutbox;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT')")
public class InvoiceController {

    private final InvoiceRepository invoices;
    private final CaseAccess access;
    private final MailOutbox mails;
    private final AuditService audit;
    private final AppProperties properties;

    /** Lawyers may read the invoices of their cases; only the office writes them. */
    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')")
    public PageResponse<InvoiceResponse> list(@RequestParam(required = false) String caseId,
                                              @RequestParam(required = false) InvoiceStatus status,
                                              @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(invoices.search(LeadAccess.scopeOf(CurrentUser.require()), caseId, status, pageable),
                this::response);
    }

    @PostMapping("/cases/{caseId}/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse create(@PathVariable String caseId, @Valid @RequestBody CreateInvoiceRequest request) {
        Invoice invoice = new Invoice();
        invoice.setLegalCase(access.get(caseId));
        invoice.setCode("PD" + LocalDate.now(OfficeTime.ZONE).getYear() + ReferenceCodes.random(6));
        invoice.setDescription(request.description().trim());
        invoice.setAmount(request.amount());
        invoice.setDueDate(request.dueDate());
        invoices.save(invoice);
        audit.record("CREATE", "INVOICE", invoice.getId(), null, snapshot(invoice));
        return response(invoice);
    }

    @PatchMapping("/invoices/{id}")
    public InvoiceResponse update(@PathVariable String id, @Valid @RequestBody UpdateInvoiceRequest request) {
        Invoice invoice = invoices.lock(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiếu thu phí"));
        access.get(invoice.getLegalCase().getId());
        Map<String, Object> before = snapshot(invoice);
        if (request.changesContent()) {
            if (invoice.getStatus() != InvoiceStatus.DRAFT) {
                throw BusinessRuleException.conflict("Chỉ sửa được phiếu nháp. Hãy hủy phiếu này và lập phiếu mới.");
            }
            if (request.description() != null) {
                invoice.setDescription(request.description().trim());
            }
            if (request.amount() != null) {
                invoice.setAmount(request.amount());
            }
            if (request.dueDate() != null) {
                invoice.setDueDate(request.dueDate());
            }
        }
        if (request.status() != null && request.status() != invoice.getStatus()) {
            changeStatus(invoice, request.status());
        }
        Map<String, Object> after = snapshot(invoice);
        if (!before.equals(after)) {
            audit.record("UPDATE", "INVOICE", id, before, after);
        }
        return response(invoice);
    }

    private void changeStatus(Invoice invoice, InvoiceStatus target) {
        if (!invoice.getStatus().targets().contains(target)) {
            throw BusinessRuleException.conflict("Không thể chuyển phiếu từ " + invoice.getStatus() + " sang " + target);
        }
        invoice.setStatus(target);
        if (target == InvoiceStatus.SENT) {
            invoice.setSentAt(Instant.now());
            announce(invoice);
        } else if (target == InvoiceStatus.PAID) {
            invoice.setPaidAt(Instant.now());
            mails.send(invoice.getLegalCase().getLead().getEmail(), "Đã nhận thanh toán " + invoice.getCode(),
                    "Chúng tôi đã nhận đủ " + dong(invoice.getAmount()) + " cho phiếu " + invoice.getCode() + ". Xin cảm ơn Quý khách.");
        }
    }

    private void announce(Invoice invoice) {
        AppProperties.Payment account = properties.payment();
        mails.send(invoice.getLegalCase().getLead().getEmail(), "Phiếu thu phí dịch vụ " + invoice.getCode(),
                "Nội dung: " + invoice.getDescription()
                        + "\nSố tiền: " + dong(invoice.getAmount())
                        + (invoice.getDueDate() == null ? "" : "\nHạn thanh toán: "
                        + invoice.getDueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                        + (!account.isConfigured() ? "\n\nVăn phòng sẽ liên hệ để hướng dẫn thanh toán."
                        : "\n\nChuyển khoản tới: " + account.accountNumber() + ", " + account.bankName() + ", "
                        + account.accountName() + "\nNội dung chuyển khoản: " + invoice.getCode())
                        + (invoice.getLegalCase().isPortalEnabled() ? "\n\nXem phiếu và mã QR tại: " + properties.siteUrl() + "/portal" : ""));
    }

    private InvoiceResponse response(Invoice invoice) {
        return InvoiceResponse.of(invoice, properties.payment());
    }

    private static String dong(long amount) {
        return "%,d đồng".formatted(amount).replace(',', '.');
    }

    private static Map<String, Object> snapshot(Invoice i) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("code", i.getCode());
        values.put("description", i.getDescription());
        values.put("amount", i.getAmount());
        values.put("dueDate", i.getDueDate());
        values.put("status", i.getStatus());
        return values;
    }
}
