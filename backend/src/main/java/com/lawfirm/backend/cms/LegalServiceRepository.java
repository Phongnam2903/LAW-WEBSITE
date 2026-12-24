package com.lawfirm.backend.cms;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LegalServiceRepository extends JpaRepository<LegalService, String> {

    Optional<LegalService> findBySlugAndPublishedTrue(String slug);

    boolean existsBySlugAndIdNot(String slug, String id);

    List<LegalService> findByPublishedTrueOrderByTitle();

    List<LegalService> findByPublishedTrueAndCategoryOrderByTitle(ServiceCategory category);
}
