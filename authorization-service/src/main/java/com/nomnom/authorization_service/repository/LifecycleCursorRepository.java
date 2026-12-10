package com.nomnom.authorization_service.repository;

import com.nomnom.authorization_service.entity.LifecycleCursor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

public interface LifecycleCursorRepository extends JpaRepository<LifecycleCursor, Long> {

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
