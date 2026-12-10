package com.nomnom.authorization_service.entity;

import java.time.Instant;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.*;
import lombok.*;
import com.nomnom.UserRole;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "auth", indexes = @Index(name = "idx_auth_will_removed_at", columnList = "will_removed_at"))
@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AuthorizationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "username", nullable = false, unique = true)
    private String username;

    @Column(name = "mail", nullable = false, unique = true)
    private String mail;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private UserRole role;

    @CreationTimestamp
    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean banned;

    @Column(name = "deletion_id")
    private Long deletionId;
}
