package com.nomnom.recipe_service;

import com.nomnom.UserRemovedEvent;
import com.nomnom.UserRestoredEvent;
import com.nomnom.recipe_service.repository.RemovedUserRepository;
import com.nomnom.recipe_service.service.RecipeService;
import java.time.temporal.ChronoUnit;
import com.nomnom.recipe_service.service.LifecycleEventService;
import com.nomnom.ReactionChangedEvent;
import com.nomnom.ReactionType;
import com.nomnom.recipe_service.entity.OutboxEvent;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.kafka.RecipeKafkaListener;
import com.nomnom.recipe_service.mapper.RecipeMapperImpl;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.service.impl.RecipeServiceImpl;
import com.nomnom.recipe_service.grpc.IngredientClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.nomnom.recipe_service.enums.RecipeStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.jakarta.persistence.create-database-schemas=true"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = RecipeReactionCounterIntegrationTest.Config.class)
@ActiveProfiles("reaction-counter-integration")
@EnabledIfEnvironmentVariable(named = "REACTION_TEST_DATABASE_URL", matches = ".+")
class RecipeReactionCounterIntegrationTest {

    private static final long USER_ID = 4L;
    private static final long OTHER_USER_ID = 5L;
    private static final String SCHEMA = "recipe_reactions_test_" + ProcessHandle.current().pid()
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
    @Profile("reaction-counter-integration")
    @EntityScan(basePackageClasses = RecipeEntity.class)
    @EnableJpaRepositories(basePackageClasses = RecipeRepository.class)
    @Import({LifecycleEventService.class, RecipeServiceImpl.class, RecipeMapperImpl.class, RecipeKafkaListener.class})
    static class Config {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @MockitoBean
    private IngredientClient ingredientClient;

    @Autowired
    private RecipeRepository targets;
    @Autowired
    private RemovedUserRepository removedUsers;
    @Autowired
    private RecipeService recipes;
    @Autowired
    private RecipeKafkaListener listener;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EntityManager entityManager;

    @Test
    void recordsAViewInTheOutboxOnlyForTheAuthenticatedReader() {
        Long recipeId = createTarget();
        recipes.getRecipe(recipeId);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Long.toString(OTHER_USER_ID), null, List.of()));
        try {
            SecurityContextHolder.setContext(context);
            recipes.getRecipe(recipeId);
        } finally {
            SecurityContextHolder.clearContext();
        }

        List<Long> viewers = entityManager.createQuery("""
                select event.viewerId from OutboxEvent event
                where event.aggregateId = :recipeId and event.eventType = :type
                """, Long.class).setParameter("recipeId", recipeId)
                .setParameter("type", OutboxEvent.RECIPE_VIEWED).getResultList();
        assertEquals(List.of(OTHER_USER_ID), viewers);
    }

    @Test
    void updatesCountersOnAddReplacementAndRemovalAndIgnoresRepeatedEvents() {
        Long targetId = createTarget();

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        apply(targetId, OTHER_USER_ID, 2L, null, ReactionType.LIKE);
        assertCounters(targetId, 2L, 0L);

        apply(targetId, USER_ID, 3L, ReactionType.LIKE, ReactionType.DISLIKE);
        assertCounters(targetId, 1L, 1L);

        apply(targetId, USER_ID, 4L, ReactionType.DISLIKE, null);
        apply(targetId, USER_ID, 3L, ReactionType.LIKE, ReactionType.DISLIKE);
        apply(targetId, USER_ID, 4L, ReactionType.DISLIKE, null);
        assertCounters(targetId, 1L, 0L);
    }

    @Test
    void enqueuesTheTenthLikeOnlyOnceAfterTheCountDropsAndRecovers() {
        Long targetId = createTarget();
        entityManager.createNativeQuery("UPDATE recipes SET likes_count = 9 WHERE id = :id")
                .setParameter("id", targetId).executeUpdate();
        entityManager.clear();

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        apply(targetId, USER_ID, 2L, ReactionType.LIKE, null);
        apply(targetId, USER_ID, 3L, null, ReactionType.LIKE);

        assertCounters(targetId, 10L, 0L);
        assertEquals(1L, ((Number) entityManager.createNativeQuery("""
                SELECT count(*) FROM outbox_events WHERE event_type = 'RECIPE_LIKED'
                AND milestone_key = :key
                """).setParameter("key", targetId + ":10").getSingleResult()).longValue());
    }

    @Test
    void appliesAllDistinctDeltasEvenWhenEventsArriveOutOfOrder() {
        Long targetId = createTarget();

        apply(targetId, USER_ID, 3L, ReactionType.DISLIKE, null);
        assertCounters(targetId, 0L, -1L);

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        apply(targetId, USER_ID, 2L, ReactionType.LIKE, ReactionType.DISLIKE);
        assertCounters(targetId, 0L, 0L);

        apply(targetId, USER_ID, 4L, null, ReactionType.LIKE);
        assertCounters(targetId, 1L, 0L);
    }

    @Test
    void keepsCountersCurrentWhileTargetIsHidden() {
        Long targetId = createTarget();
        targets.markRemoved(List.of(targetId), RecipeStatus.REMOVED.ordinal(), Instant.now());
        entityManager.clear();

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);

        assertEquals(false, targets.existsById(targetId));
        assertEquals(1L, ((Number) entityManager.createNativeQuery(
                "SELECT likes_count FROM recipes WHERE id = :id")
                .setParameter("id", targetId).getSingleResult()).longValue());
    }

    @Test
    void rollsBackTheCounterAndDeduplicationTogether() {
        Long targetId = createTarget();
        TestTransaction.flagForCommit();
        TestTransaction.end();

        TestTransaction.start();
        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        assertCounters(targetId, 1L, 0L);
        TestTransaction.flagForRollback();
        TestTransaction.end();

        TestTransaction.start();
        assertCounters(targetId, 0L, 0L);
        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        assertCounters(targetId, 1L, 0L);
    }

    private Long createTarget() {
        RecipeEntity recipe = RecipeEntity.builder().creatorId(USER_ID).title("Recipe with reactions").build();
        return targets.saveAndFlush(recipe).getId();
    }

    private void apply(Long targetId, Long userId, Long eventId, ReactionType previous, ReactionType current) {
        listener.handleReactionChanged(objectMapper.writeValueAsString(
                new ReactionChangedEvent(targetId, userId, previous, current, eventId)));
    }

    private void assertCounters(Long targetId, long likes, long dislikes) {
        entityManager.flush();
        entityManager.clear();
        RecipeEntity target = targets.findById(targetId).orElseThrow();
        assertEquals(likes, target.getLikesCount());
        assertEquals(dislikes, target.getDislikesCount());
    }

    @Test
    void restoresTheRecipeOnlyAfterBothRemovalReasonsAreReleased() {
        Long targetId = createTarget();
        targets.markManuallyRemoved(targetId);
        removedUsers.markRemoved(USER_ID);
        targets.markRemoved(List.of(targetId), RecipeStatus.REMOVED.ordinal(),
                Instant.now().plus(1, ChronoUnit.DAYS));
        entityManager.clear();

        recipes.restoreRecipe(targetId, USER_ID, Instant.now());
        assertEquals(false, targets.existsById(targetId));

        recipes.restoreRecipesByUser(USER_ID);
        assertEquals(true, targets.existsById(targetId));
    }

    @Test
    void doesNotRestoreAnotherOwnersRecipeOrAnExpiredRecipe() {
        Long targetId = createTarget();
        targets.markManuallyRemoved(targetId);
        targets.markRemoved(List.of(targetId), RecipeStatus.REMOVED.ordinal(),
                Instant.now().plus(1, ChronoUnit.DAYS));
        entityManager.clear();

        recipes.restoreRecipe(targetId, USER_ID, Instant.now().minus(15, ChronoUnit.DAYS));
        assertEquals(false, targets.existsById(targetId));

        recipes.restoreRecipe(targetId, OTHER_USER_ID, Instant.now());
        assertEquals(false, targets.existsById(targetId));

        entityManager.createNativeQuery("UPDATE recipes SET will_removed_at = CURRENT_TIMESTAMP - INTERVAL '1 day' WHERE id = :id")
                .setParameter("id", targetId).executeUpdate();
        recipes.restoreRecipe(targetId, USER_ID, Instant.now());
        assertEquals(false, targets.existsById(targetId));
    }

    @Test
    void ignoresReplayedDeletionAfterRestorationButAcceptsANewerDeletion() {
        Long targetId = createTarget();
        String removed = objectMapper.writeValueAsString(new UserRemovedEvent(USER_ID, 21L));
        listener.handleUserRemoved(removed);
        entityManager.clear();
        assertEquals(false, targets.existsById(targetId));

        listener.handleUserRestored(objectMapper.writeValueAsString(new UserRestoredEvent(USER_ID, 21L)));
        listener.handleUserRemoved(removed);
        entityManager.clear();
        assertEquals(true, targets.existsById(targetId));

        listener.handleUserRemoved(objectMapper.writeValueAsString(new UserRemovedEvent(USER_ID, 22L)));
        entityManager.clear();
        assertEquals(false, targets.existsById(targetId));
    }
}
