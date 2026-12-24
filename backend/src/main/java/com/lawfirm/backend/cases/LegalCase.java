package com.lawfirm.backend.cases;

import com.lawfirm.backend.common.persistence.UpdatableEntity;
import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "cases")
public class LegalCase extends UpdatableEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id", columnDefinition = "CHAR(36)")
    private Lead lead;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private CaseStatus status = CaseStatus.OPEN;

    /** Lets whoever controls the lead's email open the case in the client portal. */
    private boolean portalEnabled;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant openedAt;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant closedAt;

    @Column(columnDefinition = "TIMESTAMP")
    private Instant deletedAt;

    @ManyToMany
    @BatchSize(size = 50)
    @JoinTable(name = "case_lawyers",
            joinColumns = @JoinColumn(name = "case_id", columnDefinition = "CHAR(36)"),
            inverseJoinColumns = @JoinColumn(name = "lawyer_id", columnDefinition = "CHAR(36)"))
    private Set<User> lawyers = new HashSet<>();
}
