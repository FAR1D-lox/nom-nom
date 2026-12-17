package com.nomnom.view_history_service;

import com.nomnom.RecipeViewedEvent;
import com.nomnom.view_history_service.kafka.ViewHistoryKafkaListener;
import com.nomnom.view_history_service.mapper.ResponseViewHistoryDto;
import com.nomnom.view_history_service.service.ViewHistoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@Transactional
class ViewHistoryIntegrationTest {

    @Autowired private ViewHistoryService service;
    @Autowired private ViewHistoryKafkaListener listener;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void showsLatestViewsByCursorAndDoesNotResurrectDeletedEntriesOnReplay() {
        Instant time = Instant.now().minus(10, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.SECONDS);
        publish(5L, 7L, 1L, time);
        publish(5L, 9L, 2L, time);
        publish(5L, 7L, 3L, time.plusSeconds(5));
        publish(6L, 11L, 4L, time);
        publish(5L, 7L, 1L, time);

        assertEquals(List.of(new ResponseViewHistoryDto(3L, 7L, time.plusSeconds(5), "Recipe 7")), service.getViews(5L, null, 1));
        assertEquals(List.of(new ResponseViewHistoryDto(2L, 9L, time, "Recipe 9")), service.getViews(5L, 3L, 40));

        service.removeView(5L, 7L);
        publish(5L, 7L, 3L, time.plusSeconds(5));
        publish(5L, 7L, 5L, time.plusSeconds(10));
        assertEquals(List.of(new ResponseViewHistoryDto(2L, 9L, time, "Recipe 9")), service.getViews(5L, null, 40));
        assertEquals(List.of(new ResponseViewHistoryDto(4L, 11L, time, "Recipe 11")), service.getViews(6L, null, 40));

        Instant reopenedAt = Instant.now().plusSeconds(2).truncatedTo(ChronoUnit.SECONDS);
        publish(5L, 7L, 6L, reopenedAt);
        assertEquals(List.of(new ResponseViewHistoryDto(6L, 7L, reopenedAt, "Recipe 7"),
                new ResponseViewHistoryDto(2L, 9L, time, "Recipe 9")), service.getViews(5L, null, 40));
    }

    private void publish(long userId, long recipeId, long eventId, Instant viewedAt) {
        listener.handleRecipeViewed(objectMapper.writeValueAsString(new RecipeViewedEvent(recipeId, userId, eventId, viewedAt, "Recipe " + recipeId)));
    }
}
