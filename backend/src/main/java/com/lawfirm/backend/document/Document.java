package com.lawfirm.backend.document;

import com.lawfirm.backend.common.persistence.BaseEntity;
import com.lawfirm.backend.user.User;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@Entity
@Table(name = "documents")
@AttributeOverride(name = "createdAt",
        column = @Column(name = "uploaded_at", updatable = false, columnDefinition = "TIMESTAMP"))
public class Document extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String caseId;

    @Column(columnDefinition = "CHAR(36)")
    private String leadId;

    /** Null when a guest attached the file to the consultation form. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", columnDefinition = "CHAR(36)")
    private User uploadedBy;

    private String originalName;

    private String storageKey;

    private String mimeType;

    private long sizeBytes;

    /** Shown to the client in the portal. */
    private boolean clientVisible;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant deletedAt;
}
