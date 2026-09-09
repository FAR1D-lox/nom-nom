package com.nomnom.recipe_service;

import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RecipeIngredientRepository extends JpaRepository<RecipeIngredientEntity, RecipeIngredientId> {

    @NativeQuery(value = """
            SELECT r\s
            FROM recipes_ingredients AS r\s
            WHERE r.id.recipe_id = :recipe_id
            """)
    List<RecipeIngredientEntity> findAllByRecipeId(@Param("recipe_id") Long recipeId);

    @NativeQuery(value = """
            DELETE FROM recipes_ingredients r\s
            WHERE r.id.recipe_id = :recipe_id
            """)
    void deleteAllByRecipeId(@Param("recipe_id") Long recipeId);
}
