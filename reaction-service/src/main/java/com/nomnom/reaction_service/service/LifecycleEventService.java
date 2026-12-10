package com.nomnom.reaction_service.service;

import com.nomnom.reaction_service.repository.LifecycleCursorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
public class LifecycleEventService {

    public static final String USER = "USER";
    public static final String RECIPE = "RECIPE";
    public static final String RECIPE_MODERATION = "RECIPE_MODERATION";
    public static final String COMMENT = "COMMENT";

    private final LifecycleCursorRepository cursors;

    @Transactional
    public void apply(String scope, Long targetId, Long eventId, boolean restored, Runnable action) {
        if (eventId == null || cursors.advance(scope, targetId, eventId, restored) != 0) {
            action.run();
        }
    }

    @Transactional
    public void applyBatch(String scope, List<Long> targetIds, Long eventId, Consumer<List<Long>> action) {
        List<Long> accepted = targetIds.stream().distinct().sorted()
                .filter(id -> eventId == null || cursors.advance(scope, id, eventId, false) != 0)
                .toList();
        if (!accepted.isEmpty()) {
            action.accept(accepted);
        }
    }
}
