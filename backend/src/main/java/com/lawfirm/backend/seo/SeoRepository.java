package com.lawfirm.backend.seo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SeoRepository extends JpaRepository<SeoMetadata, String> {

    Optional<SeoMetadata> findByTargetTypeAndTargetId(SeoTarget targetType, String targetId);

    void deleteByTargetTypeAndTargetId(SeoTarget targetType, String targetId);
}
