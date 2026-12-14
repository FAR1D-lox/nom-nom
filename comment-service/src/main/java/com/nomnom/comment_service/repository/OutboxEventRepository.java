package com.nomnom.comment_service.repository;

import com.nomnom.comment_service.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    @Modifying
    @NativeQuery("""
            INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, milestone_key, payload, created_at)
            VALUES ('COMMENT', :targetId, 'COMMENT_LIKED',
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

}
