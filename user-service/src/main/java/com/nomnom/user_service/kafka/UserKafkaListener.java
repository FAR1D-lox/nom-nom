package com.nomnom.user_service.kafka;

import com.nomnom.UserModerationEvent;
import com.nomnom.UserRestoredEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.nomnom.UserRegisteredEvent;
import com.nomnom.user_service.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Slf4j
@RequiredArgsConstructor
public class UserKafkaListener {

    private final UserService service;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${app.kafka.topics.user-registered}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void handleUserRegistered(String payload) throws JsonProcessingException {

        UserRegisteredEvent event = objectMapper.readValue(payload, UserRegisteredEvent.class);

        log.info("Received UserRegisteredEvent for userId = {}", event.id());
        service.createUserProfile(event);
    }

    @KafkaListener(topics = "${app.kafka.topics.user-restored}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserRestored(String payload) {
        UserRestoredEvent event = objectMapper.readValue(payload, UserRestoredEvent.class);
        service.restoreProfile(event.userId(), event.deletionId());
    }

    @KafkaListener(topics = "${app.kafka.topics.user-moderation-changed}", groupId = "${spring.kafka.consumer.group-id}")
    public void handleUserModerationChanged(String payload) {
        service.applyModeration(objectMapper.readValue(payload, UserModerationEvent.class));
    }
}
