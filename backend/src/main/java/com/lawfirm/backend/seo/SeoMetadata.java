package com.lawfirm.backend.seo;

import com.lawfirm.backend.common.persistence.UpdatableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "seo_metadata")
public class SeoMetadata extends UpdatableEntity {

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private SeoTarget targetType;

    @Column(columnDefinition = "CHAR(36)")
    private String targetId;

    private String metaTitle;

    @Column(columnDefinition = "TEXT")
    private String metaDescription;

    private String canonicalUrl;

    private String ogTitle;

    @Column(columnDefinition = "TEXT")
    private String ogDescription;

    private String ogImageUrl;
}
