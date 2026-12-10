package com.nomnom.recipe_service.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.nomnom.CommentAddedEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.IngredientRemovedEvent;
import com.nomnom.UserRemovedEvent;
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
        topics = "${app.kafka.topics.ingredient-removed}",
        groupId = "${spring.kafka.consumer.group-id}"
    )
    public void handleIngredientRemoved(String payload) throws JsonProcessingException {
        IngredientRemovedEvent event = objectMapper.readValue(
                payload,
                IngredientRemovedEvent.class);
        log.info("Received IngredientRemovedEvent for ingredientId = {}",
                event.ingredientId());
        recipeService.removeRecipesWithIngredient(
                event.ingredientId()
        );
    }

    @KafkaListener(
            topics = "${app.kafka.topics.comment-added}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void handleCommentAdded(String payload) {
        CommentAddedEvent event = objectMapper.readValue(
                payload,
                CommentAddedEvent.class
        );
        log.info("Received CommentAddedEvent for recipeId = {}", event.recipeId());
        recipeService.addToCommentsCount(event.recipeId(), event.eventId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.comment-removed}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void handleCommentRemoved(String payload) {
        CommentRemovedEvent event = objectMapper.readValue(
                payload,
                CommentRemovedEvent.class
        );
        log.info("Received CommentRemovedEvent for recipeId = {}", event.recipeId());
        recipeService.removeFromCommentsCount(event.recipeId(), (long) event.commentIds().size(), event.eventId());
    }

    @KafkaListener(topics = "${app.kafka.topics.user-removed}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        recipeService.removeRecipesByUser(event.userId());
    }
}
