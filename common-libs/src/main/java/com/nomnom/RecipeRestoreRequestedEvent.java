package com.nomnom;

import java.time.Instant;

public record RecipeRestoreRequestedEvent(Long recipeId, Long ownerId, Instant requestedAt) {
}
