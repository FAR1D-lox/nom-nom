package com.nomnom.authorization_service.service;

import com.nomnom.authorization_service.repository.LifecycleCursorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LifecycleEventService {

    public static final String USER = "USER";

    private final LifecycleCursorRepository cursors;

    @Transactional
    public void apply(String scope, Long targetId, Long eventId, boolean restored, Runnable action) {
        if (eventId == null || cursors.advance(scope, targetId, eventId, restored) != 0) {
            action.run();
        }
    }
}
