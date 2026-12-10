package com.nomnom;

public record CommentAddedEvent(Long recipeId, Long commentId, Long eventId) {
}
