package com.nomnom.view_history_service.repository;

import com.nomnom.view_history_service.entity.ViewHistoryEntry;
import com.nomnom.view_history_service.entity.ViewHistoryEntry.Key;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ViewHistoryRepository extends JpaRepository<ViewHistoryEntry, Key> {

    List<ViewRow> findByIdUserIdAndRemovedAtIsNullOrderByEventIdDesc(
            Long userId,
            Pageable pageable
    );

    List<ViewRow> findByIdUserIdAndRemovedAtIsNullAndEventIdLessThanOrderByEventIdDesc(
            Long userId,
            Long lastEventId,
            Pageable pageable
    );

    @Modifying
    @NativeQuery("""
            INSERT INTO view_history (user_id, recipe_id, event_id, viewed_at, title)
            VALUES (:userId, :recipeId, :eventId, :viewedAt, :title)
            ON CONFLICT (user_id, recipe_id) DO UPDATE
            SET event_id = EXCLUDED.event_id, viewed_at = EXCLUDED.viewed_at, title = EXCLUDED.title, removed_at = NULL
            WHERE view_history.event_id < EXCLUDED.event_id
              AND (view_history.removed_at IS NULL OR view_history.removed_at < EXCLUDED.viewed_at)
            """)
    void recordView(
            @Param("userId") Long userId,
            @Param("recipeId") Long recipeId,
            @Param("eventId") Long eventId,
            @Param("viewedAt") Instant viewedAt,
            @Param("title") String title
    );

    @Modifying
    @NativeQuery("""
            UPDATE view_history SET removed_at = :removedAt
            WHERE user_id = :userId AND recipe_id = :recipeId AND removed_at IS NULL
            """)
    void markRemoved(
            @Param("userId") Long userId,
            @Param("recipeId") Long recipeId,
            @Param("removedAt") Instant removedAt
    );

    interface ViewRow {
        Key getId();
        Long getEventId();
        Instant getViewedAt();
        String getTitle();
    }
}
