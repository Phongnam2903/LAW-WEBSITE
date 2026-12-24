package com.lawfirm.backend.cases;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.notification.MailOutbox;
import com.lawfirm.backend.notification.NotificationService;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CaseMessageService {

    private final CaseMessageRepository messages;
    private final CaseAccess access;
    private final UserRepository users;
    private final NotificationService notifications;
    private final MailOutbox mails;
    private final AppProperties properties;

    public List<CaseMessage> list(String caseId) {
        return messages.findTop200ByCaseIdOrderByCreatedAtDesc(caseId);
    }

    @Transactional
    public void sendFromStaff(String caseId, String content) {
        LegalCase legalCase = access.get(caseId);
        if (!legalCase.isPortalEnabled()) {
            throw BusinessRuleException.conflict("Hãy bật cổng khách hàng cho hồ sơ này trước khi nhắn tin");
        }
        messages.save(new CaseMessage(caseId, users.getReferenceById(CurrentUser.require().id()), content.trim()));
        // The text stays out of the mail: mail is not a confidential channel.
        mails.send(legalCase.getLead().getEmail(), "Tin nhắn mới về hồ sơ của Quý khách",
                "Luật sư vừa gửi tin nhắn cho Quý khách. Vui lòng đăng nhập cổng khách hàng để xem:\n"
                        + properties.siteUrl() + "/portal");
    }

    @Transactional
    public void sendFromClient(LegalCase legalCase, String content) {
        messages.save(new CaseMessage(legalCase.getId(), null, content.trim()));
        notifyStaff(legalCase, "Khách " + legalCase.getLead().getFullName() + " gửi tin nhắn mới");
    }

    /** The lawyers of the case, or the office while it has none. */
    public void notifyStaff(LegalCase legalCase, String message) {
        Collection<User> staff = legalCase.getLawyers().isEmpty()
                ? users.findByRoleInAndActiveTrueOrderByFullName(List.of(RoleName.SUPER_ADMIN, RoleName.LEGAL_ASSISTANT))
                : legalCase.getLawyers();
        notifications.notify(staff, "CLIENT_MESSAGE", message, "/admin/cases/" + legalCase.getId());
    }
}
