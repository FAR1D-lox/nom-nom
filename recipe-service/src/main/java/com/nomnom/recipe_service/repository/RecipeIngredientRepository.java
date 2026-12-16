package com.nomnom.recipe_service.repository;

import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RecipeIngredientRepository extends JpaRepository<RecipeIngredientEntity, RecipeIngredientId> {

    @NativeQuery(value = """
            SELECT *\s
            FROM recipes_ingredients\s
            WHERE recipe_id = :recipe_id
            """)
    List<RecipeIngredientEntity> findAllByRecipeId(@Param("recipe_id") Long recipeId);

    List<RecipeIngredientEntity> findAllByIdRecipeIdInOrderByIdRecipeIdAscIdIngredientIdAsc(List<Long> recipeIds);

    @Modifying
    @Query(value = """
            DELETE FROM RecipeIngredientEntity r\s
            WHERE r.id.recipeId = :recipe_id
            """)
    void deleteAllByRecipeId(@Param("recipe_id") Long recipeId);

    @Query("""
        SELECT ri.id.recipeId
        FROM RecipeIngredientEntity ri
        WHERE ri.id.ingredientId = :ingredientId
        ORDER BY ri.id.recipeId
""")
    List<Long> findRecipeIdsByIngredientId(
            @Param("ingredientId") Long ingredientId);
}
