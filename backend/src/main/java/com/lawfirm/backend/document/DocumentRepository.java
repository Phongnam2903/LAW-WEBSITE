package com.lawfirm.backend.document;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, String> {

    @EntityGraph(attributePaths = "uploadedBy")
    @Query("""
            select d from Document d
            where d.deletedAt is null and (d.caseId = :caseId or d.leadId = :leadId)
            order by d.createdAt desc
            """)
    List<Document> findActive(String caseId, String leadId);

    @Query("select d from Document d where d.id = :id and d.deletedAt is null")
    Optional<Document> findActive(String id);

    /** Hidden documents included. */
    List<Document> findByLeadId(String leadId);
}
