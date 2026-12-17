package com.nomnom.search_service.service.impl;

import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.search_service.exception.InvalidIngredientQuantityException;
import com.nomnom.search_service.exception.InvalidSearchPageException;
import com.nomnom.search_service.exception.InvalidSearchRequestException;
import com.nomnom.search_service.grpc.IngredientClient;
import com.nomnom.search_service.grpc.RecipeClient;
import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.mapper.SearchRecipeMapper;
import com.nomnom.search_service.repository.SearchIndex;
import com.nomnom.search_service.service.QuantityNormalizer;
import com.nomnom.search_service.service.SearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SearchServiceImpl implements SearchService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_RESULT_WINDOW = 10_000;
    private static final int MAX_INGREDIENTS = 100;

    private final SearchIndex searchIndex;
    private final QuantityNormalizer quantityNormalizer;
    private final RecipeClient recipeClient;
    private final SearchRecipeMapper searchRecipeMapper;
    private final IngredientClient ingredientClient;

    @Override
    public List<ResponseSearchIngredientDto> getIngredientsByTitle(String title, int page, int size) {
        validatePage(0, size);
        if (page < 0 || page > (MAX_RESULT_WINDOW - size) / size) {
            throw new InvalidSearchPageException("Page is outside the search result window");
        }
        return ingredientClient.getIngredientsByTitle(validateText(title), page, size).stream()
                .map(ingredient -> new ResponseSearchIngredientDto(
                        ingredient.getId(),
                        Instant.parse(ingredient.getCreatedAt()),
                        Instant.parse(ingredient.getUpdatedAt()),
                        ingredient.getTitle(),
                        ingredient.hasDescription() ? ingredient.getDescription() : null,
                        ingredient.hasPreviewUrl() ? ingredient.getPreviewUrl() : null
                )).toList();
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByTitle(
            String title,
            int offset,
            int size
    ) {
        return getRecipesByTitle(title, offset, size, false);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByTitle(String title, int offset, int size, boolean canModerate) {
        validatePage(offset, size);
        List<Long> recipeIds = canModerate
                ? searchIndex.recipesByTitle(validateText(title), offset, size, true)
                : searchIndex.recipesByTitle(validateText(title), offset, size);
        return getRecipeResponses(recipeIds, canModerate);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByIngredient(
            Long ingredientId,
            int offset,
            int size
    ) {
        return getRecipesByIngredients(ingredientId == null ? List.of() : List.of(ingredientId), offset, size);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByIngredients(List<Long> ingredientIds, int offset, int size) {
        return getRecipesByIngredients(ingredientIds, offset, size, false);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByIngredients(
            List<Long> ingredientIds, int offset, int size, boolean canModerate
    ) {
        validatePage(offset, size);
        validateIngredientList(ingredientIds);
        if (ingredientIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new InvalidSearchRequestException("Ingredient IDs must be positive");
        }
        List<Long> ids = ingredientIds.stream().distinct().toList();
        return getRecipeResponses(canModerate
                ? searchIndex.recipesByIngredients(ids, offset, size, true)
                : searchIndex.recipesByIngredients(ids, offset, size), canModerate);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByAvailableIngredients(
            List<RequestSearchRecipeIngredientDto> ingredients,
            int offset,
            int size
    ) {
        return getRecipesByAvailableIngredients(ingredients, offset, size, false);
    }

    @Override
    public List<ResponseSearchRecipeDto> getRecipesByAvailableIngredients(
            List<RequestSearchRecipeIngredientDto> ingredients, int offset, int size, boolean canModerate
    ) {
        validatePage(offset, size);
        validateIngredientList(ingredients);
        Map<String, Long> available = new HashMap<>();
        for (RequestSearchRecipeIngredientDto ingredient : ingredients) {
            if (ingredient == null) {
                throw new InvalidIngredientQuantityException("Ingredient must be provided");
            }
            long amount = quantityNormalizer.normalize(
                    ingredient.ingredientId(), ingredient.quantity(), ingredient.unitOfAccount());
            String key = QuantityNormalizer.getIngredientKey(ingredient.ingredientId(), ingredient.unitOfAccount());
            try {
                available.merge(key, amount, Math::addExact);
            } catch (ArithmeticException exception) {
                throw new InvalidIngredientQuantityException("Total ingredient quantity is out of range");
            }
        }
        return getRecipeResponses(canModerate
                ? searchIndex.recipesByStock(available, offset, size, true)
                : searchIndex.recipesByStock(available, offset, size), canModerate);
    }

    @Override
    public List<ResponseSearchUserDto> getUsersByName(
            String name,
            int offset,
            int size
    ) {
        validatePage(offset, size);
        return searchIndex.usersByName(validateText(name), offset, size);
    }

    @Override
    public List<ResponseSearchUserDto> getUsersByName(String name, int offset, int size, Long userId, boolean canModerate) {
        if (userId == null && !canModerate) {
            return getUsersByName(name, offset, size);
        }
        validatePage(offset, size);
        return searchIndex.usersByName(validateText(name), offset, size, userId, canModerate);
    }

    private void validateIngredientList(List<?> ingredients) {
        if (ingredients == null || ingredients.isEmpty() || ingredients.size() > MAX_INGREDIENTS) {
            throw new InvalidSearchRequestException("Provide between 1 and " + MAX_INGREDIENTS + " ingredients");
        }
    }

    private String validateText(String text) {
        if (text == null || text.isBlank() || text.strip().length() > 255) {
            throw new InvalidSearchRequestException("Search text must contain between 1 and 255 characters");
        }
        return text.strip();
    }

    private void validatePage(int offset, int size) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE)
            throw new InvalidSearchPageException(
                    "Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE
            );
        if (offset < 0 || offset > MAX_RESULT_WINDOW - size)
            throw new InvalidSearchPageException("Offset is outside the search result window");
    }

    private List<ResponseSearchRecipeDto> getRecipeResponses(List<Long> recipeIds, boolean canModerate) {
        if (recipeIds.isEmpty())
            return List.of();

        var response = canModerate ? recipeClient.getRecipesByIdsForModeration(recipeIds)
                : recipeClient.getRecipesByIds(recipeIds);
        Map<Long, RecipeCard> recipesById = response.getRecipesList().stream()
                .collect(Collectors.toMap(RecipeCard::getRecipeId, Function.identity()));

        return recipeIds.stream()
                .map(recipesById::get)
                .filter(Objects::nonNull)
                .map(searchRecipeMapper::toResponseDto)
                .toList();
    }
}
