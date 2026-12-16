package com.nomnom.recommendation_service;

import com.nomnom.recommendation_service.entity.CatalogRecipe;
import com.nomnom.recommendation_service.entity.RecipeInteraction;
import com.nomnom.recommendation_service.entity.RecipeInteraction.Key;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot.RankedRecipe;
import com.nomnom.recommendation_service.service.impl.RecommendationRanking;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecommendationRankingTest {

    private final RecommendationRanking ranking = new RecommendationRanking();
    private final Instant now = Instant.parse("2026-12-17T10:00:00Z");

    @Test
    void distributesBoostedTagsAndUsesHalfWeightForAuthors() {
        CatalogRecipe multipleTags = recipe(1L, 10L, now, List.of("A", "B"));
        CatalogRecipe singleTag = recipe(2L, 20L, now, List.of("A"));
        CatalogRecipe older = recipe(3L, 30L, now.minus(1, ChronoUnit.DAYS), List.of("A"));
        CatalogRecipe sameAuthor = recipe(4L, 10L, now, List.of("B"));

        List<RankedRecipe> ranked = ranking.personalize(List.of(older, sameAuthor),
                Map.of(1L, multipleTags, 2L, singleTag), List.of(interaction(1L, 20), interaction(2L, 20)), now);

        assertEquals(List.of(4L, 3L), ranked.stream().map(RankedRecipe::recipeId).toList());
        assertEquals(0.55, ranked.getFirst().score(), 0.000001);
        assertEquals(0.49, ranked.getLast().score(), 0.000001);
    }

    @Test
    void appliesDailyDecayAndExpiresOnTheEighthDay() {
        assertEquals(20, ranking.withAge(20, now.minus(23, ChronoUnit.HOURS), now), 0.000001);
        assertEquals(9.8, ranking.withAge(20, now.minus(2, ChronoUnit.DAYS), now), 0.000001);
        assertEquals(0, ranking.withAge(20, now.minus(7, ChronoUnit.DAYS), now), 0.000001);
    }

    private CatalogRecipe recipe(long id, long author, Instant createdAt, List<String> tags) {
        return new CatalogRecipe(id, id, true, createdAt, author, tags, List.of(), List.of());
    }

    private RecipeInteraction interaction(long recipeId, double score) {
        RecipeInteraction interaction = mock(RecipeInteraction.class);
        when(interaction.getId()).thenReturn(new Key(1L, recipeId));
        when(interaction.weight()).thenReturn(score);
        return interaction;
    }
}
