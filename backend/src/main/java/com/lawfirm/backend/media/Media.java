package com.lawfirm.backend.media;

import com.lawfirm.backend.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "media")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Media extends BaseEntity {

    private String storageKey;

    private String mimeType;

    private long sizeBytes;

    @Column(columnDefinition = "CHAR(36)")
    private String uploadedBy;
}
