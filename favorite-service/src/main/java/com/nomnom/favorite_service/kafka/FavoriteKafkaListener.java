package com.nomnom.favorite_service.kafka;

import com.nomnom.RecipeEvent;
import com.nomnom.UserRemovedEvent;
import com.nomnom.UserRestoredEvent;
import com.nomnom.favorite_service.service.FavoriteLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class FavoriteKafkaListener {

    private final FavoriteLifecycleService lifecycle;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${app.kafka.topics.recipe-removed}")
    public void recipeRemoved(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.applyRecipeEvent(event.recipeId(), event.eventId(), false, event.occurredAt());
    }

    @KafkaListener(topics = "${app.kafka.topics.recipe-restored}")
    public void recipeRestored(String payload) {
        RecipeEvent event = objectMapper.readValue(payload, RecipeEvent.class);
        lifecycle.applyRecipeEvent(event.recipeId(), event.eventId(), true, event.occurredAt());
    }

    @KafkaListener(topics = "${app.kafka.topics.user-removed}")
    public void userRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        lifecycle.applyUserEvent(event.userId(), event.deletionId(), false, event.occurredAt());
    }

    @KafkaListener(topics = "${app.kafka.topics.user-restored}")
    public void userRestored(String payload) {
        UserRestoredEvent event = objectMapper.readValue(payload, UserRestoredEvent.class);
        lifecycle.applyUserEvent(event.userId(), event.deletionId(), true, null);
    }
}
