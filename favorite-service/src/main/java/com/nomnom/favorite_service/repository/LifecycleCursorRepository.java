package com.nomnom.favorite_service.repository;

import com.nomnom.favorite_service.entity.LifecycleCursor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

public interface LifecycleCursorRepository extends JpaRepository<LifecycleCursor, Long> {

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(:scope || ':' || CAST(:targetId AS text), 0))
            """)
    Integer lockTarget(@Param("scope") String scope, @Param("targetId") Long targetId);

    boolean existsByScopeAndTargetIdAndRestoredFalse(String scope, Long targetId);

    @Modifying
    @NativeQuery("""
            INSERT INTO lifecycle_cursors (scope, target_id, event_id, restored)
            VALUES (:scope, :targetId, :eventId, :restored)
            ON CONFLICT (scope, target_id) DO UPDATE SET event_id = EXCLUDED.event_id, restored = EXCLUDED.restored
            WHERE lifecycle_cursors.event_id < EXCLUDED.event_id
               OR (lifecycle_cursors.event_id = EXCLUDED.event_id AND EXCLUDED.restored AND NOT lifecycle_cursors.restored)
            """)
    int advance(@Param("scope") String scope, @Param("targetId") Long targetId,
                @Param("eventId") Long eventId, @Param("restored") boolean restored);
}
