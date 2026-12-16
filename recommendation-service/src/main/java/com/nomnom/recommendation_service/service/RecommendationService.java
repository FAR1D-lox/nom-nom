package com.nomnom.recommendation_service.service;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.RecipeEvent;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.recommendation_service.mapper.ResponseRecipeListDto;

import java.util.List;

public interface RecommendationService {

    List<ResponseRecipeListDto> getRecommendations(
            Long userId,
            int page,
            int size);

    void addRecipeView(RecipeViewedEvent event);

    void updateRecipeReaction(ReactionChangedEvent event);

    void updateRecipeCatalog(RecipeEvent event);
}
