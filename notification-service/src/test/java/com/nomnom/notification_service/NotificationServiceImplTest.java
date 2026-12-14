package com.nomnom.notification_service;

import com.nomnom.notification_service.service.impl.NotificationServiceImpl;

import com.nomnom.SoftDeleteSettings;
import com.nomnom.notification_service.entity.NotificationEntity;
import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.exception.InvalidNotificationException;
import com.nomnom.notification_service.exception.InvalidNotificationPageException;
import com.nomnom.notification_service.mapper.NotificationMapperImpl;
import com.nomnom.notification_service.mapper.RequestAddNotificationDto;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import com.nomnom.notification_service.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static com.nomnom.notification_service.enums.NotificationType.RECIPE_LIKE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    private static final long USER_ID = 3L;
    private static final long TARGET_ID = 12L;
    private static final String MESSAGE = "Your recipe reached 10 likes";
    private static final Instant CREATED_AT = Instant.parse("2026-01-02T10:00:00Z");
    private static final RequestAddNotificationDto VALID_REQUEST =
            new RequestAddNotificationDto(USER_ID, TARGET_ID, MESSAGE);

    @Mock
    private NotificationRepository repository;

    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new NotificationServiceImpl(repository, new NotificationMapperImpl());
    }

    @Test
    void mapsTheFirstPageInRepositoryOrderIncludingReadState() {
        when(repository.findByUserIdAndNotifiedAtAfterOrderByIdDesc(eq(USER_ID), any(), eq(PageRequest.ofSize(100))))
                .thenReturn(List.of(
                        new NotificationEntity(8L, USER_ID, MESSAGE, true, RECIPE_LIKE, TARGET_ID, CREATED_AT),
                        new NotificationEntity(6L, USER_ID, MESSAGE, false, RECIPE_LIKE, TARGET_ID, CREATED_AT)));
        Instant earliestCutoff = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);

        assertEquals(List.of(
                new ResponseNotificationDto(8L, MESSAGE, true, RECIPE_LIKE, TARGET_ID, CREATED_AT),
                new ResponseNotificationDto(6L, MESSAGE, false, RECIPE_LIKE, TARGET_ID, CREATED_AT)),
                service.getNotifications(USER_ID, null, 100));

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(repository).findByUserIdAndNotifiedAtAfterOrderByIdDesc(
                eq(USER_ID), cutoff.capture(), eq(PageRequest.ofSize(100)));
        assertCurrentCutoff(earliestCutoff, cutoff.getValue());
    }

    @Test
    void forwardsTheCursorAndReturnsAnEmptyPageWhenExhausted() {
        Instant earliestCutoff = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);

        assertEquals(List.of(), service.getNotifications(USER_ID, 6L, 1));

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(repository).findByUserIdAndNotifiedAtAfterAndIdLessThanOrderByIdDesc(
                eq(USER_ID), cutoff.capture(), eq(6L), eq(PageRequest.ofSize(1)));
        assertCurrentCutoff(earliestCutoff, cutoff.getValue());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void rejectsPageSizesOutsideTheAllowedRange(int size) {
        assertThrows(InvalidNotificationPageException.class, () -> service.getNotifications(USER_ID, null, size));
        verifyNoInteractions(repository);
    }

    @Test
    void savesAnUnreadNotificationWithTheRequestedType() {
        service.addNotification(VALID_REQUEST, RECIPE_LIKE);

        ArgumentCaptor<NotificationEntity> captor = ArgumentCaptor.forClass(NotificationEntity.class);
        verify(repository).save(captor.capture());
        NotificationEntity notification = captor.getValue();
        assertEquals(USER_ID, notification.getUserId());
        assertEquals(TARGET_ID, notification.getNotifiedId());
        assertEquals(MESSAGE, notification.getMessage());
        assertEquals(RECIPE_LIKE, notification.getType());
        assertFalse(notification.isRead());
        assertNull(notification.getId());
        assertNull(notification.getNotifiedAt());
    }

    @ParameterizedTest
    @MethodSource("invalidNotifications")
    void rejectsIncompleteNotifications(RequestAddNotificationDto request, NotificationType type) {
        assertThrows(InvalidNotificationException.class, () -> service.addNotification(request, type));
        verifyNoInteractions(repository);
    }

    @Test
    void purgesNotificationsAtTheRetentionCutoff() {
        Instant earliestCutoff = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);

        service.purgeExpired();

        ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(repository).purgeExpired(cutoff.capture());
        assertCurrentCutoff(earliestCutoff, cutoff.getValue());
    }

    private static Stream<Arguments> invalidNotifications() {
        return Stream.of(
                Arguments.of(null, RECIPE_LIKE),
                Arguments.of(new RequestAddNotificationDto(null, TARGET_ID, MESSAGE), RECIPE_LIKE),
                Arguments.of(new RequestAddNotificationDto(USER_ID, null, MESSAGE), RECIPE_LIKE),
                Arguments.of(new RequestAddNotificationDto(USER_ID, TARGET_ID, null), RECIPE_LIKE),
                Arguments.of(new RequestAddNotificationDto(USER_ID, TARGET_ID, " \t"), RECIPE_LIKE),
                Arguments.of(VALID_REQUEST, null)
        );
    }

    private static void assertCurrentCutoff(Instant earliest, Instant actual) {
        Instant latest = Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);
        assertTrue(!actual.isBefore(earliest) && !actual.isAfter(latest));
    }
}
