package com.lawfirm.backend.cms;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface LegalServiceRepository extends JpaRepository<LegalService, String> {

    Optional<LegalService> findBySlugAndPublishedTrue(String slug);

    boolean existsBySlugAndIdNot(String slug, String id);

    List<LegalService> findByPublishedTrueOrderByTitle();

    List<LegalService> findByPublishedTrueAndCategoryOrderByTitle(ServiceCategory category);

    /** The utf8mb4_0900_ai_ci collation ignores case and Vietnamese accents. */
    @Query("""
            select x from LegalService x
            where x.published = true
              and (x.title like concat('%', :q, '%')
                   or x.summary like concat('%', :q, '%')
                   or x.description like concat('%', :q, '%'))
            order by x.title
            """)
    List<LegalService> search(String q, Limit limit);
}
