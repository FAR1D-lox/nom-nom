package com.nomnom.recipe_service.repository;

import com.nomnom.recipe_service.entity.OutboxEvent;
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
            VALUES ('RECIPE', :targetId, 'RECIPE_LIKED',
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
            INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, milestone_key, created_at)
            SELECT 'RECIPE', id, 'RECIPE_SEARCH_CHANGED', 'search:visibility:' || id, CURRENT_TIMESTAMP
            FROM recipes WHERE will_removed_at IS NULL AND status IN (:allowedStatus, :bannedStatus)
            ON CONFLICT (milestone_key) DO NOTHING
            """)
    void enqueueSearchBackfill(@Param("allowedStatus") int allowedStatus, @Param("bannedStatus") int bannedStatus);
}
