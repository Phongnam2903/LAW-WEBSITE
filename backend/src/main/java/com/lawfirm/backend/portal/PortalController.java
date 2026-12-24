package com.lawfirm.backend.portal;

import com.lawfirm.backend.appointment.AppointmentRepository;
import com.lawfirm.backend.cases.CaseDtos.MessageRequest;
import com.lawfirm.backend.cases.CaseMessageService;
import com.lawfirm.backend.cases.CaseRepository;
import com.lawfirm.backend.cases.CaseStatus;
import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.security.RateLimiter;
import com.lawfirm.backend.document.DocumentService;
import com.lawfirm.backend.invoice.InvoiceDtos.InvoiceResponse;
import com.lawfirm.backend.invoice.InvoiceRepository;
import com.lawfirm.backend.lead.LeadRepository;
import com.lawfirm.backend.portal.PortalDtos.PortalAppointment;
import com.lawfirm.backend.portal.PortalDtos.PortalCase;
import com.lawfirm.backend.portal.PortalDtos.PortalCaseSummary;
import com.lawfirm.backend.portal.PortalDtos.PortalDocument;
import com.lawfirm.backend.portal.PortalDtos.PortalMessage;
import com.lawfirm.backend.portal.PortalDtos.PortalMilestone;
import com.lawfirm.backend.portal.PortalDtos.PortalOverview;
import com.lawfirm.backend.portal.PortalDtos.PortalRequest;
import com.lawfirm.backend.task.CaseTaskRepository;
import com.lawfirm.backend.user.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Map;

/** The client's own view of their matters. {@link PortalSessionInterceptor} supplies the verified email. */
@RestController
@RequestMapping("/portal")
@RequiredArgsConstructor
@Transactional
public class PortalController {

    private final LeadRepository leads;
    private final CaseRepository cases;
    private final AppointmentRepository appointments;
    private final CaseTaskRepository tasks;
    private final InvoiceRepository invoices;
    private final DocumentService documents;
    private final CaseMessageService messages;
    private final RateLimiter rateLimiter;
    private final AppProperties properties;

    @GetMapping("/overview")
    public PortalOverview overview(@RequestAttribute(PortalSessionInterceptor.EMAIL) String email) {
        return new PortalOverview(email,
                leads.findByEmailAndDeletedAtIsNullOrderByCreatedAtDesc(email).stream().map(PortalRequest::of).toList(),
                cases.findForClient(email).stream().map(PortalCaseSummary::of).toList());
    }

    @GetMapping("/cases/{id}")
    public PortalCase get(@RequestAttribute(PortalSessionInterceptor.EMAIL) String email, @PathVariable String id) {
        LegalCase c = own(email, id);
        return new PortalCase(PortalCaseSummary.of(c),
                c.getLawyers().stream().map(User::getFullName).sorted().toList(), c.getClosedAt(),
                appointments.findForClient(c.getLead().getId(), id).stream().map(PortalAppointment::of).toList(),
                tasks.findByLegalCaseIdAndClientVisibleTrueOrderByDueAt(id).stream().map(PortalMilestone::of).toList(),
                documents.listForClient(c).stream().map(PortalDocument::of).toList(),
                messages.list(id).stream().map(PortalMessage::of).toList(),
                invoices.findForClient(id).stream().map(i -> InvoiceResponse.of(i, properties.payment())).toList());
    }

    @PostMapping("/cases/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public void send(@RequestAttribute(PortalSessionInterceptor.EMAIL) String email, @PathVariable String id,
                     @Valid @RequestBody MessageRequest request) {
        rateLimiter.hit("portal-message:" + email, 20, Duration.ofMinutes(10));
        messages.sendFromClient(openCase(email, id), request.content());
    }

    @PostMapping(path = "/cases/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public void upload(@RequestAttribute(PortalSessionInterceptor.EMAIL) String email, @PathVariable String id,
                       @RequestPart("file") MultipartFile file) {
        rateLimiter.hit("portal-upload:" + email, 20, Duration.ofHours(1));
        LegalCase legalCase = openCase(email, id);
        String name = documents.uploadFromClient(legalCase, file).getOriginalName();
        messages.notifyStaff(legalCase, "Khách " + legalCase.getLead().getFullName() + " gửi tài liệu: " + name);
    }

    @GetMapping("/cases/{id}/documents/{documentId}/download")
    public Map<String, String> download(@RequestAttribute(PortalSessionInterceptor.EMAIL) String email,
                                        @PathVariable String id, @PathVariable String documentId) {
        return Map.of("url", documents.downloadUrlForClient(own(email, id), documentId).toString());
    }

    /** Someone else's case answers 404, the same as one that does not exist. */
    private LegalCase own(String email, String id) {
        return cases.findForClient(email).stream().filter(c -> c.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ vụ việc"));
    }

    private LegalCase openCase(String email, String id) {
        LegalCase legalCase = own(email, id);
        if (legalCase.getStatus() == CaseStatus.CLOSED) {
            throw BusinessRuleException.conflict("Hồ sơ đã đóng. Vui lòng liên hệ văn phòng.");
        }
        return legalCase;
    }
}
