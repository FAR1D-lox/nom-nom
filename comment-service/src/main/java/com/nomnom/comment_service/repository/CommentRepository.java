package com.nomnom.comment_service.repository;

import com.nomnom.NotificationCounterChange;

import com.nomnom.comment_service.entity.CommentEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<CommentEntity, Long> {

    List<CommentEntity> findByRecipeIdAndParentIdIsNullOrderByIdDesc(
            Long recipeId,
            Pageable pageable
    );

    List<CommentEntity> findByRecipeIdAndParentIdIsNullAndIdLessThanOrderByIdDesc(
            Long recipeId,
            Long lastId,
            Pageable pageable
    );

    List<CommentEntity> findByRecipeIdAndParentIdOrderByIdDesc(
            Long recipeId,
            Long parentId,
            Pageable pageable
    );

    List<CommentEntity> findByRecipeIdAndParentIdAndIdLessThanOrderByIdDesc(
            Long recipeId,
            Long parentId,
            Long lastId,
            Pageable pageable
    );

    Optional<CommentEntity> findByIdAndRecipeId(Long id, Long recipeId);

    boolean existsByIdAndRecipeId(Long id, Long recipeId);

    @Modifying(flushAutomatically = true)
    @NativeQuery("""
    WITH RECURSIVE ancestors AS (
        SELECT id, parent_id
        FROM comments
        WHERE id = :parentId AND recipe_id = :recipeId

        UNION ALL

        SELECT c.id, c.parent_id
        FROM comments c
        JOIN ancestors a ON c.id = a.parent_id
        WHERE c.recipe_id = :recipeId
    )
    UPDATE comments c
    SET comments_count = c.comments_count + 1
    FROM ancestors a
    WHERE c.id = a.id
    """)
    void incrementAncestorsCommentsCount(
            @Param("parentId") Long parentId,
            @Param("recipeId") Long recipeId
    );

    @Query("SELECT DISTINCT c.recipeId FROM CommentEntity c WHERE c.authorId = :authorId ORDER BY c.recipeId")
    List<Long> findRecipeIdsByAuthorId(@Param("authorId") Long authorId);

    @Modifying
    @NativeQuery("""
            DELETE FROM comments WHERE will_removed_at <= CURRENT_TIMESTAMP
            """)
    void purgeExpired();

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('recipe:' || CAST(:recipeId AS text), 0))
            """)
    Integer lockRecipe(@Param("recipeId") Long recipeId);

    @NativeQuery("""
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended('user:' || CAST(:userId AS text), 0))
            """)
    Integer lockUser(@Param("userId") Long userId);

    @NativeQuery("""
            WITH marked AS (
                UPDATE comments SET will_removed_at = :deadline, recoverable_removal = true
                WHERE recipe_id = :recipeId AND will_removed_at IS NULL
                RETURNING id
            ) SELECT id FROM marked
            """)
    List<Long> markRemovedByRecipe(@Param("recipeId") Long recipeId, @Param("deadline") Instant deadline);

    @NativeQuery("""
            WITH RECURSIVE tree AS (
                SELECT id FROM comments
                WHERE recipe_id = :recipeId AND will_removed_at IS NULL
                  AND ((NOT :byAuthor AND id = :targetId) OR (:byAuthor AND author_id = :targetId))
                UNION
                SELECT c.id FROM comments c JOIN tree t ON c.parent_id = t.id
                WHERE c.recipe_id = :recipeId AND c.will_removed_at IS NULL
            ), removed AS (
                UPDATE comments SET will_removed_at = :deadline, recoverable_removal = true
                WHERE id IN (SELECT id FROM tree) AND will_removed_at IS NULL
                RETURNING id, parent_id
            ), ancestors AS (
                SELECT id AS removed_id, parent_id AS ancestor_id FROM removed
                UNION
                SELECT a.removed_id, c.parent_id
                FROM ancestors a JOIN comments c ON c.id = a.ancestor_id
                WHERE c.recipe_id = :recipeId AND c.parent_id IS NOT NULL
            ), updated AS (
                UPDATE comments c
                SET comments_count = GREATEST(c.comments_count - counts.removed_count, 0)
                FROM (
                    SELECT ancestor_id, COUNT(*) AS removed_count
                    FROM ancestors GROUP BY ancestor_id
                ) counts
                WHERE c.id = counts.ancestor_id AND c.will_removed_at IS NULL
                  AND c.id NOT IN (SELECT id FROM removed)
            )
            SELECT id FROM removed
            """)
    List<Long> markTreesRemoved(@Param("recipeId") Long recipeId, @Param("targetId") Long targetId,
                                @Param("byAuthor") boolean byAuthor, @Param("deadline") Instant deadline);

    @Modifying
    @NativeQuery("""
            INSERT INTO processed_reaction_events (id) VALUES (:eventId)
            ON CONFLICT (id) DO NOTHING
            """)
    int recordReactionEvent(@Param("eventId") Long eventId);

    @NativeQuery("""
            WITH updated AS (
                UPDATE comments
                SET likes_count = likes_count + :likesChange,
                    dislikes_count = dislikes_count + :dislikesChange
                WHERE id = :targetId
                RETURNING author_id, likes_count
            )
            SELECT author_id AS "userId", likes_count - :likesChange AS "previousCount",
                   likes_count AS "currentCount" FROM updated
            """)
    Optional<NotificationCounterChange> updateReactionCounts(
            @Param("targetId") Long targetId,
            @Param("likesChange") int likesChange,
            @Param("dislikesChange") int dislikesChange);

    @Modifying
    @NativeQuery("""
            WITH RECURSIVE branch AS (
                SELECT id FROM comments WHERE id = :id
                UNION
                SELECT c.id FROM comments c JOIN branch b ON c.parent_id = b.id
            )
            UPDATE comments SET manually_removed = true WHERE id IN (SELECT id FROM branch)
            """)
    void markManuallyRemoved(@Param("id") Long commentId);

    @NativeQuery("SELECT DISTINCT recipe_id FROM comments WHERE author_id = :id ORDER BY recipe_id")
    List<Long> findAllRecipeIdsByAuthor(@Param("id") Long userId);

    @NativeQuery("""
            WITH RECURSIVE eligible AS (
                SELECT c.id FROM comments c
                WHERE c.recipe_id = :id AND c.parent_id IS NULL AND NOT c.manually_removed
                  AND (c.will_removed_at IS NULL OR (c.recoverable_removal AND c.will_removed_at > CURRENT_TIMESTAMP))
                  AND NOT EXISTS (SELECT 1 FROM removed_users u WHERE u.id = c.author_id)
                UNION
                SELECT c.id FROM comments c JOIN eligible p ON c.parent_id = p.id
                WHERE c.recipe_id = :id AND NOT c.manually_removed
                  AND (c.will_removed_at IS NULL OR (c.recoverable_removal AND c.will_removed_at > CURRENT_TIMESTAMP))
                  AND NOT EXISTS (SELECT 1 FROM removed_users u WHERE u.id = c.author_id)
            ), restored AS (
                UPDATE comments SET will_removed_at = NULL, recoverable_removal = false
                WHERE id IN (SELECT id FROM eligible) AND will_removed_at > CURRENT_TIMESTAMP
                RETURNING id
            ) SELECT id FROM restored
            """)
    List<Long> restoreEligible(@Param("id") Long recipeId);

    @Modifying
    @NativeQuery("""
            WITH RECURSIVE ancestors AS (
                SELECT id, parent_id AS ancestor_id FROM comments
                WHERE recipe_id = :id AND will_removed_at IS NULL AND parent_id IS NOT NULL
                UNION
                SELECT a.id, c.parent_id FROM ancestors a JOIN comments c ON c.id = a.ancestor_id
                WHERE c.recipe_id = :id AND c.will_removed_at IS NULL AND c.parent_id IS NOT NULL
            )
            UPDATE comments c
            SET comments_count = (SELECT COUNT(*) FROM ancestors a WHERE a.ancestor_id = c.id)
            WHERE c.recipe_id = :id AND c.will_removed_at IS NULL
            """)
    void recountDescendants(@Param("id") Long recipeId);
}
