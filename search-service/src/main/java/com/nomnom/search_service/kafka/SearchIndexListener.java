package com.nomnom.search_service.kafka;

import com.nomnom.RecipeEvent;
import com.nomnom.UserSearchChangedEvent;
import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.search_service.grpc.RecipeClient;
import com.nomnom.search_service.repository.SearchIndex;
import com.nomnom.search_service.repository.SearchIndex.RecipeDocument;
import com.nomnom.search_service.repository.SearchIndex.Requirement;
import com.nomnom.search_service.exception.InvalidIngredientQuantityException;
import com.nomnom.search_service.mapper.SearchRecipeMapper;
import com.nomnom.search_service.service.QuantityNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class SearchIndexListener {

    private final ObjectMapper objectMapper;
    private final RecipeClient recipeClient;
    private final SearchIndex index;
    private final SearchRecipeMapper mapper;
    private final QuantityNormalizer quantityNormalizer;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-search-changed:recipe-search-changed-topic}",
            groupId = "${spring.kafka.consumer.group-id:search-service}")
    public void recipeChanged(String payload) {
        long recipeId = objectMapper.readValue(payload, RecipeEvent.class).recipeId();
        List<RecipeCard> recipes = recipeClient.getRecipesForIndex(List.of(recipeId)).getRecipesList();
        if (recipes.isEmpty()) {
            index.removeRecipe(recipeId);
        } else {
            index.indexRecipe(toDocument(recipes.getFirst()));
        }
    }

    @KafkaListener(
            topics = "${app.kafka.topics.user-search-changed:user-search-changed-topic}",
            groupId = "${spring.kafka.consumer.group-id:search-service}")
    public void userChanged(String payload) {
        UserSearchChangedEvent event = objectMapper.readValue(payload, UserSearchChangedEvent.class);
        index.indexUser(event.userId(), event.username(), event.eventId(), event.banned());
    }

    private RecipeDocument toDocument(RecipeCard recipe) {
        List<Long> ingredientIds = recipe.getIngredientsList().stream()
                .map(ingredient -> ingredient.getIngredientId()).toList();
        List<Requirement> requirements = new ArrayList<>();
        try {
            for (var ingredient : recipe.getIngredientsList()) {
                var required = mapper.toIngredientDto(ingredient);
                long amount = quantityNormalizer.normalize(required.ingredientId(), required.quantity(), required.unitOfAccount());
                requirements.add(new Requirement(
                        QuantityNormalizer.getIngredientKey(required.ingredientId(), required.unitOfAccount()), amount));
            }
        } catch (InvalidIngredientQuantityException exception) {
            return new RecipeDocument(recipe.getRecipeId(), recipe.getTitle(), ingredientIds, false, List.of(), recipe.getBanned());
        }
        return new RecipeDocument(recipe.getRecipeId(), recipe.getTitle(), ingredientIds,
                !requirements.isEmpty(), requirements, recipe.getBanned());
    }
}
