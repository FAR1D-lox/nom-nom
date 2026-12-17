package com.nomnom.authorization_service.repository;

import com.nomnom.authorization_service.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    @Modifying
    @Transactional
    @NativeQuery("""
            WITH profiles AS MATERIALIZED (
                SELECT a.id, a.username, a.role, a.mail FROM auth a
                WHERE a.will_removed_at IS NULL
                  AND NOT EXISTS (
                    SELECT 1 FROM outbox_events e
                    WHERE e.aggregate_id = a.id AND e.event_type = 'USER_USERNAME_BACKFILLED'
                  )
                ORDER BY a.id FOR UPDATE
            )
            INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, payload, created_at)
            SELECT 'AUTH', id, 'USER_USERNAME_BACKFILLED',
                   CAST(json_build_object('id', id, 'username', username, 'role', role, 'mail', mail) AS text), CURRENT_TIMESTAMP
            FROM profiles
            """)
    void enqueueProfileBackfill();

    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByIdAsc();
}
