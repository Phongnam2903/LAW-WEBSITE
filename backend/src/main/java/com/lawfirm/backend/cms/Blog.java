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

@Getter
@Setter
@Entity
@Table(name = "blogs")
public class Blog extends UpdatableEntity {

    private String title;

    private String slug;

    private String summary;

    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", columnDefinition = "CHAR(36)")
    private User author;

    @Column(name = "is_published")
    private boolean published;

    /** First publication; kept when a post is unpublished and published again. */
    @Column(columnDefinition = "TIMESTAMP")
    private Instant publishedAt;
}
