package com.nomnom.comment_service.service;

import com.nomnom.comment_service.repository.LifecycleCursorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LifecycleEventService {

    public static final String USER = "USER";
    public static final String RECIPE = "RECIPE";
    public static final String RECIPE_MODERATION = "RECIPE_MODERATION";

    private final LifecycleCursorRepository cursors;

    @Transactional
    public void apply(String scope, Long targetId, Long eventId, boolean restored, Runnable action) {
        if (eventId == null || cursors.advance(scope, targetId, eventId, restored) != 0) {
            action.run();
        }
    }
}
