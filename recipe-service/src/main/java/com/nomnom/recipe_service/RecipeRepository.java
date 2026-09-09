package com.nomnom.recipe_service;

import com.nomnom.recipe_service.entity.RecipeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;


public interface RecipeRepository extends JpaRepository<RecipeEntity, Long> {
    Optional<RecipeEntity> findByIdAndStatusNotRemoved(Long recipeId);
}
