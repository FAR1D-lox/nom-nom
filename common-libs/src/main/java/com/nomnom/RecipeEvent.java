package com.nomnom;

import java.time.Instant;

public record RecipeEvent(Long recipeId, Long eventId, Instant occurredAt) {

    public RecipeEvent(Long recipeId, Long eventId) {
        this(recipeId, eventId, null);
    }
}
