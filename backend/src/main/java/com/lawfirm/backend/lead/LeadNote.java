package com.lawfirm.backend.lead;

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

@Getter
@Entity
@Table(name = "lead_notes")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LeadNote extends BaseEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String leadId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", columnDefinition = "CHAR(36)")
    private User author;

    @Column(columnDefinition = "TEXT")
    private String content;
}
