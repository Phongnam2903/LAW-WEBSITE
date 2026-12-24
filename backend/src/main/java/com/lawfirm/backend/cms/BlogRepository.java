package com.lawfirm.backend.cms;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BlogRepository extends JpaRepository<Blog, String> {

    Optional<Blog> findBySlugAndPublishedTrue(String slug);

    Page<Blog> findByPublishedTrue(Pageable pageable);

    boolean existsBySlugAndIdNot(String slug, String id);

    /** The utf8mb4_0900_ai_ci collation ignores case and Vietnamese accents. */
    @Query("""
            select x from Blog x
            where x.published = true
              and (x.title like concat('%', :q, '%')
                   or x.summary like concat('%', :q, '%')
                   or x.content like concat('%', :q, '%'))
            order by x.publishedAt desc
            """)
    List<Blog> search(String q, Limit limit);
}
