package com.nomnom;

import java.time.Instant;

public record RecipeViewedEvent(Long recipeId, Long userId, Long eventId, Instant viewedAt) {
}
