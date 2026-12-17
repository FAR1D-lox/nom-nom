package com.nomnom.recommendation_service.service.impl;

import com.nomnom.recommendation_service.entity.CatalogRecipe;
import com.nomnom.recommendation_service.entity.RecipeInteraction;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot.RankedRecipe;
import com.nomnom.recommendation_service.repository.CatalogRecipeRepository;
import com.nomnom.recommendation_service.repository.RecipeInteractionRepository;
import com.nomnom.recommendation_service.repository.RecipeInteractionRepository.Popularity;
import com.nomnom.recommendation_service.repository.RecommendationSnapshotRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationRefresh {

    private static final PageRequest USER_BATCH = PageRequest.ofSize(100);

    private final CatalogRecipeRepository catalogRepository;
    private final RecipeInteractionRepository interactionRepository;
    private final RecommendationSnapshotRepository snapshots;
    private final RecommendationRanking ranking;
    private final EntityManager entityManager;

    @Scheduled(fixedRateString = "${app.recommendations.refresh-ms:900000}")
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void refresh() {
        if (!catalogRepository.tryLockRefresh()) {
            return;
        }
        Instant now = Instant.now();
        Instant cutoff = now.minus(RecommendationRanking.RECIPE_LIFETIME);
        List<CatalogRecipe> recipes = catalogRepository.findByVisibleTrue();
        Map<Long, CatalogRecipe> catalog = recipes.stream()
                .collect(Collectors.toMap(CatalogRecipe::getId, Function.identity()));
        List<CatalogRecipe> candidates = recipes.stream().filter(recipe -> recipe.getCreatedAt().isAfter(cutoff)).toList();
        Map<Long, Double> popularity = interactionRepository.calculatePopularity(cutoff).stream()
                .collect(Collectors.toMap(Popularity::getRecipeId, Popularity::getScore));
        List<RankedRecipe> global = candidates.stream()
                .map(recipe -> new RankedRecipe(recipe.getId(),
                        ranking.withAge(popularity.getOrDefault(recipe.getId(), 0d), recipe.getCreatedAt(), now)))
                .sorted(RecommendationRanking.SCORE_ORDER).toList();
        snapshots.save(new RecommendationSnapshot(RecommendationSnapshot.GLOBAL_USER_ID, global));

        List<Long> users = interactionRepository.findUserIdsAfter(0L, USER_BATCH);
        while (!users.isEmpty()) {
            Map<Long, List<RecipeInteraction>> interactions = interactionRepository.findByIdUserIdIn(users).stream()
                    .collect(Collectors.groupingBy(interaction -> interaction.getId().userId()));
            snapshots.saveAll(users.stream().map(userId -> new RecommendationSnapshot(userId,
                    ranking.personalize(candidates, catalog, interactions.getOrDefault(userId, List.of()), now))).toList());
            snapshots.flush();
            entityManager.clear();
            users = interactionRepository.findUserIdsAfter(users.getLast(), USER_BATCH);
        }
    }
}
