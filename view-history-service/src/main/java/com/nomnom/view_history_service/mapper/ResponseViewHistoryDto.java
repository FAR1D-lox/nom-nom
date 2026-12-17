package com.nomnom.view_history_service.mapper;

import java.time.Instant;

public record ResponseViewHistoryDto(Long id, Long recipeId, Instant viewedAt, String title) {
}
