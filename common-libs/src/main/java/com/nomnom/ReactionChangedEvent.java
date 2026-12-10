package com.nomnom;

public record ReactionChangedEvent(
        Long targetId,
        Long userId,
        ReactionType previousReaction,
        ReactionType reaction,
        Long eventId
) {
}
