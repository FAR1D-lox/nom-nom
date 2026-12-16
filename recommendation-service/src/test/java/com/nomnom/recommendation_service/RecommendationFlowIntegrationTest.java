package com.nomnom.recommendation_service;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.ReactionType;
import com.nomnom.RecipeEvent;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.recipe.grpc.RecipeSummary;
import com.nomnom.recommendation_service.entity.RecipeInteraction.Key;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot.RankedRecipe;
import com.nomnom.recommendation_service.grpc.RecommendationRecipeClient;
import com.nomnom.recommendation_service.kafka.RecommendationKafkaListener;
import com.nomnom.recommendation_service.mapper.ResponseRecipeListDto;
import com.nomnom.recommendation_service.repository.RecipeInteractionRepository;
import com.nomnom.recommendation_service.repository.RecommendationSnapshotRepository;
import com.nomnom.recommendation_service.service.RecommendationService;
import com.nomnom.recommendation_service.service.impl.RecommendationRefresh;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@Transactional
class RecommendationFlowIntegrationTest {

    @Autowired private RecommendationKafkaListener listener;
    @Autowired private RecommendationRefresh refresh;
    @Autowired private RecommendationService service;
    @Autowired private RecipeInteractionRepository interactions;
    @Autowired private RecommendationSnapshotRepository snapshots;
    @Autowired private ObjectMapper mapper;
    @Autowired private EntityManager entityManager;
    @MockitoBean private RecommendationRecipeClient recipeClient;

    private final Map<Long, RecipeSummary> catalog = new HashMap<>();
    private final Instant now = Instant.now();

    @BeforeEach
    void setUp() {
        when(recipeClient.getSummaries(anyList())).thenAnswer(invocation -> {
            List<Long> ids = invocation.getArgument(0);
            return ids.reversed().stream().map(catalog::get).filter(Objects::nonNull).toList();
        });
    }

    @Test
    void capsViewsByUtcDayAndKeepsTheNewestReaction() {
        Instant firstDay = now.truncatedTo(ChronoUnit.DAYS).minus(1, ChronoUnit.DAYS);
        view(1L, 2L, 1L, firstDay);
        view(1L, 2L, 1L, firstDay);
        view(1L, 2L, 2L, firstDay.plusSeconds(10));
        view(1L, 2L, 3L, firstDay.plus(1, ChronoUnit.DAYS));
        react(1L, 2L, 12L, ReactionType.DISLIKE);
        react(1L, 2L, 11L, ReactionType.LIKE);

        entityManager.clear();
        var interaction = interactions.findById(new Key(1L, 2L)).orElseThrow();
        assertEquals(2L, interaction.getViews());
        assertEquals(ReactionType.DISLIKE, interaction.getReaction());
        assertEquals(-3d, interaction.weight());

        react(1L, 2L, 13L, null);
        entityManager.clear();
        assertEquals(2d, interactions.findById(new Key(1L, 2L)).orElseThrow().weight());
    }

    @Test
    void mixesEightPersonalRecipesAndTwoGeneralRecipesAndExcludesLikedAndExpiredRecipes() {
        addRecipe(1L, "SOUP", now.minusSeconds(30));
        for (long id = 2L; id <= 11L; id++) {
            addRecipe(id, "SOUP", now.minusSeconds(30));
        }
        addRecipe(21L, "SALAD", now.minusSeconds(30));
        addRecipe(22L, "SALAD", now.minusSeconds(30));
        addRecipe(99L, "SOUP", now.minus(8, ChronoUnit.DAYS));
        react(1L, 1L, 1L, ReactionType.LIKE);
        react(2L, 21L, 2L, ReactionType.LIKE);
        react(2L, 22L, 3L, ReactionType.LIKE);
        react(3L, 22L, 4L, ReactionType.LIKE);
        react(3L, 21L, 5L, ReactionType.LIKE);
        react(3L, 99L, 6L, ReactionType.LIKE);
        view(1L, 11L, 7L, now);
        refresh.refresh();

        List<Long> first = ids(service.getRecommendations(1L, 0, 10));
        assertEquals(List.of(10L, 9L, 8L, 7L, 22L, 6L, 5L, 4L, 3L, 21L), first);
        assertEquals(List.of(22L, 21L), ids(service.getRecommendations(null, 0, 2)));
        List<Long> next = ids(service.getRecommendations(1L, 1, 10));
        assertEquals(List.of(11L, 2L), next);
        assertFalse(first.contains(1L));
        assertFalse(next.contains(99L));

        catalog.remove(10L);
        listener.handleRecipeChanged(mapper.writeValueAsString(new RecipeEvent(10L, 200L)));
        assertFalse(ids(service.getRecommendations(1L, 0, 10)).contains(10L));
    }

    @Test
    void halvesViewedScoresInBothRankingsBeforeSorting() {
        for (long id = 1L; id <= 4L; id++) {
            addRecipe(id, "SOUP", now.minusSeconds(30));
        }
        snapshots.save(new RecommendationSnapshot(1L,
                List.of(new RankedRecipe(1L, 0.6), new RankedRecipe(2L, 0.25))));
        snapshots.save(new RecommendationSnapshot(RecommendationSnapshot.GLOBAL_USER_ID,
                List.of(new RankedRecipe(3L, 1.6), new RankedRecipe(4L, 1.0))));
        view(1L, 1L, 1L, now);
        view(1L, 3L, 2L, now);

        assertEquals(List.of(1L, 2L, 4L, 3L), ids(service.getRecommendations(1L, 0, 10)));
        assertEquals(List.of(3L, 4L), ids(service.getRecommendations(null, 0, 10)));
    }

    private void addRecipe(long id, String type, Instant createdAt) {
        catalog.put(id, RecipeSummary.newBuilder().setRecipeId(id).setCreatorId(id)
                .setTitle("Recipe " + id).setCreatedAt(createdAt.toString()).addDishTypes(type).build());
        listener.handleRecipeChanged(mapper.writeValueAsString(new RecipeEvent(id, id)));
    }

    private void react(long userId, long recipeId, long eventId, ReactionType reaction) {
        listener.handleRecipeReactionChanged(mapper.writeValueAsString(
                new ReactionChangedEvent(recipeId, userId, null, reaction, eventId)));
    }

    private void view(long userId, long recipeId, long eventId, Instant viewedAt) {
        listener.handleRecipeViewed(mapper.writeValueAsString(new RecipeViewedEvent(recipeId, userId, eventId, viewedAt)));
    }

    private static List<Long> ids(List<ResponseRecipeListDto> recipes) {
        return recipes.stream().map(ResponseRecipeListDto::id).toList();
    }
}
