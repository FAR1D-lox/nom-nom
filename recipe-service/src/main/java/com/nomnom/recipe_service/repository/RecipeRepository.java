package com.nomnom.recipe_service.repository;

import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.enums.RecipeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Set;


public interface RecipeRepository extends JpaRepository<RecipeEntity, Long> {
    Optional<RecipeEntity> findByIdAndStatusNot(Long recipeId, RecipeStatus status);

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true)
    @Query("""
        UPDATE RecipeEntity r
        SET r.status = :status
        WHERE r.id IN :recipeIds""")
    int updateRecipesStatus(
            @Param("recipeIds") Set<Long> recipeIds,
            @Param("status") RecipeStatus status);
}
