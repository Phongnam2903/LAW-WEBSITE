package com.lawfirm.backend.cases;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CaseMessageRepository extends JpaRepository<CaseMessage, String> {

    /** The latest messages, newest first. */
    @EntityGraph(attributePaths = "author")
    List<CaseMessage> findTop200ByCaseIdOrderByCreatedAtDesc(String caseId);
}
