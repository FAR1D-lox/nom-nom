package com.nomnom.authorization_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "outbox_events")
@Getter
@Setter
public class OutboxEvent {

    public static final String AGGREGATE_TYPE = "AUTH";
    public static final String USER_MODERATION_CHANGED = "USER_MODERATION_CHANGED";
    public static final String USER_RESTORED = "USER_RESTORED";
    public static final String RECIPE_RESTORE_REQUESTED = "RECIPE_RESTORE_REQUESTED";
    public static final String USER_REGISTERED = "USER_REGISTERED";


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String payload;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;
}
