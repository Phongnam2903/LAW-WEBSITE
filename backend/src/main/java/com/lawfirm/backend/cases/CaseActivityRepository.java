package com.lawfirm.backend.cases;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CaseActivityRepository extends JpaRepository<CaseActivity, String> {

    @EntityGraph(attributePaths = "author")
    List<CaseActivity> findByCaseIdOrderByCreatedAtDesc(String caseId);
}
