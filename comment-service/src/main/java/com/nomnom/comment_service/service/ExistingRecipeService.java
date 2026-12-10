package com.nomnom.comment_service.service;

public interface ExistingRecipeService {

    void addRecipe(Long recipeId);

    void removeRecipeAndAllComments(Long recipeId);

    void banRecipe(Long recipeId);

    void unbanRecipe(Long recipeId);

    void restoreRecipe(Long recipeId);
}
