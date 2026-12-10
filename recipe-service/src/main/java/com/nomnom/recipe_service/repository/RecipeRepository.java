package com.nomnom.recipe_service.repository;

import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.enums.RecipeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RecipeRepository extends JpaRepository<RecipeEntity, Long> {
    Optional<RecipeEntity> findByIdAndStatusNot(Long recipeId, RecipeStatus status);

    @Query("SELECT r.id FROM RecipeEntity r WHERE r.creatorId = :userId ORDER BY r.id")
    List<Long> findIdsByCreatorId(@Param("userId") Long userId);

    @Modifying
    @NativeQuery("""
        UPDATE recipes r
        SET comments_count = comments_count + 1
        WHERE r.id = :recipeId AND r.will_removed_at IS NULL""")
    void addToCommentsCount(@Param("recipeId") Long recipeId);

    @Modifying
    @NativeQuery("""
        UPDATE recipes r
        SET comments_count = comments_count - :count
        WHERE r.id = :recipeId AND r.will_removed_at IS NULL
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
                UPDATE recipes SET will_removed_at = :deadline, status = :removedStatus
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
}
