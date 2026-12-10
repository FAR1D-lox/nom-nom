package com.nomnom.comment_service.entity;

import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "comments", indexes = @Index(name = "idx_comments_will_removed_at", columnList = "will_removed_at"))
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CommentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "recipe_id")
    private Long recipeId;

    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "likes_count", nullable = false)
    private Long likesCount = 0L;

    @Column(name = "dislikes_count", nullable = false)
    private Long dislikesCount = 0L;

    @Column(name = "comments_count", nullable = false)
    private Long commentsCount = 0L;

    @Column(name = "message", nullable = false)
    private String message;

    @CreationTimestamp
    @Column(name = "commented_at", nullable = false)
    private Instant commentedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;

    @Column(name = "manually_removed", nullable = false, columnDefinition = "boolean default false")
    private boolean manuallyRemoved;

    @Column(name = "recoverable_removal", nullable = false, columnDefinition = "boolean default false")
    private boolean recoverableRemoval;
}
