package com.nomnom.recipe_service.service;

import java.time.Instant;
import java.util.List;
import com.nomnom.ReactionChangedEvent;
import com.nomnom.recipe_service.mapper.RequestRecipeAddDto;
import com.nomnom.recipe_service.mapper.RequestRecipeEditDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeListDto;

public interface RecipeService {
    ResponseRecipeDto getRecipe(Long recipeId, Long userId, boolean isModerator);

    List<ResponseRecipeListDto> getRecipesByAuthor(Long authorId, Long userId, Long cursor, int size, boolean isModerator);

    ResponseRecipeDto editRecipe(Long userId, Long recipeId, RequestRecipeEditDto editDto, boolean isModerator);

    ResponseRecipeDto addRecipe(Long userId, RequestRecipeAddDto addDto);

    void removeRecipe(Long userId, Long recipeId);

    void banRecipe(Long recipeId);

    void unbanRecipe(Long recipeId);

    void removeRecipesWithIngredient(Long ingredientId);

    void addToCommentsCount(Long recipeId, Long eventId);

    void removeFromCommentsCount(Long recipeId, Long count, Long eventId);

    void removeRecipesByUser(Long userId);

    void updateRecipeReactions(ReactionChangedEvent event);

    void restoreRecipesByUser(Long userId);

    void restoreRecipe(Long recipeId, Long ownerId, Instant requestedAt);
}
