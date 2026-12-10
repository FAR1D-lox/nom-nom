package com.nomnom.authorization_service.kafka;

import com.nomnom.authorization_service.service.LifecycleEventService;
import com.nomnom.UserRemovedEvent;
import com.nomnom.authorization_service.service.AuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class AuthorizationKafkaListener {

    private final LifecycleEventService lifecycle;
    private final AuthorizationService service;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.user-removed}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRemoved(String payload) {
        UserRemovedEvent event = objectMapper.readValue(payload, UserRemovedEvent.class);
        lifecycle.apply(LifecycleEventService.USER, event.userId(), event.deletionId(), false,
                () -> service.removeUser(event.userId(), event.deletionId()));
    }
}
