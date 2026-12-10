package com.nomnom.reaction_service.repository;

import com.nomnom.reaction_service.entity.RemovedUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

public interface RemovedUserRepository extends JpaRepository<RemovedUser, Long> {

    @Modifying
    @NativeQuery("""
            INSERT INTO removed_users (id) VALUES (:id) ON CONFLICT DO NOTHING
            """)
    void markRemoved(@Param("id") Long userId);
}
