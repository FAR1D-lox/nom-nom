package com.nomnom.recipe_service.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.nomnom.IngredientDeletedEvent;
import com.nomnom.recipe_service.service.RecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecipeKafkaListener {

    private final RecipeService recipeService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
        topics = "${app.kafka.topics.ingredient-deleted}",
        groupId = "${spring.kafka.consumer.group-id}"
    )
    public void handleIngredientDeleted(String payload) throws JsonProcessingException {
        IngredientDeletedEvent event = objectMapper.readValue(
                payload,
                IngredientDeletedEvent.class
        );
        log.info(
                "Received IngredientDeletedEvent for ingredientId = {}",
                event.ingredientId()
        );

        recipeService.removeRecipesWithIngredient(
                event.ingredientId()
        );
    }
}
