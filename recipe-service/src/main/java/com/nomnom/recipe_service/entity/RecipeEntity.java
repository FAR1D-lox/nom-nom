package com.nomnom.recipe_service.entity;

import org.hibernate.annotations.SQLRestriction;
import org.hibernate.annotations.DynamicUpdate;
import com.nomnom.recipe_service.enums.DietType;
import com.nomnom.recipe_service.enums.DishTaste;
import com.nomnom.recipe_service.enums.DishType;
import com.nomnom.recipe_service.enums.RecipeStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@DynamicUpdate
@SQLRestriction("will_removed_at IS NULL")
@Table(name = "recipes", indexes = @Index(name = "idx_recipes_will_removed_at", columnList = "will_removed_at"))
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RecipeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE)
    @Column(name = "id")
    private Long id;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Builder.Default
    @Column(name = "likes_count", nullable = false)
    private Long likesCount = 0L;

    @Builder.Default
    @Column(name = "dislikes_count", nullable = false)
    private Long dislikesCount = 0L;

    @Builder.Default
    @Column(name = "views_count", nullable = false)
    private Long viewsCount = 0L;

    @Builder.Default
    @Column(name = "comments_count", nullable = false)
    private Long commentsCount = 0L;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "diet_types", columnDefinition = "jsonb")
    private Set<DietType> dietTypes = new HashSet<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dish_tastes", columnDefinition = "jsonb")
    private Set<DishTaste> dishTastes = new HashSet<>();

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dish_types", columnDefinition = "jsonb")
    private Set<DishType> dishTypes = new HashSet<>();

    @Builder.Default
    @Column(name = "status", nullable = false)
    private RecipeStatus status = RecipeStatus.ALLOWED;

    @Column(name = "video_url")
    private String videoUrl;

    @Column(name = "preview_url")
    private String previewUrl;

    @Column(name = "preview_object_key")
    private String previewObjectKey;

    @Column(name = "video_object_key")
    private String videoObjectKey;

    @Column(name = "will_removed_at", updatable = false)
    private Instant willRemovedAt;

    @Column(name = "status_before_removal")
    private RecipeStatus statusBeforeRemoval;

    @Column(name = "manually_removed", nullable = false, columnDefinition = "boolean default false")
    private boolean manuallyRemoved;
}
