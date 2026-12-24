package com.lawfirm.backend.cases;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cases.CaseDtos.ConvertLeadRequest;
import com.lawfirm.backend.cases.CaseDtos.UpdateCaseRequest;
import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.lead.LeadStatus;
import com.lawfirm.backend.notification.MailOutbox;
import com.lawfirm.backend.notification.NotificationService;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import com.lawfirm.backend.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CaseService {

    private final CaseRepository cases;
    private final CaseActivityRepository activities;
    private final CaseAccess access;
    private final LeadAccess leadAccess;
    private final UserRepository users;
    private final UserService userService;
    private final NotificationService notifications;
    private final AuditService audit;
    private final MailOutbox mails;
    private final AppProperties properties;

    /** The case and the lead's CONVERTED status commit together; the unique lead_id is the last guard. */
    @Transactional
    public LegalCase openFromLead(ConvertLeadRequest request) {
        Lead lead = leadAccess.lock(request.leadId());
        if (lead.getStatus() != LeadStatus.QUALIFIED) {
            throw BusinessRuleException.conflict("Chỉ yêu cầu đã đủ điều kiện (QUALIFIED) mới mở được hồ sơ");
        }
        LegalCase legalCase = new LegalCase();
        legalCase.setLead(lead);
        legalCase.setTitle(StringUtils.hasText(request.title()) ? request.title().trim() : "Vụ việc của " + lead.getFullName());
        legalCase.setDescription(StringUtils.hasText(request.description()) ? request.description().trim() : lead.getIssueDescription());
        legalCase.setOpenedAt(Instant.now());
        if (request.lawyerIds() != null && !request.lawyerIds().isEmpty()) {
            legalCase.setLawyers(resolveLawyers(request.lawyerIds()));
        } else if (lead.getAssignedTo() != null && lead.getAssignedTo().getRole() == RoleName.LAWYER) {
            legalCase.getLawyers().add(lead.getAssignedTo());
        }
        lead.setStatus(LeadStatus.CONVERTED);
        cases.saveAndFlush(legalCase);

        log(legalCase, CaseActivity.Type.STATUS_CHANGE, "Mở hồ sơ từ yêu cầu tư vấn " + lead.getReferenceCode());
        audit.record("CONVERT", "LEAD", lead.getId(), Map.of("status", LeadStatus.QUALIFIED),
                Map.of("status", LeadStatus.CONVERTED, "caseId", legalCase.getId()));
        audit.record("CREATE", "CASE", legalCase.getId(), null, snapshot(legalCase));
        notifyAssigned(legalCase, legalCase.getLawyers());
        return legalCase;
    }

    @Transactional
    public LegalCase update(String id, UpdateCaseRequest request) {
        LegalCase legalCase = access.lock(id);
        Map<String, Object> before = snapshot(legalCase);
        if (request.title() != null) {
            legalCase.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            legalCase.setDescription(request.description().trim());
        }
        if (request.lawyerIds() != null) {
            reassign(legalCase, request.lawyerIds());
        }
        if (request.portalEnabled() != null && request.portalEnabled() != legalCase.isPortalEnabled()) {
            setPortalEnabled(legalCase, request.portalEnabled());
        }
        if (request.status() != null && request.status() != legalCase.getStatus()) {
            changeStatus(legalCase, request.status());
        }
        Map<String, Object> after = snapshot(legalCase);
        if (!before.equals(after)) {
            audit.record("UPDATE", "CASE", id, before, after);
        }
        return legalCase;
    }

    @Transactional
    public void addActivity(String id, CaseActivity.Type type, String details) {
        LegalCase legalCase = access.get(id);
        if (!type.isManual()) {
            throw BusinessRuleException.badRequest("Loại hoạt động này do hệ thống tự ghi");
        }
        if (legalCase.getStatus() == CaseStatus.CLOSED) {
            throw BusinessRuleException.conflict("Hồ sơ đã đóng");
        }
        log(legalCase, type, details.trim());
    }

    private void changeStatus(LegalCase legalCase, CaseStatus target) {
        CaseStatus current = legalCase.getStatus();
        if (!current.targets().contains(target)) {
            throw BusinessRuleException.conflict("Không thể chuyển hồ sơ từ " + current + " sang " + target);
        }
        if (current == CaseStatus.CLOSED && !CurrentUser.require().is(RoleName.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only administrators may reopen a case");
        }
        legalCase.setStatus(target);
        legalCase.setClosedAt(target == CaseStatus.CLOSED ? Instant.now() : null);
        log(legalCase, CaseActivity.Type.STATUS_CHANGE, current + " → " + target);
    }

    private void setPortalEnabled(LegalCase legalCase, boolean enabled) {
        String email = legalCase.getLead().getEmail();
        if (enabled && !StringUtils.hasText(email)) {
            throw BusinessRuleException.conflict("Yêu cầu tư vấn chưa có email của khách");
        }
        legalCase.setPortalEnabled(enabled);
        if (enabled) {
            mails.send(email, "Theo dõi hồ sơ trực tuyến",
                    "Quý khách có thể theo dõi tiến độ hồ sơ, tài liệu và nhắn tin với luật sư tại:\n"
                            + properties.siteUrl() + "/portal\n\nĐăng nhập bằng chính địa chỉ email này, không cần mật khẩu.");
        }
    }

    private void reassign(LegalCase legalCase, Set<String> lawyerIds) {
        if (CurrentUser.require().is(RoleName.LAWYER)) {
            throw new AccessDeniedException("Lawyers cannot change case assignments");
        }
        Set<String> current = legalCase.getLawyers().stream().map(User::getId).collect(Collectors.toSet());
        if (current.equals(lawyerIds)) {
            return;
        }
        Set<User> lawyers = resolveLawyers(lawyerIds);
        legalCase.getLawyers().clear();
        legalCase.getLawyers().addAll(lawyers);
        log(legalCase, CaseActivity.Type.ASSIGNMENT, "Luật sư phụ trách: " + (lawyers.isEmpty() ? "chưa có"
                : lawyers.stream().map(User::getFullName).sorted().collect(Collectors.joining(", "))));
        notifyAssigned(legalCase, lawyers.stream().filter(l -> !current.contains(l.getId())).collect(Collectors.toSet()));
    }

    private Set<User> resolveLawyers(Set<String> ids) {
        return ids.stream().map(id -> userService.getAssignable(id, List.of(RoleName.LAWYER)))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private void notifyAssigned(LegalCase legalCase, Set<User> lawyers) {
        notifications.notify(lawyers, "CASE_ASSIGNED", "Bạn được phân công hồ sơ: " + legalCase.getTitle(),
                "/admin/cases/" + legalCase.getId());
    }

    public void log(LegalCase legalCase, CaseActivity.Type type, String details) {
        activities.save(new CaseActivity(legalCase.getId(),
                users.getReferenceById(CurrentUser.require().id()), type, details));
    }

    private static Map<String, Object> snapshot(LegalCase c) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("title", c.getTitle());
        values.put("status", c.getStatus());
        values.put("portalEnabled", c.isPortalEnabled());
        values.put("lawyerIds", c.getLawyers().stream().map(User::getId).sorted().toList());
        return values;
    }
}
