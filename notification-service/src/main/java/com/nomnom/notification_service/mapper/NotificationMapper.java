package com.nomnom.notification_service.mapper;

import com.nomnom.notification_service.entity.NotificationEntity;
import com.nomnom.notification_service.enums.NotificationType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "read", ignore = true)
    @Mapping(target = "notifiedAt", ignore = true)
    NotificationEntity fromAddDtoToEntity(RequestAddNotificationDto addDto, NotificationType type);

    @Mapping(target = "isRead", source = "read")
    ResponseNotificationDto toResponseDto(NotificationEntity entity);

}
