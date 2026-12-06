package com.nomnom.comment_service.repository;

import com.nomnom.comment_service.entity.CommentEntity;
import com.nomnom.comment_service.entity.ExistingRecipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ExistingRecipeRepository extends JpaRepository<ExistingRecipe, Long> {

    @Modifying
    @NativeQuery(value = """
            INSERT INTO existing_recipes (recipe_id)
            VALUES (:recipeId)
            ON CONFLICT (recipe_id) DO NOTHING
            """)
    void insertIfNotExists(@Param("recipeId") Long recipeId);
}
