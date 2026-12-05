package com.nomnom.comment_service.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "comments")
public class CommentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "recipe_id")
    private Long RecipeId;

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

}
