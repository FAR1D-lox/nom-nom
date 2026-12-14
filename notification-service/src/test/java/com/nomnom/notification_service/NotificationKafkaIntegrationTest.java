package com.nomnom.notification_service;

import com.nomnom.NotificationEvent;
import com.nomnom.notification_service.enums.NotificationType;
import com.nomnom.notification_service.mapper.ResponseNotificationDto;
import com.nomnom.notification_service.service.NotificationService;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "spring.kafka.listener.auto-startup=true",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.consumer.properties.allow.auto.create.topics=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.jakarta.persistence.create-database-schemas=true"
})
@EnabledIfEnvironmentVariable(named = "NOTIFICATION_TEST_KAFKA_BOOTSTRAP", matches = ".+")
@EnabledIfEnvironmentVariable(named = "NOTIFICATION_TEST_DATABASE_URL", matches = ".+")
class NotificationKafkaIntegrationTest {

    private static final String RUN_ID = UUID.randomUUID().toString().replace("-", "");
    private static final String SCHEMA = "notification_kafka_" + RUN_ID;
    private static final String BOOTSTRAP = System.getenv("NOTIFICATION_TEST_KAFKA_BOOTSTRAP");
    private static final String SUBSCRIBED = "test-user-subscribed-" + RUN_ID;
    private static final String ANSWERED = "test-comment-answered-" + RUN_ID;
    private static final String RECIPE_LIKED = "test-recipe-liked-" + RUN_ID;
    private static final String COMMENT_LIKED = "test-comment-liked-" + RUN_ID;

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationService service;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String database = System.getenv("NOTIFICATION_TEST_DATABASE_URL");
        registry.add("spring.datasource.url",
                () -> database + (database.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
        registry.add("spring.kafka.bootstrap-servers", () -> BOOTSTRAP);
        registry.add("app.kafka.topics.user-subscribed", () -> SUBSCRIBED);
        registry.add("app.kafka.topics.comment-answered", () -> ANSWERED);
        registry.add("app.kafka.topics.recipe-liked", () -> RECIPE_LIKED);
        registry.add("app.kafka.topics.comment-liked", () -> COMMENT_LIKED);
    }

    @Test
    void consumesAllFourTopicsAndIgnoresARedeliveredRecord() throws Exception {
        List<String> topics = List.of(SUBSCRIBED, ANSWERED, RECIPE_LIKED, COMMENT_LIKED);
        try (Admin admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP))) {
            admin.createTopics(topics.stream().map(topic -> new NewTopic(topic, 1, (short) 1)).toList())
                    .all().get(15, TimeUnit.SECONDS);
            try {
                for (String topic : topics) {
                    send(topic, 67L);
                }
                send(COMMENT_LIKED, 67L);
                send(COMMENT_LIKED, 68L);

                await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> {
                    List<NotificationType> actual = service.getNotifications(3L, null, 40).stream()
                            .map(ResponseNotificationDto::type).sorted().toList();
                    List<NotificationType> expected = List.of(NotificationType.FOLLOW,
                            NotificationType.COMMENT_ANSWER, NotificationType.RECIPE_LIKE,
                            NotificationType.COMMENT_LIKE, NotificationType.COMMENT_LIKE).stream().sorted().toList();
                    assertEquals(expected, actual);
                });
            } finally {
                admin.deleteTopics(topics).all().get(15, TimeUnit.SECONDS);
            }
        }
    }

    private void send(String topic, long id) throws Exception {
        String payload = objectMapper.writeValueAsString(new NotificationEvent(3L, 12L, "Update", id));
        kafka.send(topic, "3", payload).get(10, TimeUnit.SECONDS);
    }
}
