package com.nomnom.notification_service.service.impl;

import com.nomnom.ExpiredDeletionCleanup;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.notification_service.entity.NotificationEntity;
import com.nomnom.notification_service.exception.InvalidNotificationException;
import com.nomnom.notification_service.exception.InvalidNotificationPageException;
import com.nomnom.notification_service.mapper.NotificationMapper;
import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.mapper.RequestAddNotificationDto;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import com.nomnom.notification_service.repository.NotificationRepository;
import com.nomnom.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService, ExpiredDeletionCleanup {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ResponseNotificationDto> getNotifications(Long userId, Long cursor, int size) {
        if (size < 1 || size > 100) {
            throw new InvalidNotificationPageException("Size must be between 1 and 100");
        }

        PageRequest limit = PageRequest.ofSize(size);
        Instant cutoff = cutoff();
        List<NotificationEntity> notifications = cursor == null
                ? notificationRepository.findByUserIdAndNotifiedAtAfterOrderByIdDesc(userId, cutoff, limit)
                : notificationRepository.findByUserIdAndNotifiedAtAfterAndIdLessThanOrderByIdDesc(
                        userId, cutoff, cursor, limit);
        return notifications.stream().map(notificationMapper::toResponseDto).toList();
    }

    @Override
    @Transactional
    public void addNotification(RequestAddNotificationDto addDto, NotificationType type) {
        if (addDto == null || addDto.userId() == null || addDto.notifiedId() == null
                || addDto.message() == null || addDto.message().isBlank() || type == null) {
            throw new InvalidNotificationException("User ID, target ID, message and type are required");
        }
        notificationRepository.save(notificationMapper.fromAddDtoToEntity(addDto, type));
    }

    @Override
    @Transactional
    @Scheduled(fixedDelayString = SoftDeleteSettings.CLEANUP_INTERVAL_PROPERTY)
    public void purgeExpired() {
        notificationRepository.purgeExpired(cutoff());
    }

    private Instant cutoff() {
        return Instant.now().minus(SoftDeleteSettings.RETENTION_PERIOD);
    }
}
