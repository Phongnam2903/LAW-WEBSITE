package com.lawfirm.backend.lead;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeadNoteRepository extends JpaRepository<LeadNote, String> {

    @EntityGraph(attributePaths = "author")
    List<LeadNote> findByLeadIdOrderByCreatedAtDesc(String leadId);

    void deleteByLeadId(String leadId);
}
