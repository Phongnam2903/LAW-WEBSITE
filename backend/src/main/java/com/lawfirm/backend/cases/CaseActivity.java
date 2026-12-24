package com.lawfirm.backend.cases;

import com.lawfirm.backend.common.persistence.BaseEntity;
import com.lawfirm.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "case_activities")
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CaseActivity extends BaseEntity {

    /** The last three are written by the system, the others by staff. */
    public enum Type {
        NOTE, COURT_FILING, HEARING, NEGOTIATION, CLIENT_CONTACT, STATUS_CHANGE, ASSIGNMENT, DOCUMENT;

        public boolean isManual() {
            return this != STATUS_CHANGE && this != ASSIGNMENT && this != DOCUMENT;
        }
    }

    @Column(columnDefinition = "CHAR(36)")
    private String caseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", columnDefinition = "CHAR(36)")
    private User author;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "activity_type")
    private Type type;

    @Column(name = "activity_details", columnDefinition = "TEXT")
    private String details;
}
