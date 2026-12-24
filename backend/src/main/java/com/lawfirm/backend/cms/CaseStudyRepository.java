package com.lawfirm.backend.cms;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CaseStudyRepository extends JpaRepository<CaseStudy, String> {

    Optional<CaseStudy> findBySlugAndPublishedTrue(String slug);

    Page<CaseStudy> findByPublishedTrue(Pageable pageable);

    Page<CaseStudy> findByAuthorId(String authorId, Pageable pageable);

    boolean existsBySlugAndIdNot(String slug, String id);
}
