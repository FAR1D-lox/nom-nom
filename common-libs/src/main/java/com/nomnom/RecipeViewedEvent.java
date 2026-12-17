package com.nomnom;

import java.time.Instant;

public record RecipeViewedEvent(Long recipeId, Long userId, Long eventId, Instant viewedAt, String title) {

    public RecipeViewedEvent(Long recipeId, Long userId, Long eventId, Instant viewedAt) {
        this(recipeId, userId, eventId, viewedAt, null);
    }

    public RecipeViewedEvent withEventId(Long id) {
        return new RecipeViewedEvent(recipeId, userId, id, viewedAt, title);
    }
}
