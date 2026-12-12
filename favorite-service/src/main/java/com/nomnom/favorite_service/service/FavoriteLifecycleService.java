package com.nomnom.favorite_service.service;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.favorite_service.repository.FavoriteRepository;
import com.nomnom.favorite_service.repository.LifecycleCursorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FavoriteLifecycleService implements ExpiredDeletionCleanup {

    public static final String USER = "USER";
    public static final String RECIPE = "RECIPE";

    private final LifecycleCursorRepository cursors;
    private final FavoriteRepository favorites;

    @Transactional
    public void applyUserEvent(Long userId, Long eventId, boolean restored, Instant occurredAt) {
        cursors.lockTarget(USER, userId);
        if (cursors.advance(USER, userId, eventId, restored) != 0) {
            Instant now = Instant.now();
            favorites.applyUserEvent(userId, restored, Objects.requireNonNullElse(occurredAt, now),
                    now.minus(SoftDeleteSettings.RETENTION_PERIOD));
        }
    }

    @Transactional
    public void applyRecipeEvent(Long recipeId, Long eventId, boolean restored, Instant occurredAt) {
        cursors.lockTarget(RECIPE, recipeId);
        if (cursors.advance(RECIPE, recipeId, eventId, restored) != 0) {
            Instant now = Instant.now();
            favorites.applyRecipeEvent(recipeId, restored, Objects.requireNonNullElse(occurredAt, now),
                    now.minus(SoftDeleteSettings.RETENTION_PERIOD));
        }
    }

    @Override
    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    public void purgeExpired() {
        favorites.purgeExpired(Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD));
    }
}
