package com.nomnom.reaction_service.repository;

import com.nomnom.reaction_service.entity.ExistingComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

public interface ExistingCommentRepository extends JpaRepository<ExistingComment, Long> {

    @Modifying
    @NativeQuery("""
            INSERT INTO existing_comments (comment_id, removed) VALUES (:id, true)
            ON CONFLICT (comment_id) DO UPDATE SET removed = true
            """)
    void markRemoved(@Param("id") Long commentId);

    @Modifying
    @NativeQuery("""
            INSERT INTO existing_comments (comment_id, recipe_id, removed) VALUES (:id, :recipeId, false)
            ON CONFLICT (comment_id) DO UPDATE SET recipe_id = EXCLUDED.recipe_id
            """)
    void addTarget(@Param("id") Long commentId, @Param("recipeId") Long recipeId);
}
