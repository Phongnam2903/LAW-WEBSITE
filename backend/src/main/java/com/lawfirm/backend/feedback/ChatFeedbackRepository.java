package com.lawfirm.backend.feedback;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChatFeedbackRepository extends JpaRepository<ChatFeedback, String> {

    @Query("""
            select f from ChatFeedback f
            where (:helpful is null or f.helpful = :helpful) and (:reviewed is null or f.reviewed = :reviewed)
            """)
    Page<ChatFeedback> search(Boolean helpful, Boolean reviewed, Pageable pageable);
}
