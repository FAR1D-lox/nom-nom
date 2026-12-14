package com.nomnom.comment_service.entity;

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

    public static final String COMMENT_LIKED = "COMMENT_LIKED";
    public static final String COMMENT_ANSWERED = "COMMENT_ANSWERED";

    public static final String AGGREGATE_TYPE = "COMMENT";
    public static final String COMMENT_RESTORED = "COMMENT_RESTORED";
    public static final String COMMENT_ADDED = "COMMENT_ADDED";
    public static final String COMMENT_REMOVED = "COMMENT_REMOVED";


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

    @Column(nullable = false)
    private String payload;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

}
