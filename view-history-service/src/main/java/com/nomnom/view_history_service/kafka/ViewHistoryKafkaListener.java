package com.nomnom.view_history_service.kafka;

import com.nomnom.RecipeViewedEvent;
import com.nomnom.view_history_service.service.ViewHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class ViewHistoryKafkaListener {

    private final ViewHistoryService viewHistoryService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.recipe-viewed:recipe-viewed-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleRecipeViewed(String payload) {
        RecipeViewedEvent event = objectMapper.readValue(payload, RecipeViewedEvent.class);
        viewHistoryService.addView(event);
    }
}
