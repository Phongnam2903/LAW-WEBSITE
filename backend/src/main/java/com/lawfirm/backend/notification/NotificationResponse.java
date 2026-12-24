package com.lawfirm.backend.notification;

import java.time.Instant;

public record NotificationResponse(String id, String type, String message, String link, boolean isRead,
                                   Instant createdAt) {

    static NotificationResponse of(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getLink(), n.isRead(), n.getCreatedAt());
    }
}
