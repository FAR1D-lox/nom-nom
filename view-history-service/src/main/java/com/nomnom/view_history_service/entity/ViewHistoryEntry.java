package com.nomnom.view_history_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

@Entity
@Table(name = "view_history", indexes = @Index(name = "idx_view_history_user_event", columnList = "user_id,event_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ViewHistoryEntry {

    @EmbeddedId
    private Key id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "viewed_at", nullable = false)
    private Instant viewedAt;

    @Column(name = "title")
    private String title;

    @Column(name = "removed_at")
    private Instant removedAt;

    @Embeddable
    public record Key(
            @Column(name = "user_id") Long userId,
            @Column(name = "recipe_id") Long recipeId
    ) implements Serializable {
    }
}
