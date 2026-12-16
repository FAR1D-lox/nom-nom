package com.nomnom.recommendation_service.kafka;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.RecipeEvent;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.recommendation_service.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class RecommendationKafkaListener {

    private final RecommendationService recommendationService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-viewed:recipe-viewed-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeViewed(String payload) {
        RecipeViewedEvent event = objectMapper.readValue(payload, RecipeViewedEvent.class);
        recommendationService.addRecipeView(event);
    }

    @KafkaListener(
            topics = {
                    "${app.kafka.topics.recipe-reaction-added:recipe-reaction-added-topic}",
                    "${app.kafka.topics.recipe-reaction-removed:recipe-reaction-removed-topic}"
            },
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeReactionChanged(String payload) {
        ReactionChangedEvent event = objectMapper.readValue(payload, ReactionChangedEvent.class);
        recommendationService.updateRecipeReaction(event);
    }

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-search-changed:recipe-search-changed-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeChanged(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        recommendationService.updateRecipeCatalog(event);
    }
}
