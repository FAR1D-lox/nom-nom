package com.nomnom.authorization_service.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "lifecycle_cursors", uniqueConstraints = @UniqueConstraint(columnNames = {"scope", "target_id"}))
public class LifecycleCursor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String scope;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(nullable = false)
    private boolean restored;
}
