package com.nomnom.user_service.repository;

import com.nomnom.user_service.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    @Modifying
    @NativeQuery("""
            INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, milestone_key, payload, created_at)
            VALUES ('USER', :targetId, 'USER_SUBSCRIBED',
                    CAST(:targetId AS text) || ':' || CAST(:threshold AS text),
                    CAST(json_build_object('userId', CAST(:userId AS bigint),
                                           'notifiedId', CAST(:targetId AS bigint),
                                           'message', CAST(:message AS text)) AS text),
                    CURRENT_TIMESTAMP)
            ON CONFLICT (milestone_key) DO NOTHING
            """)
    void enqueueMilestone(@Param("targetId") Long targetId, @Param("userId") Long userId,
                          @Param("threshold") long threshold, @Param("message") String message);
    List<OutboxEvent> findTop100ByPublishedAtIsNullOrderByIdAsc();

    @Modifying
    @Transactional
    @NativeQuery("""
            WITH active_users AS MATERIALIZED (
                SELECT u.id, COALESCE(u.login_name, u.username) AS username, u.banned FROM users u
                WHERE u.will_removed_at IS NULL
                  AND NOT EXISTS (SELECT 1 FROM outbox_events e WHERE e.milestone_key = 'search:visibility:' || u.id)
                ORDER BY u.id FOR UPDATE
            )
            INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, milestone_key, search_username, search_banned, created_at)
            SELECT 'USER', id, 'USER_SEARCH_CHANGED', 'search:visibility:' || id, username, banned, CURRENT_TIMESTAMP
            FROM active_users
            ON CONFLICT (milestone_key) DO NOTHING
            """)
    void enqueueSearchBackfill();
}
