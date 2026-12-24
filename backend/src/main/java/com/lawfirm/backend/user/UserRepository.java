package com.lawfirm.backend.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRoleAndActiveTrue(RoleName role);

    List<User> findByRoleInAndActiveTrueOrderByFullName(Collection<RoleName> roles);

    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:q is null or u.fullName like concat('%', :q, '%') or u.email like concat('%', :q, '%'))
            """)
    Page<User> search(RoleName role, String q, Pageable pageable);

    /** Returns 0 when this or a later step was already used. */
    @Modifying
    @Query("update User u set u.totpLastStep = :step where u.id = :id and u.totpLastStep < :step")
    int claimTotpStep(String id, long step);
}
