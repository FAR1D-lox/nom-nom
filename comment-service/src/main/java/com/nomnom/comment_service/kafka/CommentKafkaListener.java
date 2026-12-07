package com.nomnom.comment_service.kafka;

import com.nomnom.comment_service.service.ExistingRecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommentKafkaListener {

    private final ExistingRecipeService existingRecipeService;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-added}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeAdded(String payload) {
        Long recipeId = Long.parseLong(payload);
        log.info("Received id added recipe = {}", recipeId);
        existingRecipeService.addRecipe(recipeId);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeRemoved(String payload) {
        Long recipeId = Long.parseLong(payload);
        log.info("Received id removed recipe = {}", recipeId);
        existingRecipeService.removeRecipe(recipeId);
    }


}
