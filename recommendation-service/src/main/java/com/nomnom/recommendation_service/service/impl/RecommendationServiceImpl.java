package com.nomnom.recommendation_service.service.impl;

import com.nomnom.ReactionChangedEvent;
import com.nomnom.ReactionType;
import com.nomnom.RecipeEvent;
import com.nomnom.RecipeViewedEvent;
import com.nomnom.recipe.grpc.RecipeSummary;
import com.nomnom.recommendation_service.entity.CatalogRecipe;
import com.nomnom.recommendation_service.entity.RecipeInteraction;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot.RankedRecipe;
import com.nomnom.recommendation_service.exception.InvalidRecommendationPageException;
import com.nomnom.recommendation_service.grpc.RecommendationRecipeClient;
import com.nomnom.recommendation_service.mapper.RecommendationMapper;
import com.nomnom.recommendation_service.mapper.ResponseRecipeListDto;
import com.nomnom.recommendation_service.repository.CatalogRecipeRepository;
import com.nomnom.recommendation_service.repository.RecipeInteractionRepository;
import com.nomnom.recommendation_service.repository.RecommendationSnapshotRepository;
import com.nomnom.recommendation_service.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private static final double VIEWED_SCORE_MULTIPLIER = 0.5;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int PERSONAL_PER_GROUP = 8;
    private static final int GENERAL_PER_GROUP = 2;

    private final RecommendationSnapshotRepository snapshots;
    private final CatalogRecipeRepository catalog;
    private final RecipeInteractionRepository interactions;
    private final RecommendationRecipeClient recipeClient;
    private final RecommendationMapper recommendationMapper;

    @Override
    @Transactional(readOnly = true)
    public List<ResponseRecipeListDto> getRecommendations(Long userId, int page, int size) {
        if (page < 0 || size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new InvalidRecommendationPageException(
                    "Page must be nonnegative and size between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }
        long offset = (long) page * size;
        Instant cutoff = Instant.now().minus(RecommendationRanking.RECIPE_LIFETIME);
        Map<Long, RecommendationSnapshot> feeds =
                snapshots.findAllById(userId == null ? List.of(RecommendationSnapshot.GLOBAL_USER_ID)
                        : List.of(RecommendationSnapshot.GLOBAL_USER_ID, userId)).stream()
                        .collect(Collectors.toMap(RecommendationSnapshot::getUserId, Function.identity()));
        Set<Long> eligible = catalog.findByVisibleTrueAndCreatedAtAfter(cutoff).stream()
                .map(CatalogRecipe::getId).collect(Collectors.toSet());
        Map<Long, RecipeInteraction> history = userId == null ? Map.of() : interactions.findByIdUserId(userId).stream()
                .collect(Collectors.toMap(entry -> entry.getId().recipeId(), Function.identity()));
        Deque<Long> general = rankedIds(feeds.get(RecommendationSnapshot.GLOBAL_USER_ID), eligible, history);
        Deque<Long> personal = rankedIds(userId == null ? null : feeds.get(userId), eligible, history);
        List<Long> ordered = mix(personal, general, offset + size);
        if (offset >= ordered.size()) {
            return List.of();
        }
        List<Long> ids = ordered.subList((int) offset, ordered.size());
        Map<Long, RecipeSummary> recipes = recipeClient.getSummaries(ids).stream()
                .collect(Collectors.toMap(RecipeSummary::getRecipeId, Function.identity()));
        return ids.stream().map(recipes::get).filter(Objects::nonNull)
                .map(recommendationMapper::toResponseDto)
                .toList();
    }

    @Override
    @Transactional
    public void addRecipeView(RecipeViewedEvent event) {
        if (event == null || event.userId() == null || event.recipeId() == null || event.viewedAt() == null) {
            throw new IllegalArgumentException("Invalid recipe view event");
        }
        interactions.countDailyView(event.userId(), event.recipeId(),
                event.viewedAt().atOffset(ZoneOffset.UTC).toLocalDate());
    }

    @Override
    @Transactional
    public void updateRecipeReaction(ReactionChangedEvent event) {
        if (event == null || event.userId() == null || event.targetId() == null || event.eventId() == null) {
            throw new IllegalArgumentException("Invalid recipe reaction event");
        }
        interactions.applyReaction(event.userId(), event.targetId(),
                event.reaction() == null ? null : event.reaction().name(), event.eventId());
    }

    @Override
    @Transactional
    public void updateRecipeCatalog(RecipeEvent event) {
        if (event == null || event.recipeId() == null || event.eventId() == null) {
            throw new IllegalArgumentException("Invalid recipe catalog event");
        }
        catalog.lockRecipe(event.recipeId());
        if (catalog.findById(event.recipeId()).filter(recipe -> recipe.getEventId() >= event.eventId()).isPresent()) {
            return;
        }
        List<RecipeSummary> summaries = recipeClient.getSummaries(List.of(event.recipeId()));
        CatalogRecipe recipe = summaries.isEmpty()
                ? new CatalogRecipe(event.recipeId(), event.eventId(), false, null, null, List.of(), List.of(), List.of())
                : recommendationMapper.toCatalogRecipe(summaries.getFirst(), event.eventId());
        catalog.save(recipe);
    }

    private Deque<Long> rankedIds(RecommendationSnapshot snapshot, Set<Long> eligible,
                                  Map<Long, RecipeInteraction> history) {
        if (snapshot == null) {
            return new ArrayDeque<>();
        }
        return snapshot.getRecipes().stream().filter(recipe -> eligible.contains(recipe.recipeId()))
                .filter(recipe -> {
                    RecipeInteraction interaction = history.get(recipe.recipeId());
                    return interaction == null || interaction.getReaction() != ReactionType.LIKE;
                })
                .map(recipe -> {
                    RecipeInteraction interaction = history.get(recipe.recipeId());
                    return interaction != null && interaction.getViews() > 0
                            ? new RankedRecipe(recipe.recipeId(), recipe.score() * VIEWED_SCORE_MULTIPLIER) : recipe;
                })
                .sorted(RecommendationRanking.SCORE_ORDER).map(RankedRecipe::recipeId)
                .collect(Collectors.toCollection(ArrayDeque::new));
    }

    private List<Long> mix(Deque<Long> personal, Deque<Long> general, long limit) {
        Set<Long> chosen = new HashSet<>();
        List<Long> ordered = new ArrayList<>();
        while (ordered.size() < limit && (!personal.isEmpty() || !general.isEmpty())) {
            List<Long> common = take(general, GENERAL_PER_GROUP, chosen);
            List<Long> tailored = take(personal, PERSONAL_PER_GROUP + GENERAL_PER_GROUP - common.size(), chosen);
            common.addAll(take(general, PERSONAL_PER_GROUP + GENERAL_PER_GROUP - common.size() - tailored.size(), chosen));
            for (int position = 0; position < tailored.size(); position++) {
                ordered.add(tailored.get(position));
                if (position == 3 && !common.isEmpty()) {
                    ordered.add(common.removeFirst());
                }
            }
            ordered.addAll(common);
        }
        return ordered.subList(0, (int) Math.min(limit, ordered.size()));
    }

    private List<Long> take(Deque<Long> candidates, int count, Set<Long> chosen) {
        List<Long> result = new ArrayList<>();
        while (result.size() < count && !candidates.isEmpty()) {
            Long recipeId = candidates.removeFirst();
            if (chosen.add(recipeId)) {
                result.add(recipeId);
            }
        }
        return result;
    }
}
