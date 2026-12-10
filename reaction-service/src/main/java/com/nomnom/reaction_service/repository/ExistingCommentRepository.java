package com.nomnom.reaction_service.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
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

    @Query("SELECT c.recipeId FROM ExistingComment c WHERE c.id = :commentId")
    Optional<Long> findRecipeId(@Param("commentId") Long commentId);

    @Modifying
    @NativeQuery("UPDATE existing_comments SET removed = false WHERE comment_id = :id")
    void restore(@Param("id") Long id);
}
