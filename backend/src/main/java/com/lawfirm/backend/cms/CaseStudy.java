package com.lawfirm.backend.cms;

import com.lawfirm.backend.common.persistence.UpdatableEntity;
import com.lawfirm.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Deliberately has no link to a case: a public page must not lead back to a client's record (AS-02). */
@Getter
@Setter
@Entity
@Table(name = "case_studies")
public class CaseStudy extends UpdatableEntity {

    private String title;

    private String slug;

    @Column(columnDefinition = "TEXT")
    private String background;

    @Column(columnDefinition = "TEXT")
    private String challenges;

    @Column(columnDefinition = "TEXT")
    private String legalStrategy;

    @Column(columnDefinition = "TEXT")
    private String outcomes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", columnDefinition = "CHAR(36)")
    private User author;

    @Column(name = "is_published")
    private boolean published;

    @Column(columnDefinition = "CHAR(36)")
    private String approvedBy;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant approvedAt;
}
