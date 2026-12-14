package com.nomnom.favorite_service;

import com.nomnom.favorite_service.service.FavoriteLifecycleService;

import com.nomnom.SoftDeleteSettings;
import com.nomnom.favorite_service.repository.FavoriteRepository;
import com.nomnom.favorite_service.repository.LifecycleCursorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static com.nomnom.favorite_service.service.FavoriteLifecycleService.RECIPE;
import static com.nomnom.favorite_service.service.FavoriteLifecycleService.USER;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FavoriteLifecycleServiceTest {
    private static final long TARGET_ID = 7L;
    private static final long EVENT_ID = 11L;
    private static final Instant OCCURRED_AT = Instant.parse("2026-01-01T10:00:00Z");

    @Mock private LifecycleCursorRepository cursors;
    @Mock private FavoriteRepository favorites;
    @InjectMocks private FavoriteLifecycleService service;

    @Test
    void appliesANewUserEventWithItsOriginalTimestamp() {
        when(cursors.advance(USER, TARGET_ID, EVENT_ID, false)).thenReturn(1);

        service.applyUserEvent(TARGET_ID, EVENT_ID, false, OCCURRED_AT);

        var order = inOrder(cursors, favorites);
        order.verify(cursors).lockTarget(USER, TARGET_ID);
        order.verify(cursors).advance(USER, TARGET_ID, EVENT_ID, false);
        order.verify(favorites).applyUserEvent(eq(TARGET_ID), eq(false), eq(OCCURRED_AT), any(Instant.class));
    }

    @Test
    void ignoresAStaleUserEvent() {
        service.applyUserEvent(TARGET_ID, EVENT_ID, false, OCCURRED_AT);

        verify(cursors).advance(USER, TARGET_ID, EVENT_ID, false);
        verifyNoInteractions(favorites);
    }

    @Test
    void appliesANewRecipeEventAndUsesTheCurrentTimeForLegacyPayloads() {
        when(cursors.advance(RECIPE, TARGET_ID, EVENT_ID, true)).thenReturn(1);
        Instant before = Instant.now();

        service.applyRecipeEvent(TARGET_ID, EVENT_ID, true, null);

        verify(cursors).lockTarget(RECIPE, TARGET_ID);
        verify(favorites).applyRecipeEvent(eq(TARGET_ID), eq(true),
                argThat(time -> !time.isBefore(before)), any(Instant.class));
    }

    @Test
    void ignoresAStaleRecipeEvent() {
        service.applyRecipeEvent(TARGET_ID, EVENT_ID, true, OCCURRED_AT);

        verify(cursors).advance(RECIPE, TARGET_ID, EVENT_ID, true);
        verifyNoInteractions(favorites);
    }

    @Test
    void purgesFavoritesAtTheRetentionCutoff() {
        Instant earliestCutoff = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);

        service.purgeExpired();

        Instant latestCutoff = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);
        verify(favorites).purgeExpired(argThat(time -> !time.isBefore(earliestCutoff) && !time.isAfter(latestCutoff)));
    }
}
