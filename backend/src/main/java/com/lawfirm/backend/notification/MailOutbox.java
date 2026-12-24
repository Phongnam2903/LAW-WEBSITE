package com.lawfirm.backend.notification;

import com.lawfirm.backend.auth.MailSenderService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

/** Mails that belong to a change in the database: sent once it is committed, dropped if it rolls back. */
@Component
@RequiredArgsConstructor
public class MailOutbox {

    private static final String SIGNATURE = "\n\nTrân trọng,\nCông ty Luật Hợp danh Nghiệp Hưng";

    record Mail(String to, String subject, String text, String calendar) {
    }

    private final MailSenderService sender;
    private final ApplicationEventPublisher events;

    /** Does nothing without an address: leads may come with a phone number only. */
    public void send(String to, String subject, String text) {
        send(to, subject, text, null);
    }

    public void send(String to, String subject, String text, String calendar) {
        if (StringUtils.hasText(to)) {
            events.publishEvent(new Mail(to, subject + " - Luật Nghiệp Hưng", text + SIGNATURE, calendar));
        }
    }

    @TransactionalEventListener(fallbackExecution = true)
    void deliver(Mail mail) {
        if (mail.calendar() == null) {
            sender.send(mail.to(), mail.subject(), mail.text());
        } else {
            sender.sendWithCalendar(mail.to(), mail.subject(), mail.text(), mail.calendar());
        }
    }
}
