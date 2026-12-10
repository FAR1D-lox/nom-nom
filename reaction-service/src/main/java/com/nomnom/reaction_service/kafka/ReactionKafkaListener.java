package com.nomnom.reaction_service.kafka;

import com.nomnom.reaction_service.service.LifecycleEventService;
import com.nomnom.UserRestoredEvent;
import com.nomnom.CommentAddedEvent;
import com.nomnom.CommentRemovedEvent;
import com.nomnom.RecipeEvent;
import com.nomnom.UserRemovedEvent;
import com.nomnom.reaction_service.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ReactionKafkaListener {

    private final LifecycleEventService lifecycle;
    private final ReactionService reactionService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-added}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeAdded(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        reactionService.addRecipeTarget(event.recipeId());
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeRemoved(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.apply(LifecycleEventService.RECIPE, event.recipeId(), event.eventId(), false,
                () -> reactionService.removeRecipeTarget(event.recipeId()));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-banned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeBanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.apply(LifecycleEventService.RECIPE_MODERATION, event.recipeId(), event.eventId(), false,
                () -> reactionService.setRecipeBanned(event.recipeId(), true));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-unbanned}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeUnbanned(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.apply(LifecycleEventService.RECIPE_MODERATION, event.recipeId(), event.eventId(), false,
                () -> reactionService.setRecipeBanned(event.recipeId(), false));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.comment-added}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleCommentAdded(String payload) {
        CommentAddedEvent event = objectMapper.readValue(payload, CommentAddedEvent.class);
        lifecycle.apply(LifecycleEventService.COMMENT, event.commentId(), event.eventId(), false,
                () -> reactionService.addCommentTarget(event.commentId(), event.recipeId()));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.comment-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleCommentRemoved(String payload) {
        CommentRemovedEvent event = objectMapper.readValue(payload, CommentRemovedEvent.class);
        lifecycle.applyBatch(LifecycleEventService.COMMENT, event.commentIds(), event.eventId(),
                commentIds -> reactionService.removeCommentTargets(event.recipeId(), commentIds));
    }

    @KafkaListener(
            topics = "${app.kafka.topics.user-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        lifecycle.apply(LifecycleEventService.USER, event.userId(), event.deletionId(), false,
                () -> reactionService.removeReactionsByUser(event.userId()));
    }

    @KafkaListener(topics = "${app.kafka.topics.user-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRestored(String payload) {
        UserRestoredEvent event = objectMapper.readValue(payload, UserRestoredEvent.class);
        lifecycle.apply(LifecycleEventService.USER, event.userId(), event.deletionId(), true,
                () -> reactionService.restoreReactionsByUser(event.userId()));
    }

    @KafkaListener(topics = "${app.kafka.topics.recipe-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeRestored(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.apply(LifecycleEventService.RECIPE, event.recipeId(), event.eventId(), true,
                () -> reactionService.restoreRecipeTarget(event.recipeId()));
    }

    @KafkaListener(topics = "${app.kafka.topics.comment-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleCommentRestored(String payload) {
        CommentAddedEvent event = objectMapper.readValue(payload, CommentAddedEvent.class);
        lifecycle.apply(LifecycleEventService.COMMENT, event.commentId(), event.eventId(), true,
                () -> reactionService.restoreCommentTarget(event.recipeId(), event.commentId()));
    }
}
