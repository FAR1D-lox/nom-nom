package com.nomnom.comment_service.repository;

import com.nomnom.comment_service.entity.CommentEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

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

    // рекурсивная выборка комментариев и его потомков с
    // последующим подсчетом и удалением
    @Modifying
    @NativeQuery("""
    WITH RECURSIVE comment_tree AS (
        SELECT id
        FROM comments
        WHERE id = :commentId

        UNION ALL

        SELECT c.id
        FROM comments c
        JOIN comment_tree ct ON c.parent_id = ct.id
    ),
    deleted AS (
        DELETE FROM comments
        WHERE id IN (SELECT id FROM comment_tree)
        RETURNING id
    )
    SELECT COUNT(*) FROM deleted
""")
    Long deleteCommentTree(@Param("commentId") Long commentId);
}
