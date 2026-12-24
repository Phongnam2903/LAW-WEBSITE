package com.lawfirm.backend.cms;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CaseStudyRepository extends JpaRepository<CaseStudy, String> {

    Optional<CaseStudy> findBySlugAndPublishedTrue(String slug);

    Page<CaseStudy> findByPublishedTrue(Pageable pageable);

    Page<CaseStudy> findByAuthorId(String authorId, Pageable pageable);

    boolean existsBySlugAndIdNot(String slug, String id);

    /** The utf8mb4_0900_ai_ci collation ignores case and Vietnamese accents. */
    @Query("""
            select x from CaseStudy x
            where x.published = true
              and (x.title like concat('%', :q, '%')
                   or x.background like concat('%', :q, '%')
                   or x.challenges like concat('%', :q, '%')
                   or x.legalStrategy like concat('%', :q, '%')
                   or x.outcomes like concat('%', :q, '%'))
            order by x.approvedAt desc
            """)
    List<CaseStudy> search(String q, Limit limit);
}
