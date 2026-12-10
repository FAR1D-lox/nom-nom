package com.nomnom.reaction_service;

import jakarta.persistence.EntityManager;
import com.nomnom.ReactionChangedEvent;
import com.nomnom.ReactionType;
import com.nomnom.reaction_service.entity.OutboxEvent;
import com.nomnom.reaction_service.entity.ReactionEntity;
import com.nomnom.reaction_service.enums.ReactedType;
import com.nomnom.reaction_service.kafka.OutboxPublisher;
import com.nomnom.reaction_service.mapper.ReactionMapperImpl;
import com.nomnom.reaction_service.mapper.RequestReactionDto;
import com.nomnom.reaction_service.repository.OutboxEventRepository;
import com.nomnom.reaction_service.repository.ReactionRepository;
import com.nomnom.reaction_service.service.ReactionService;
import com.nomnom.reaction_service.service.impl.ReactionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.jakarta.persistence.create-database-schemas=true",
        "app.kafka.topics.recipe-reaction-added=recipe-reaction-added-topic",
        "app.kafka.topics.recipe-reaction-removed=recipe-reaction-removed-topic",
        "app.kafka.topics.comment-reaction-added=comment-reaction-added-topic",
        "app.kafka.topics.comment-reaction-removed=comment-reaction-removed-topic"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = ReactionOutboxIntegrationTest.Config.class)
@ActiveProfiles("reaction-outbox-integration")
@EnabledIfEnvironmentVariable(named = "REACTION_TEST_DATABASE_URL", matches = ".+")
class ReactionOutboxIntegrationTest {

    private static final long USER_ID = 4L;
    private static final long RECIPE_ID = 9L;
    private static final long COMMENT_ID = 12L;
    private static final String SCHEMA = "reaction_test_" + ProcessHandle.current().pid()
            + "_" + Long.toUnsignedString(System.nanoTime());

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        String url = System.getenv("REACTION_TEST_DATABASE_URL");
        registry.add("spring.datasource.url",
                () -> url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("REACTION_TEST_DATABASE_USER", "postgres"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("REACTION_TEST_DATABASE_PASSWORD", "postgres"));
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> SCHEMA);
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("reaction-outbox-integration")
    @EntityScan(basePackageClasses = ReactionEntity.class)
    @EnableJpaRepositories(basePackageClasses = OutboxEventRepository.class)
    @Import({ReactionServiceImpl.class, ReactionMapperImpl.class, OutboxPublisher.class})
    static class Config {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @Autowired
    private ReactionService reactions;
    @Autowired
    private OutboxEventRepository outbox;
    @Autowired
    private ReactionRepository reactionRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private OutboxPublisher publisher;

    @MockitoBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void addTargets() {
        reactions.addRecipeTarget(RECIPE_ID);
        reactions.addCommentTarget(COMMENT_ID, RECIPE_ID);
    }

    @ParameterizedTest
    @EnumSource(ReactedType.class)
    void publishesChangesOnlyWhenTheReactionActuallyChanges(ReactedType type) {
        boolean recipe = type == ReactedType.RECIPE;
        long targetId = recipe ? RECIPE_ID : COMMENT_ID;
        String added = recipe ? OutboxEvent.RECIPE_REACTION_ADDED : OutboxEvent.COMMENT_REACTION_ADDED;
        String removed = recipe ? OutboxEvent.RECIPE_REACTION_REMOVED : OutboxEvent.COMMENT_REACTION_REMOVED;
        String topicPrefix = recipe ? "recipe-reaction-" : "comment-reaction-";

        reactions.removeReaction(USER_ID, targetId, type);
        reactions.addReaction(USER_ID, targetId, type, new RequestReactionDto(ReactionType.LIKE));
        reactions.addReaction(USER_ID, targetId, type, new RequestReactionDto(ReactionType.LIKE));
        reactions.addReaction(USER_ID, targetId, type, new RequestReactionDto(ReactionType.DISLIKE));
        reactions.removeReaction(USER_ID, targetId, type);
        reactions.removeReaction(USER_ID, targetId, type);

        List<OutboxEvent> pending = outbox.findTop100ByPublishedAtIsNullOrderByIdAsc();
        assertEquals(List.of(added, added, removed), pending.stream().map(OutboxEvent::getEventType).toList());
        assertEquals(new ReactionChangedEvent(targetId, USER_ID, null, ReactionType.LIKE, null), payload(pending.get(0)));
        assertEquals(new ReactionChangedEvent(targetId, USER_ID, ReactionType.LIKE, ReactionType.DISLIKE, null), payload(pending.get(1)));
        assertEquals(new ReactionChangedEvent(targetId, USER_ID, ReactionType.DISLIKE, null, null), payload(pending.get(2)));
        assertNull(reactions.getUserReaction(USER_ID, targetId, type).reaction());
        assertEquals(0L, physicalReactionCount());

        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        publisher.publishedEvent();

        verify(kafkaTemplate).send(topicPrefix + "added-topic", Long.toString(targetId), publishedPayload(pending.get(0)));
        verify(kafkaTemplate).send(topicPrefix + "added-topic", Long.toString(targetId), publishedPayload(pending.get(1)));
        verify(kafkaTemplate).send(topicPrefix + "removed-topic", Long.toString(targetId), publishedPayload(pending.get(2)));
        assertTrue(outbox.findTop100ByPublishedAtIsNullOrderByIdAsc().isEmpty());
        assertNotNull(outbox.findById(pending.get(2).getId()).orElseThrow().getPublishedAt());
    }

    @Test
    void emitsRemovalEventsForBothTargetsWhenARecipeIsRemoved() {
        reactions.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(ReactionType.LIKE));
        reactions.addReaction(USER_ID, COMMENT_ID, ReactedType.COMMENT, new RequestReactionDto(ReactionType.DISLIKE));

        reactions.removeRecipeTarget(RECIPE_ID);
        reactions.removeRecipeTarget(RECIPE_ID);

        List<OutboxEvent> removals = outbox.findTop100ByPublishedAtIsNullOrderByIdAsc().stream()
                .filter(row -> row.getEventType().equals(OutboxEvent.RECIPE_REACTION_REMOVED)
                        || row.getEventType().equals(OutboxEvent.COMMENT_REACTION_REMOVED))
                .toList();
        assertEquals(2, removals.size());
        assertEquals(0L, reactionRepository.count());
        assertEquals(2L, physicalReactionCount());
        assertTrue(removals.stream().map(this::payload).toList().containsAll(List.of(
                new ReactionChangedEvent(RECIPE_ID, USER_ID, ReactionType.LIKE, null, null),
                new ReactionChangedEvent(COMMENT_ID, USER_ID, ReactionType.DISLIKE, null, null)
        )));
    }

    @Test
    void emitsOneEventForEachReactionRemovedByCommentAndUserCascades() {
        reactions.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(ReactionType.LIKE));
        reactions.addReaction(USER_ID, COMMENT_ID, ReactedType.COMMENT, new RequestReactionDto(ReactionType.DISLIKE));

        reactions.removeCommentTargets(RECIPE_ID, List.of(COMMENT_ID));
        reactions.removeReactionsByUser(USER_ID);
        reactions.removeReactionsByUser(USER_ID);

        List<OutboxEvent> pending = outbox.findTop100ByPublishedAtIsNullOrderByIdAsc();
        assertEquals(List.of(
                OutboxEvent.RECIPE_REACTION_ADDED, OutboxEvent.COMMENT_REACTION_ADDED,
                OutboxEvent.COMMENT_REACTION_REMOVED, OutboxEvent.RECIPE_REACTION_REMOVED
        ), pending.stream().map(OutboxEvent::getEventType).toList());
        assertEquals(new ReactionChangedEvent(COMMENT_ID, USER_ID, ReactionType.DISLIKE, null, null), payload(pending.get(2)));
        assertEquals(new ReactionChangedEvent(RECIPE_ID, USER_ID, ReactionType.LIKE, null, null), payload(pending.get(3)));
    }

    @Test
    void rollsBackReactionAndOutboxTogether() {
        reactions.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(ReactionType.LIKE));
        assertEquals(1, outbox.count());

        TestTransaction.flagForRollback();
        TestTransaction.end();

        assertEquals(0, outbox.count());
        assertEquals(0, reactionRepository.count());
    }

    private ReactionChangedEvent payload(OutboxEvent row) {
        return objectMapper.readValue(row.getPayload(), ReactionChangedEvent.class);
    }

    private long physicalReactionCount() {
        return ((Number) entityManager.createNativeQuery("SELECT COUNT(*) FROM reactions").getSingleResult()).longValue();
    }

    private String publishedPayload(OutboxEvent row) {
        ReactionChangedEvent change = payload(row);
        return objectMapper.writeValueAsString(new ReactionChangedEvent(
                change.targetId(), change.userId(), change.previousReaction(), change.reaction(), row.getId()));
    }

    @Test
    void restoresReactionsOnlyAfterTheLastCauseIsReleased() {
        reactions.addReaction(USER_ID, RECIPE_ID, ReactedType.RECIPE, new RequestReactionDto(ReactionType.LIKE));
        reactions.removeReactionsByUser(USER_ID);
        reactions.removeRecipeTarget(RECIPE_ID);

        reactions.restoreRecipeTarget(RECIPE_ID);
        assertEquals(0L, reactionRepository.count());
        assertEquals(1L, physicalReactionCount());

        reactions.restoreReactionsByUser(USER_ID);
        assertEquals(1L, reactionRepository.count());

        List<OutboxEvent> pending = outbox.findTop100ByPublishedAtIsNullOrderByIdAsc();
        assertEquals(List.of(OutboxEvent.RECIPE_REACTION_ADDED, OutboxEvent.RECIPE_REACTION_REMOVED,
                        OutboxEvent.RECIPE_REACTION_ADDED),
                pending.stream().map(OutboxEvent::getEventType).toList());
        assertEquals(ReactionType.LIKE, payload(pending.get(2)).reaction());
    }
}
