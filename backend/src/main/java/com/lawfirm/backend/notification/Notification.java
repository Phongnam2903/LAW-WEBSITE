package com.lawfirm.backend.notification;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String userId;

    @Column(name = "notification_type")
    private String type;

    @Column(columnDefinition = "TEXT")
    private String message;

    /** Path in the admin workspace that the notification opens. */
    private String link;

    @Column(name = "is_read")
    private boolean read;
}
