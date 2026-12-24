package com.lawfirm.backend.lawyer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LawyerProfileRepository extends JpaRepository<LawyerProfile, String> {

    List<LawyerProfile> findByPublishedTrueOrderByName();

    List<LawyerProfile> findAllByOrderByName();

    Optional<LawyerProfile> findBySlugAndPublishedTrue(String slug);

    boolean existsBySlugAndIdNot(String slug, String id);

    boolean existsByUserId(String userId);
}
