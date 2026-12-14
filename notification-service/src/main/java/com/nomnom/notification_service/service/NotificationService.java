package com.nomnom.notification_service.service;

import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.mapper.RequestAddNotificationDto;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;

import java.util.List;

public interface NotificationService {

    List<ResponseNotificationDto> getNotifications(Long userId, Long cursor, int size);

    void addNotification(RequestAddNotificationDto addDto, NotificationType type);

}
