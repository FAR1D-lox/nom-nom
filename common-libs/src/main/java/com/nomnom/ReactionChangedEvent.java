package com.nomnom;

public record ReactionChangedEvent(Long targetId, String reactionPayload) {
}
