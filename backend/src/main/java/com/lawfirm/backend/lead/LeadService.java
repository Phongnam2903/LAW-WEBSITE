package com.lawfirm.backend.lead;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.document.DocumentService;
import com.lawfirm.backend.lead.LeadDtos.InternalLeadRequest;
import com.lawfirm.backend.lead.LeadDtos.PublicLeadRequest;
import com.lawfirm.backend.lead.LeadDtos.UpdateLeadRequest;
import com.lawfirm.backend.notification.NotificationService;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import com.lawfirm.backend.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LeadService {

    /** No 0/O or 1/I: people read the code out over the phone. */
    private static final String CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final LeadRepository leads;
    private final LeadNoteRepository notes;
    private final LeadAccess access;
    private final UserRepository users;
    private final UserService userService;
    private final DocumentService documents;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public Lead submit(PublicLeadRequest request, MultipartFile attachment) {
        Lead lead = newLead(request.fullName(), request.phone(), request.email(), request.issueDescription(),
                request.practiceArea(), LeadSource.WEBSITE, request.urgency());
        lead.setPreferredType(request.preferredType());
        lead.setPreferredTime(request.preferredTime());
        lead.setConsentAt(Instant.now());
        leads.saveAndFlush(lead);
        if (attachment != null && !attachment.isEmpty()) {
            documents.attachFromGuest(lead, attachment);
        }
        events.publishEvent(new LeadCreatedEvent(lead.getId(), lead.getFullName(), lead.getUrgency()));
        return lead;
    }

    @Transactional
    public Lead register(InternalLeadRequest request) {
        if (!StringUtils.hasText(request.phone()) && !StringUtils.hasText(request.email())) {
            throw BusinessRuleException.badRequest("Cần ít nhất số điện thoại hoặc email");
        }
        Lead lead = newLead(request.fullName(), request.phone(), request.email(), request.issueDescription(),
                request.practiceArea(), request.source(), request.urgency());
        leads.save(lead);
        audit.record("CREATE", "LEAD", lead.getId(), null, snapshot(lead));
        events.publishEvent(new LeadCreatedEvent(lead.getId(), lead.getFullName(), lead.getUrgency()));
        return lead;
    }

    @Transactional
    public Lead update(String id, UpdateLeadRequest request) {
        Lead lead = access.lock(id);
        Map<String, Object> before = snapshot(lead);
        if (request.assignedTo() != null) {
            assign(lead, request.assignedTo());
        }
        if (request.status() != null && request.status() != lead.getStatus()) {
            changeStatus(lead, request.status(), request.lostReason());
        }
        Map<String, Object> after = snapshot(lead);
        if (!before.equals(after)) {
            audit.record("UPDATE", "LEAD", id, before, after);
        }
        return lead;
    }

    @Transactional
    public void addNote(String id, String content) {
        Lead lead = access.get(id);
        notes.save(new LeadNote(lead.getId(), users.getReferenceById(CurrentUser.require().id()), content.trim()));
    }

    private void assign(Lead lead, String assigneeId) {
        if (CurrentUser.require().is(RoleName.LAWYER)) {
            throw new AccessDeniedException("Lawyers cannot assign leads");
        }
        if (lead.getStatus() == LeadStatus.LOST) {
            throw BusinessRuleException.conflict("Yêu cầu tư vấn đã đóng");
        }
        String current = lead.getAssignedTo() == null ? "" : lead.getAssignedTo().getId();
        if (assigneeId.equals(current)) {
            return;
        }
        if (assigneeId.isEmpty()) {
            lead.setAssignedTo(null);
            return;
        }
        User assignee = userService.getAssignable(assigneeId, List.of(RoleName.LAWYER, RoleName.LEGAL_ASSISTANT));
        lead.setAssignedTo(assignee);
        notifications.notify(List.of(assignee), "LEAD_ASSIGNED",
                "Bạn được phân công yêu cầu tư vấn " + lead.getReferenceCode(), "/admin/leads/" + lead.getId());
    }

    private static void changeStatus(Lead lead, LeadStatus target, String lostReason) {
        if (!lead.getStatus().manualTargets().contains(target)) {
            throw BusinessRuleException.conflict(target == LeadStatus.CONVERTED
                    ? "Hãy mở hồ sơ vụ việc để chuyển đổi yêu cầu này"
                    : "Không thể chuyển từ " + lead.getStatus() + " sang " + target);
        }
        if (target == LeadStatus.LOST) {
            if (!StringUtils.hasText(lostReason)) {
                throw BusinessRuleException.badRequest("Vui lòng nhập lý do không tiếp tục");
            }
            lead.setLostReason(lostReason.trim());
        }
        lead.setStatus(target);
    }

    private Lead newLead(String fullName, String phone, String email, String issue, String practiceArea,
                         LeadSource source, LeadUrgency urgency) {
        Lead lead = new Lead();
        lead.setReferenceCode(newReferenceCode());
        lead.setFullName(fullName.trim());
        lead.setPhone(StringUtils.hasText(phone) ? phone.replaceAll("[\\s\\-().]", "") : null);
        lead.setEmail(StringUtils.hasText(email) ? UserService.normalizeEmail(email) : null);
        lead.setIssueDescription(issue.trim());
        lead.setPracticeArea(practiceArea);
        lead.setSource(source);
        lead.setUrgency(urgency == null ? LeadUrgency.NORMAL : urgency);
        return lead;
    }

    private String newReferenceCode() {
        StringBuilder code = new StringBuilder("NH").append(Year.now().getValue()).append('-');
        for (int i = 0; i < 6; i++) {
            code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    private static Map<String, Object> snapshot(Lead lead) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("status", lead.getStatus());
        values.put("assignedTo", lead.getAssignedTo() == null ? null : lead.getAssignedTo().getId());
        values.put("lostReason", lead.getLostReason());
        return values;
    }
}
