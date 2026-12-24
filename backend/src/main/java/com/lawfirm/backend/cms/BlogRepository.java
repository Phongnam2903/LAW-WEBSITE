package com.lawfirm.backend.cms;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BlogRepository extends JpaRepository<Blog, String> {

    Optional<Blog> findBySlugAndPublishedTrue(String slug);

    Page<Blog> findByPublishedTrue(Pageable pageable);

    boolean existsBySlugAndIdNot(String slug, String id);
}
