package com.nomnom.comment_service;

import com.nomnom.comment_service.service.CommentService;
import com.nomnom.comment_service.service.ExistingRecipeService;
import com.nomnom.comment_service.repository.RemovedUserRepository;
import java.time.temporal.ChronoUnit;
import com.nomnom.comment_service.service.LifecycleEventService;
import com.nomnom.ReactionChangedEvent;
import com.nomnom.ReactionType;
import com.nomnom.comment_service.entity.CommentEntity;
import com.nomnom.comment_service.kafka.CommentKafkaListener;
import com.nomnom.comment_service.mapper.CommentMapperImpl;
import com.nomnom.comment_service.mapper.RequestAddCommentDto;
import com.nomnom.comment_service.repository.CommentRepository;
import com.nomnom.comment_service.service.impl.CommentServiceImpl;
import com.nomnom.comment_service.service.impl.ExistingRecipeServiceImpl;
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
@ContextConfiguration(classes = CommentReactionCounterIntegrationTest.Config.class)
@ActiveProfiles("reaction-counter-integration")
@EnabledIfEnvironmentVariable(named = "REACTION_TEST_DATABASE_URL", matches = ".+")
class CommentReactionCounterIntegrationTest {

    private static final long USER_ID = 4L;
    private static final long OTHER_USER_ID = 5L;
    private static final long RECIPE_ID = 10L;
    private static final String SCHEMA = "comment_reactions_test_" + ProcessHandle.current().pid()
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
    @EntityScan(basePackageClasses = CommentEntity.class)
    @EnableJpaRepositories(basePackageClasses = CommentRepository.class)
    @Import({LifecycleEventService.class, CommentServiceImpl.class, CommentMapperImpl.class, CommentKafkaListener.class, ExistingRecipeServiceImpl.class})
    static class Config {
        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().build();
        }
    }

    @Autowired
    private CommentRepository targets;
    @Autowired
    private ExistingRecipeService recipes;
    @Autowired
    private CommentService comments;
    @Autowired
    private RemovedUserRepository removedUsers;
    @Autowired
    private CommentKafkaListener listener;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private EntityManager entityManager;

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
        entityManager.createNativeQuery("UPDATE comments SET likes_count = 9 WHERE id = :id")
                .setParameter("id", targetId).executeUpdate();
        entityManager.clear();

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);
        apply(targetId, USER_ID, 2L, ReactionType.LIKE, null);
        apply(targetId, USER_ID, 3L, null, ReactionType.LIKE);

        assertCounters(targetId, 10L, 0L);
        assertEquals(1L, ((Number) entityManager.createNativeQuery("""
                SELECT count(*) FROM outbox_events WHERE event_type = 'COMMENT_LIKED'
                AND milestone_key = :key
                """).setParameter("key", targetId + ":10").getSingleResult()).longValue());
    }

    @Test
    void enqueuesAReplyOnlyForTheParentAuthor() {
        recipes.addRecipe(RECIPE_ID);
        Long parentId = createTarget();
        Long replyId = comments.addComment(OTHER_USER_ID, RECIPE_ID,
                new RequestAddCommentDto(parentId, "Reply")).id();
        comments.addComment(USER_ID, RECIPE_ID, new RequestAddCommentDto(parentId, "Self reply"));

        assertEquals(List.of(replyId), entityManager.createNativeQuery("""
                SELECT aggregate_id FROM outbox_events WHERE event_type = 'COMMENT_ANSWERED'
                AND CAST(payload AS json)->>'userId' = :recipient
                """, Long.class).setParameter("recipient", Long.toString(USER_ID)).getResultList());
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
        targets.markRemovedByRecipe(RECIPE_ID, Instant.now());
        entityManager.clear();

        apply(targetId, USER_ID, 1L, null, ReactionType.LIKE);

        assertEquals(false, targets.existsById(targetId));
        assertEquals(1L, ((Number) entityManager.createNativeQuery(
                "SELECT likes_count FROM comments WHERE id = :id")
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
        CommentEntity comment = new CommentEntity();
        comment.setRecipeId(RECIPE_ID);
        comment.setAuthorId(USER_ID);
        comment.setMessage("Comment with reactions");
        return targets.saveAndFlush(comment).getId();
    }

    private void apply(Long targetId, Long userId, Long eventId, ReactionType previous, ReactionType current) {
        listener.handleReactionChanged(objectMapper.writeValueAsString(
                new ReactionChangedEvent(targetId, userId, previous, current, eventId)));
    }

    private void assertCounters(Long targetId, long likes, long dislikes) {
        entityManager.flush();
        entityManager.clear();
        CommentEntity target = targets.findById(targetId).orElseThrow();
        assertEquals(likes, target.getLikesCount());
        assertEquals(dislikes, target.getDislikesCount());
    }

    @Test
    void leavesManuallyRemovedCommentsHiddenAndWaitsForAuthorRestoration() {
        recipes.addRecipe(RECIPE_ID);
        Long manual = createTarget();
        Long authored = createTarget();
        targets.markManuallyRemoved(manual);
        removedUsers.markRemoved(USER_ID);
        recipes.removeRecipeAndAllComments(RECIPE_ID);
        entityManager.clear();

        recipes.restoreRecipe(RECIPE_ID);
        assertEquals(false, targets.existsById(manual));
        assertEquals(false, targets.existsById(authored));

        comments.restoreCommentsByUser(USER_ID);
        assertEquals(false, targets.existsById(manual));
        assertEquals(true, targets.existsById(authored));
    }
}
