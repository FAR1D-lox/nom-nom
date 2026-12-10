package com.nomnom.comment_service.repository;

import com.nomnom.comment_service.entity.ExistingRecipe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

public interface ExistingRecipeRepository extends JpaRepository<ExistingRecipe, Long> {

    @Modifying
    @NativeQuery(value = """
            INSERT INTO existing_recipes (recipe_id, banned, removed)
            VALUES (:recipeId, false, false)
            ON CONFLICT (recipe_id) DO NOTHING
            """)
    void insertIfNotExists(@Param("recipeId") Long recipeId);

    @Modifying
    @NativeQuery("""
            INSERT INTO existing_recipes (recipe_id, banned, removed)
            VALUES (:recipeId, false, true)
            ON CONFLICT (recipe_id) DO UPDATE SET removed = true
            """)
    void markRemoved(@Param("recipeId") Long recipeId);

    @Modifying
    @NativeQuery("""
            INSERT INTO existing_recipes (recipe_id, banned, removed) VALUES (:recipeId, :banned, false)
            ON CONFLICT (recipe_id) DO UPDATE SET banned = EXCLUDED.banned
            """)
    void setBanned(@Param("recipeId") Long recipeId, @Param("banned") boolean banned);

    @Modifying
    @NativeQuery("""
            INSERT INTO existing_recipes (recipe_id, banned, removed) VALUES (:id, false, false)
            ON CONFLICT (recipe_id) DO UPDATE SET removed = false
            """)
    void restore(@Param("id") Long recipeId);
}
