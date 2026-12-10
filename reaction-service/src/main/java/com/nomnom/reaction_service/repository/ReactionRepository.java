package com.nomnom.reaction_service.repository;

import com.nomnom.reaction_service.entity.ReactionEntity;
import com.nomnom.reaction_service.entity.ReactionId;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.enums.ReactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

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

    @Modifying
    @NativeQuery("""
            DELETE FROM reactions WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('recipe:' || CAST(:recipeId AS text), 0))
            """)
    Integer lockRecipe(@Param("recipeId") Long recipeId);

    @Modifying
    @NativeQuery("""
            UPDATE reactions SET will_removed_at = :deadline
            WHERE will_removed_at IS NULL AND (
                (type = :recipeReactionType AND reacted_id = :id) OR
                (type = :commentReactionType AND reacted_id IN (
                    SELECT comment_id FROM existing_comments WHERE recipe_id = :id
                ))
            )
            """)
    Long markRemovedByRecipe(
            @Param("id") Long recipeId,
            @Param("deadline") Instant deadline,
            @Param("recipeReactionType") String recipeReactionType,
            @Param("commentReactionType") String commentReactionType);

    @Modifying
    @NativeQuery("""
            UPDATE reactions SET will_removed_at = :deadline
            WHERE reacted_id = :id AND type = :commentReactionType AND will_removed_at IS NULL
            """)
    Long markRemovedByComment(
            @Param("id") Long commentId,
            @Param("deadline") Instant deadline,
            @Param("commentReactionType") String commentReactionType);

    @Modifying
    @NativeQuery("""
            UPDATE reactions SET will_removed_at = :deadline
            WHERE user_id = :id AND will_removed_at IS NULL
            """)
    void markRemovedByUser(@Param("id") Long userId, @Param("deadline") Instant deadline);
}
