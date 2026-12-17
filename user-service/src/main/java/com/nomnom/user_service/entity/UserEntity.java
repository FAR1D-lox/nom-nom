package com.nomnom.user_service.entity;

import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import com.nomnom.UserRole;
import com.nomnom.user_service.SubscribeVision;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "users", indexes = @Index(name = "idx_users_will_removed_at", columnList = "will_removed_at"))
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UserEntity {

    @Id
    @Column(name = "id", nullable = false, unique = true)
    private Long id;

    @Column(name = "username", nullable = false)
    private String username;

    private String loginName;

    private String mail;

    private Long profileEventId;

    public String getProfileUsername() {
        return loginName == null ? username : loginName;
    }

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private UserRole role = UserRole.DEFAULT;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Builder.Default
    @Column(name = "subscribers_count", nullable = false)
    private Long subscribersCount = 0L;

    @Builder.Default
    @Column(name = "subscriptions_count", nullable = false)
    private Long subscriptionsCount = 0L;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "subscribe_vision", nullable = false)
    private SubscribeVision subscribeVision = SubscribeVision.VISIBLE;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean banned;

    @Column(name = "moderation_event_id")
    private Long moderationEventId;

    public UserRole getEffectiveRole() {
        return banned ? UserRole.BANNED : role;
    }

    @Column(name = "deletion_id")
    private Long deletionId;
}
