package com.nomnom.comment_service.repository;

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
                UPDATE comments SET will_removed_at = :deadline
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
                UPDATE comments SET will_removed_at = :deadline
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
}
