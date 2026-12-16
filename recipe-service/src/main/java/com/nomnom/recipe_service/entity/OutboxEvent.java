package com.nomnom.recipe_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "outbox_events")
@Getter
@Setter
public class OutboxEvent {

    public static final String RECIPE_LIKED = "RECIPE_LIKED";
    public static final String RECIPE_VIEWED = "RECIPE_VIEWED";

    public static final String AGGREGATE_TYPE = "RECIPE";
    public static final String RECIPE_ADDED = "RECIPE_ADDED";
    public static final String RECIPE_SEARCH_CHANGED = "RECIPE_SEARCH_CHANGED";
    public static final String RECIPE_RESTORED = "RECIPE_RESTORED";
    public static final String RECIPE_REMOVED = "RECIPE_REMOVED";
    public static final String RECIPE_BANNED = "RECIPE_BANNED";
    public static final String RECIPE_UNBANNED = "RECIPE_UNBANNED";


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "milestone_key", unique = true)
    private String milestoneKey;

    private String payload;

    @Column(name = "viewer_id")
    private Long viewerId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

}
