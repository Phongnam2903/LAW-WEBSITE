package com.lawfirm.backend.feedback;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** One AI answer a visitor chose to rate. Other conversations never leave the visitor's browser. */
@Getter
@Setter
@Entity
@Table(name = "chat_feedback")
public class ChatFeedback extends BaseEntity {

    private boolean helpful;

    @Column(columnDefinition = "TEXT")
    private String question;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String answer;

    private String comment;

    private boolean reviewed;
}
