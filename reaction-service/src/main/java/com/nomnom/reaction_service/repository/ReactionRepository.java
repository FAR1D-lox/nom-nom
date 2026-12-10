package com.nomnom.reaction_service.repository;

import com.nomnom.reaction_service.entity.ReactionEntity;
import com.nomnom.reaction_service.entity.ReactionId;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ReactionRepository extends JpaRepository<ReactionEntity, ReactionId> {

    @Query("""
        SELECT COUNT(1)
        FROM ReactionEntity r
        WHERE r.id.reactedId = :reactedId
        AND r.id.type = :type
        AND r.reaction = :reaction
""")
    Long getReactionsCount(
            @Param("reactedId") Long reactedId,
            @Param("type") ReactedType type,
            @Param("reaction") ReactionType reaction);

    @Query("""
            SELECT r.reaction
            FROM ReactionEntity r
            WHERE r.id.userId = :userId AND r.id.reactedId = :reactedId AND r.id.type = :type
            """)
    ReactionType getUserReaction(
            @Param("userId") Long userId,
            @Param("reactedId") Long reactedId,
            @Param("type") ReactedType type);

    @Modifying
    @NativeQuery("""
            INSERT INTO reactions (user_id, reacted_id, type, reaction, reacted_at)
            VALUES (:userId, :reactedId, :type, :reaction, CURRENT_TIMESTAMP)
            ON CONFLICT (user_id, reacted_id, type) DO UPDATE
                SET reaction = EXCLUDED.reaction,
                    reacted_at = EXCLUDED.reacted_at,
                    will_removed_at = NULL, recoverable_removal = false
                WHERE reactions.will_removed_at IS NOT NULL OR reactions.reaction <> EXCLUDED.reaction
            """)
    int upsertReaction(
            @Param("userId") Long userId,
            @Param("reactedId") Long reactedId,
            @Param("type") String type,
            @Param("reaction") String reaction);

    @Modifying
    @NativeQuery("""
            DELETE FROM reactions
            WHERE user_id = :userId AND reacted_id = :reactedId AND type = :type
              AND will_removed_at IS NULL
            """)
    int deleteActiveReaction(
            @Param("userId") Long userId,
            @Param("reactedId") Long reactedId,
            @Param("type") String type);

    @Modifying
    @NativeQuery("""
            DELETE FROM reactions WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('recipe:' || CAST(:recipeId AS text), 0))
            """)
    void lockRecipe(@Param("recipeId") Long recipeId);

    @NativeQuery("""
            WITH removed AS (
                UPDATE reactions SET will_removed_at = :deadline, recoverable_removal = true
                WHERE will_removed_at IS NULL AND (
                    (type = :recipeReactionType AND reacted_id = :id) OR
                    (type = :commentReactionType AND reacted_id IN (
                        SELECT comment_id FROM existing_comments WHERE recipe_id = :id
                    ))
                )
                RETURNING user_id, reacted_id, type, reaction
            )
            SELECT user_id AS "userId", reacted_id AS "targetId", type AS "targetType", reaction
            FROM removed
            """)
    List<RemovedReaction> markRemovedByRecipe(
            @Param("id") Long recipeId,
            @Param("deadline") Instant deadline,
            @Param("recipeReactionType") String recipeReactionType,
            @Param("commentReactionType") String commentReactionType);

    @NativeQuery("""
            WITH removed AS (
                UPDATE reactions SET will_removed_at = :deadline, recoverable_removal = true
                WHERE reacted_id = :id AND type = :commentReactionType AND will_removed_at IS NULL
                RETURNING user_id, reacted_id, type, reaction
            )
            SELECT user_id AS "userId", reacted_id AS "targetId", type AS "targetType", reaction
            FROM removed
            """)
    List<RemovedReaction> markRemovedByComment(
            @Param("id") Long commentId,
            @Param("deadline") Instant deadline,
            @Param("commentReactionType") String commentReactionType);

    @NativeQuery("""
            WITH removed AS (
                UPDATE reactions SET will_removed_at = :deadline, recoverable_removal = true
                WHERE user_id = :id AND will_removed_at IS NULL
                RETURNING user_id, reacted_id, type, reaction
            )
            SELECT user_id AS "userId", reacted_id AS "targetId", type AS "targetType", reaction
            FROM removed
            """)
    List<RemovedReaction> markRemovedByUser(@Param("id") Long userId, @Param("deadline") Instant deadline);

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('user:' || CAST(:userId AS text), 0))
            """)
    void lockUser(@Param("userId") Long userId);

    @NativeQuery("""
            SELECT DISTINCT CASE WHEN r.type = 'RECIPE' THEN r.reacted_id ELSE c.recipe_id END AS recipe_id
            FROM reactions r LEFT JOIN existing_comments c ON r.type = 'COMMENT' AND r.reacted_id = c.comment_id
            WHERE r.user_id = :userId AND r.will_removed_at IS NOT NULL
              AND (r.type = 'RECIPE' OR c.recipe_id IS NOT NULL)
            ORDER BY recipe_id
            """)
    List<Long> findRemovedRecipeIdsByUser(@Param("userId") Long userId);

    @NativeQuery("""
            WITH restored AS (
                UPDATE reactions r SET will_removed_at = NULL, recoverable_removal = false
                WHERE r.will_removed_at > CURRENT_TIMESTAMP AND r.recoverable_removal
                  AND NOT EXISTS (SELECT 1 FROM removed_users u WHERE u.id = r.user_id)
                  AND EXISTS (SELECT 1 FROM existing_recipes p WHERE p.recipe_id = :id AND NOT p.removed)
                  AND (
                    (r.type = 'RECIPE' AND r.reacted_id = :id) OR
                    (r.type = 'COMMENT' AND EXISTS (
                        SELECT 1 FROM existing_comments c
                        WHERE c.comment_id = r.reacted_id AND c.recipe_id = :id AND NOT c.removed
                    ))
                  )
                RETURNING user_id, reacted_id, type, reaction
            )
            SELECT user_id AS "userId", reacted_id AS "targetId", type AS "targetType", reaction FROM restored
            """)
    List<RemovedReaction> restoreEligibleByRecipe(@Param("id") Long recipeId);
}
