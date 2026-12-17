package com.nomnom.user_service.entity;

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

    public static final String USER_SUBSCRIBED = "USER_SUBSCRIBED";
    public static final String USER_SEARCH_CHANGED = "USER_SEARCH_CHANGED";

    public static final String AGGREGATE_TYPE = "USER";
    public static final String USER_REMOVED = "USER_REMOVED";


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

    @Column(name = "search_username")
    private String searchUsername;

    @Column(name = "search_banned")
    private Boolean searchBanned;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

}
