package com.nomnom.comment_service.kafka;

import com.nomnom.comment_service.service.LifecycleEventService;
import com.nomnom.UserRestoredEvent;
import com.nomnom.ReactionChangedEvent;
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

    private final LifecycleEventService lifecycle;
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
        lifecycle.apply(LifecycleEventService.RECIPE, event.recipeId(), event.eventId(), false,
                () -> existingRecipeService.removeRecipeAndAllComments(event.recipeId()));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-banned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeBanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id banned recipe = {}", event.recipeId());
        lifecycle.apply(LifecycleEventService.RECIPE_MODERATION, event.recipeId(), event.eventId(), false,
                () -> existingRecipeService.banRecipe(event.recipeId()));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-unbanned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeUnbanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        log.info("Received id unbanned recipe = {}", event.recipeId());
        lifecycle.apply(LifecycleEventService.RECIPE_MODERATION, event.recipeId(), event.eventId(), false,
                () -> existingRecipeService.unbanRecipe(event.recipeId()));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.user-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        lifecycle.apply(LifecycleEventService.USER, event.userId(), event.deletionId(), false,
                () -> commentService.removeCommentsByUser(event.userId()));
    }

    @KafkaListener(
            topics = {
                    "${app.kafka.topics.comment-reaction-added}",
                    "${app.kafka.topics.comment-reaction-removed}"
            },
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleReactionChanged(String payload) {
        ReactionChangedEvent event = objectMapper.readValue(payload, ReactionChangedEvent.class);
        commentService.updateCommentReactions(event);
    }

    @KafkaListener(topics = "${app.kafka.topics.user-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRestored(String payload) {
        UserRestoredEvent event = objectMapper.readValue(payload, UserRestoredEvent.class);
        lifecycle.apply(LifecycleEventService.USER, event.userId(), event.deletionId(), true,
                () -> commentService.restoreCommentsByUser(event.userId()));
    }

    @KafkaListener(topics = "${app.kafka.topics.recipe-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeRestored(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.apply(LifecycleEventService.RECIPE, event.recipeId(), event.eventId(), true,
                () -> existingRecipeService.restoreRecipe(event.recipeId()));
    }
}
