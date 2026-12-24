package com.lawfirm.backend.notification;

import com.lawfirm.backend.lead.LeadCreatedEvent;
import com.lawfirm.backend.lead.LeadUrgency;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/** Runs after the lead is committed, in its own transaction: a failure here never loses the lead. */
@Component
@RequiredArgsConstructor
public class NewLeadNotifier {

    private static final Logger log = LoggerFactory.getLogger(NewLeadNotifier.class);

    private final UserRepository users;
    private final NotificationService notifications;
    private final PlatformTransactionManager transactions;

    @TransactionalEventListener
    void onLeadCreated(LeadCreatedEvent event) {
        TransactionTemplate tx = new TransactionTemplate(transactions);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            tx.executeWithoutResult(status -> notifications.notify(
                    users.findByRoleInAndActiveTrueOrderByFullName(
                            List.of(RoleName.SUPER_ADMIN, RoleName.LEGAL_ASSISTANT)),
                    "NEW_LEAD",
                    (event.urgency() == LeadUrgency.EMERGENCY ? "KHẨN CẤP: yêu cầu tư vấn mới từ " : "Yêu cầu tư vấn mới từ ")
                            + event.fullName(),
                    "/admin/leads/" + event.leadId()));
        } catch (RuntimeException e) {
            log.error("Không tạo được thông báo cho lead {}", event.leadId(), e);
        }
    }
}
