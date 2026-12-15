package com.socialnetwork.module.notification.internal.mapper;

import com.socialnetwork.module.notification.internal.dto.response.NotificationResponse;
import com.socialnetwork.module.notification.internal.entity.Notification;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

    NotificationResponse toResponse(Notification notification);
}