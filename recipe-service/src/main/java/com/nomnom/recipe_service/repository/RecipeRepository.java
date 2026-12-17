package com.nomnom.recipe_service.repository;

import com.nomnom.NotificationCounterChange;

import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.enums.RecipeStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<RecipeEntity, Long> {
    @Modifying
    @NativeQuery("""
            INSERT INTO counted_recipe_views (recipe_id, user_id, view_date)
            VALUES (:recipeId, :userId, :viewDate)
            ON CONFLICT DO NOTHING
            """)
    int recordDailyView(@Param("recipeId") Long recipeId, @Param("userId") Long userId,
                        @Param("viewDate") LocalDate viewDate);

    @Modifying
    @NativeQuery("UPDATE recipes SET views_count = views_count + 1 WHERE id = :recipeId")
    void incrementViews(@Param("recipeId") Long recipeId);

    List<RecipeEntity> findByCreatorIdAndStatusInOrderByIdDesc(
            Long creatorId, List<RecipeStatus> statuses, Pageable pageable);

    List<RecipeEntity> findByCreatorIdAndStatusInAndIdLessThanOrderByIdDesc(
            Long creatorId, List<RecipeStatus> statuses, Long cursor, Pageable pageable);

    boolean existsByIdAndStatus(Long recipeId, RecipeStatus status);

    Optional<RecipeEntity> findByIdAndStatusNot(Long recipeId, RecipeStatus status);

    Optional<RecipeEntity> findByIdAndStatus(Long recipeId, RecipeStatus status);

    List<RecipeEntity> findAllByIdInAndStatus(List<Long> ids, RecipeStatus status);

    List<RecipeEntity> findAllByIdInAndStatusIn(List<Long> ids, List<RecipeStatus> statuses);

    @Query("SELECT r.id FROM RecipeEntity r WHERE r.creatorId = :userId ORDER BY r.id")
    List<Long> findIdsByCreatorId(@Param("userId") Long userId);

    @Modifying
    @NativeQuery("""
        UPDATE recipes r
        SET comments_count = comments_count + 1
        WHERE r.id = :recipeId""")
    void addToCommentsCount(@Param("recipeId") Long recipeId);

    @Modifying
    @NativeQuery("""
        UPDATE recipes r
        SET comments_count = comments_count - :count
        WHERE r.id = :recipeId
        """)
    void removeFromCommentsCount(
            @Param("recipeId") Long recipeId,
            @Param("count") Long count
    );

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('recipe:' || CAST(:recipeId AS text), 0))
            """)
    Integer lockRecipe(@Param("recipeId") Long recipeId);

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('ingredient:' || CAST(:ingredientId AS text), 0))
            """)
    Integer lockIngredient(@Param("ingredientId") Long ingredientId);

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('user:' || CAST(:userId AS text), 0))
            """)
    Integer lockUser(@Param("userId") Long userId);

    @NativeQuery("""
            WITH marked AS (
                UPDATE recipes SET will_removed_at = :deadline, status_before_removal = status, status = :removedStatus
                WHERE id IN (:ids) AND will_removed_at IS NULL
                RETURNING id
            ) SELECT id FROM marked
            """)
    List<Long> markRemoved(@Param("ids") List<Long> recipeIds, @Param("removedStatus") int removedStatus, @Param("deadline") Instant deadline);

    @Modifying
    @NativeQuery("""
            WITH expired AS (
                DELETE FROM recipes WHERE will_removed_at <= CURRENT_TIMESTAMP RETURNING id
            )
            DELETE FROM recipes_ingredients WHERE recipe_id IN (SELECT id FROM expired)
            """)
    void purgeExpired();

    @Modifying
    @NativeQuery("""
            INSERT INTO processed_comment_events (id) VALUES (:id) ON CONFLICT DO NOTHING
            """)
    int recordCommentEvent(@Param("id") Long eventId);

    @Modifying
    @NativeQuery("""
            INSERT INTO processed_reaction_events (id) VALUES (:eventId)
            ON CONFLICT (id) DO NOTHING
            """)
    int recordReactionEvent(@Param("eventId") Long eventId);

    @NativeQuery("""
            WITH updated AS (
                UPDATE recipes
                SET likes_count = likes_count + :likesChange,
                    dislikes_count = dislikes_count + :dislikesChange
                WHERE id = :targetId
                RETURNING creator_id, likes_count
            )
            SELECT creator_id AS "userId", likes_count - :likesChange AS "previousCount",
                   likes_count AS "currentCount" FROM updated
            """)
    Optional<NotificationCounterChange> updateReactionCounts(
            @Param("targetId") Long targetId,
            @Param("likesChange") int likesChange,
            @Param("dislikesChange") int dislikesChange);

    @Modifying
    @NativeQuery("UPDATE recipes SET manually_removed = true WHERE id = :id")
    void markManuallyRemoved(@Param("id") Long recipeId);

    @Modifying
    @NativeQuery("INSERT INTO removed_ingredients (id) VALUES (:id) ON CONFLICT DO NOTHING")
    void rememberRemovedIngredient(@Param("id") Long ingredientId);

    @NativeQuery("SELECT id FROM recipes WHERE creator_id = :ownerId AND will_removed_at IS NOT NULL ORDER BY id")
    List<Long> findRemovedIdsByCreator(@Param("ownerId") Long ownerId);

    @Modifying
    @NativeQuery("""
            UPDATE recipes SET manually_removed = false
            WHERE id = :recipeId AND creator_id = :ownerId
              AND will_removed_at > CURRENT_TIMESTAMP AND will_removed_at <= :eligibleDeadline
            """)
    int releaseManualRemoval(@Param("recipeId") Long recipeId, @Param("ownerId") Long ownerId,
                             @Param("eligibleDeadline") Instant eligibleDeadline);

    @NativeQuery("""
            WITH restored AS (
                UPDATE recipes r
                SET will_removed_at = NULL, status = r.status_before_removal, status_before_removal = NULL
                WHERE r.id IN (:ids) AND r.will_removed_at > CURRENT_TIMESTAMP
                  AND r.status_before_removal IS NOT NULL AND NOT r.manually_removed
                  AND NOT EXISTS (SELECT 1 FROM removed_users u WHERE u.id = r.creator_id)
                  AND NOT EXISTS (
                     SELECT 1 FROM recipes_ingredients ri JOIN removed_ingredients i ON i.id = ri.ingredient_id
                     WHERE ri.recipe_id = r.id
                  )
                RETURNING id
            ) SELECT id FROM restored
            """)
    List<Long> restoreEligible(@Param("ids") List<Long> recipeIds);
}
