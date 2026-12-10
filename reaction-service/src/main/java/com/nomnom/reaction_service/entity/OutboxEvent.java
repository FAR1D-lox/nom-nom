package com.nomnom.reaction_service.entity;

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

    public static final String RECIPE_REACTION_REMOVED = "RECIPE_REACTION_REMOVED";
    public static final String RECIPE_REACTION_ADDED = "RECIPE_REACTION_ADDED";
    public static final String COMMENT_REACTION_REMOVED = "COMMENT_REACTION_REMOVED";
    public static final String COMMENT_REACTION_ADDED = "COMMENT_REACTION_ADDED";


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false)
    private String payload;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

}
