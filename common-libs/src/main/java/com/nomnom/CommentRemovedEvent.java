package com.nomnom;

public record CommentRemovedEvent(
        Long recipeId,
        Long removedCount
) {
}
