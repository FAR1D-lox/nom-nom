package com.nomnom.recommendation_service.service.impl;

import com.nomnom.recommendation_service.entity.CatalogRecipe;
import com.nomnom.recommendation_service.entity.RecipeInteraction;
import com.nomnom.recommendation_service.entity.RecommendationSnapshot.RankedRecipe;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class RecommendationRanking {

    public static final Duration RECIPE_LIFETIME = Duration.ofDays(7);
    public static final Comparator<RankedRecipe> SCORE_ORDER = Comparator.comparingDouble(RankedRecipe::score)
            .reversed().thenComparing(RankedRecipe::recipeId, Comparator.reverseOrder());

    public List<RankedRecipe> personalize(List<CatalogRecipe> candidates, Map<Long, CatalogRecipe> catalog,
                                           List<RecipeInteraction> interactions, Instant now) {
        Preferences preferences = new Preferences(new HashMap<>(), new HashMap<>(), new HashMap<>(), new HashMap<>());
        for (RecipeInteraction interaction : interactions) {
            CatalogRecipe recipe = catalog.get(interaction.getId().recipeId());
            if (recipe != null) {
                preferences.add(recipe, interaction.weight());
            }
        }
        preferences.normalize();

        List<RankedRecipe> result = new ArrayList<>();
        for (CatalogRecipe recipe : candidates) {
            double score = preferences.score(recipe);
            if (score > 0) {
                result.add(new RankedRecipe(recipe.getId(), withAge(score, recipe.getCreatedAt(), now)));
            }
        }
        result.sort(SCORE_ORDER);
        return result;
    }

    public double withAge(double score, Instant createdAt, Instant now) {
        long days = Math.max(0, Duration.between(createdAt, now).toDays());
        return days < RECIPE_LIFETIME.toDays() ? score * Math.pow(0.7, days) : 0;
    }

    private record Preferences(Map<String, Double> dishes, Map<String, Double> diets,
                               Map<String, Double> tastes, Map<Long, Double> authors) {

        void add(CatalogRecipe recipe, double weight) {
            distribute(dishes, recipe.getDishTypes(), weight);
            distribute(diets, recipe.getDietTypes(), weight);
            distribute(tastes, recipe.getDishTastes(), weight);
            authors.merge(recipe.getAuthorId(), weight, Double::sum);
        }

        void normalize() {
            normalize(dishes);
            normalize(diets);
            normalize(tastes);
            normalize(authors);
        }

        double score(CatalogRecipe recipe) {
            return meanWeight(dishes, recipe.getDishTypes()) + meanWeight(diets, recipe.getDietTypes())
                    + meanWeight(tastes, recipe.getDishTastes()) + 0.5 * authors.getOrDefault(recipe.getAuthorId(), 0d);
        }

        private static void distribute(Map<String, Double> vector, List<String> values, double weight) {
            if (!values.isEmpty()) {
                double share = weight * (values.size() > 1 ? 1.5 : 1) / values.size();
                values.forEach(value -> vector.merge(value, share, Double::sum));
            }
        }

        private static <T> void normalize(Map<T, Double> vector) {
            double magnitude = vector.values().stream().mapToDouble(Math::abs).sum();
            if (magnitude > 0) {
                vector.replaceAll((key, weight) -> weight / magnitude);
            }
        }

        private static double meanWeight(Map<String, Double> vector, List<String> values) {
            return values.stream().mapToDouble(value -> vector.getOrDefault(value, 0d)).average().orElse(0);
        }
    }
}
