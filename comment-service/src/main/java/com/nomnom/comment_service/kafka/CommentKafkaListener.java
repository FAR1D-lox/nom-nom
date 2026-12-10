package com.nomnom.comment_service.kafka;

import com.nomnom.RecipeEvent;
import com.nomnom.UserRemovedEvent;
import com.nomnom.comment_service.service.CommentService;
import com.nomnom.comment_service.service.ExistingRecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommentKafkaListener {

    private final ExistingRecipeService existingRecipeService;
    private final CommentService commentService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-added}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeAdded(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id added recipe = {}", event.recipeId());
        existingRecipeService.addRecipe(event.recipeId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeRemoved(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id removed recipe = {}", event.recipeId());
        existingRecipeService.removeRecipeAndAllComments(event.recipeId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-banned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeBanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id banned recipe = {}", event.recipeId());
        existingRecipeService.banRecipe(event.recipeId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-unbanned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeUnbanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id unbanned recipe = {}", event.recipeId());
        existingRecipeService.unbanRecipe(event.recipeId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.user-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        commentService.removeCommentsByUser(event.userId());
    }
}
