package com.lawfirm.backend.notification;

import com.lawfirm.backend.common.config.AppProperties;
import com.lawfirm.backend.user.User;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Collection;

/**
 * Stores each notification, then pushes it over WebSocket and mails it once the transaction commits.
 * A user who is offline, or a push that fails, still finds the stored row in the notification centre.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    record Stored(String userId, NotificationResponse payload) {
    }

    private final NotificationRepository notifications;
    private final SimpMessagingTemplate messaging;
    private final ApplicationEventPublisher events;
    private final MailOutbox mails;
    private final AppProperties properties;

    @Transactional
    public void notify(Collection<User> recipients, String type, String message, String link) {
        for (User recipient : recipients) {
            Notification n = new Notification();
            n.setUserId(recipient.getId());
            n.setType(type);
            n.setMessage(message);
            n.setLink(link);
            notifications.saveAndFlush(n);
            events.publishEvent(new Stored(recipient.getId(), NotificationResponse.of(n)));
            mails.send(recipient.getEmail(), message, message + ".\n\nMở trong hệ thống: " + properties.siteUrl() + link);
        }
    }

    @TransactionalEventListener
    void push(Stored stored) {
        try {
            messaging.convertAndSendToUser(stored.userId(), "/queue/notifications", stored.payload());
        } catch (MessagingException e) {
            log.warn("Không đẩy được thông báo {}", stored.payload().id(), e);
        }
    }
}
