package com.lawfirm.backend.cases;

import com.lawfirm.backend.common.persistence.BaseEntity;
import com.lawfirm.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One message between the client, through the portal, and the staff of a case. */
@Getter
@Entity
@Table(name = "case_messages")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CaseMessage extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String caseId;

    /** Null when the client wrote it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", columnDefinition = "CHAR(36)")
    private User author;

    @Column(columnDefinition = "TEXT")
    private String content;
}
