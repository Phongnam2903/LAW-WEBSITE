package com.lawfirm.backend.lawyer;

import com.lawfirm.backend.common.persistence.UpdatableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "lawyer_profiles")
public class LawyerProfile extends UpdatableEntity {

    @Column(columnDefinition = "CHAR(36)")
    private String userId;

    private String name;

    private String slug;

    private String professionalTitle;

    /** Comma-separated. */
    private String practiceAreas;

    @Column(columnDefinition = "TEXT")
    private String biography;

    @Column(columnDefinition = "TEXT")
    private String experience;

    @Column(columnDefinition = "TEXT")
    private String qualifications;

    private String portraitUrl;

    @Column(name = "is_published")
    private boolean published;
}
