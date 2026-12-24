package com.lawfirm.backend.cms;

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
@Table(name = "services")
public class LegalService extends UpdatableEntity {

    private String title;

    private String slug;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ServiceCategory category;

    private String summary;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_published")
    private boolean published;
}
