package com.nomnom;

import java.util.List;

public record CommentRemovedEvent(Long recipeId, List<Long> commentIds, Long eventId) {
}
