package com.nomnom.comment_service.mapper;

import java.time.Instant;

public record ResponseCommentDto(
        Long parentId,
        Long recipeId,
        Long authorId,
        Long likesCount,
        Long dislikesCount,
        Long commentsCount,
        String message,
        Instant commentedAt,
        Instant updatedAt
) {
}
