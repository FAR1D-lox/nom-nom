package com.nomnom.search_service;

import com.nomnom.RecipeEvent;
import com.nomnom.UnitOfAccount;
import com.nomnom.UserSearchChangedEvent;
import com.nomnom.recipe.grpc.GetRecipesByIdsResponse;
import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.recipe.grpc.RecipeIngredient;
import com.nomnom.recipe.grpc.RecipeUnitOfAccount;
import com.nomnom.search_service.grpc.IngredientClient;
import com.nomnom.search_service.grpc.RecipeClient;
import com.nomnom.search_service.kafka.SearchIndexListener;
import com.nomnom.search_service.mapper.RequestSearchRecipeIngredientDto;
import com.nomnom.search_service.mapper.ResponseSearchRecipeDto;
import com.nomnom.search_service.mapper.ResponseSearchUserDto;
import com.nomnom.search_service.mapper.SearchRecipeMapperImpl;
import com.nomnom.search_service.repository.SearchIndex;
import com.nomnom.search_service.service.impl.QuantityNormalizerImpl;
import com.nomnom.search_service.service.impl.SearchServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "SEARCH_TEST_ELASTICSEARCH_URL", matches = ".+")
class SearchIndexIntegrationTest {

    private final String prefix = "search-test-" + UUID.randomUUID();
    private final RestClient rest = RestClient.create(System.getenv("SEARCH_TEST_ELASTICSEARCH_URL"));
    private final SearchIndex index = new SearchIndex(rest, prefix);
    private final RecipeClient recipeClient = mock(RecipeClient.class);
    private final QuantityNormalizerImpl normalizer = new QuantityNormalizerImpl();
    private final SearchRecipeMapperImpl mapper = new SearchRecipeMapperImpl();
    private final JsonMapper json = JsonMapper.builder().build();
    private final SearchIndexListener listener = new SearchIndexListener(json, recipeClient, index, mapper, normalizer);
    private final SearchServiceImpl service = new SearchServiceImpl(index, normalizer, recipeClient, mapper, mock(IngredientClient.class));

    @Test
    void searchesRecipesByTitleIngredientsAndSufficientStockAndPreservesIndexOrder() {
        RecipeIngredient flour = ingredient(10, "Flour", "150", RecipeUnitOfAccount.GRAM);
        RecipeIngredient milk = ingredient(20, "Milk", "1", RecipeUnitOfAccount.GLASSES);
        RecipeIngredient egg = ingredient(30, "Egg", "10", RecipeUnitOfAccount.GRAM);
        RecipeCard pancakes = recipe(1, "Simple pancakes", flour, milk);
        RecipeCard crepes = recipe(2, "French crepes", flour, milk, egg);
        RecipeCard biscuits = recipe(3, "Biscuits", flour);
        index(pancakes, 11);
        index(crepes, 12);
        index(biscuits, 13);
        refresh("recipes");

        when(recipeClient.getRecipesByIds(List.of(1L))).thenReturn(cards(pancakes));
        when(recipeClient.getRecipesByIds(List.of(3L))).thenReturn(cards(biscuits));
        when(recipeClient.getRecipesByIds(List.of(1L, 2L))).thenReturn(cards(crepes, pancakes));
        when(recipeClient.getRecipesByIds(List.of(1L, 2L, 3L))).thenReturn(cards(biscuits, crepes, pancakes));
        when(recipeClient.getRecipesByIds(List.of(1L, 3L))).thenReturn(cards(biscuits, pancakes));

        assertEquals(List.of(1L), ids(service.getRecipesByTitle("simple panc", 0, 20)));
        assertEquals(List.of(1L, 2L, 3L), ids(service.getRecipesByIngredient(10L, 0, 20)));
        assertEquals(List.of(1L, 2L), ids(service.getRecipesByIngredients(List.of(10L, 20L, 10L), 0, 20)));
        assertEquals(List.of(), service.getRecipesByIngredients(List.of(20L, 99L), 0, 20));
        assertEquals(List.of(1L, 3L), ids(service.getRecipesByAvailableIngredients(List.of(
                stock(10L, "100", UnitOfAccount.GRAM),
                stock(10L, "50", UnitOfAccount.GRAM),
                stock(20L, "0.25", UnitOfAccount.LITER)), 0, 20)));
        assertEquals(List.of(3L), ids(service.getRecipesByAvailableIngredients(List.of(
                stock(10L, "150", UnitOfAccount.GRAM),
                stock(20L, "0.249", UnitOfAccount.LITER)), 0, 20)));
        assertEquals(List.of(3L), ids(service.getRecipesByAvailableIngredients(List.of(
                stock(10L, "150", UnitOfAccount.GRAM),
                stock(20L, "250", UnitOfAccount.GRAM)), 0, 20)));
        assertEquals(List.of(), service.getRecipesByAvailableIngredients(List.of(
                stock(10L, "149.999", UnitOfAccount.GRAM)), 0, 20));
        assertNull(service.getRecipesByTitle("panca", 0, 20).getFirst().previewUrl());

        when(recipeClient.getRecipesForIndex(List.of(1L))).thenReturn(cards());
        listener.recipeChanged(json.writeValueAsString(new RecipeEvent(1L, 14L)));
        refresh("recipes");
        assertEquals(List.of(), service.getRecipesByTitle("panca", 0, 20));
    }

    @Test
    void searchesUsernamesAndIgnoresAProfileUpdateOlderThanItsRemoval() {
        userEvent("Alice", 1L);
        refresh("users");
        assertEquals(List.of(new ResponseSearchUserDto(9L, "Alice")), service.getUsersByName("ali", 0, 10));

        userEvent(null, 3L);
        userEvent("Alice", 2L);
        refresh("users");
        assertEquals(List.of(), service.getUsersByName("ali", 0, 10));

        userEvent("Alicia", 4L);
        refresh("users");
        assertEquals(List.of(new ResponseSearchUserDto(9L, "Alicia")), service.getUsersByName("ali", 0, 10));
    }

    @AfterEach
    void deleteTestIndexes() {
        for (String kind : List.of("recipes", "users")) {
            try {
                rest.delete().uri("/{index}", prefix + "-" + kind).retrieve().toBodilessEntity();
            } catch (HttpClientErrorException.NotFound ignored) {
            }
        }
    }

    private void index(RecipeCard recipe, long eventId) {
        when(recipeClient.getRecipesForIndex(List.of(recipe.getRecipeId()))).thenReturn(cards(recipe));
        listener.recipeChanged(json.writeValueAsString(new RecipeEvent(recipe.getRecipeId(), eventId)));
    }

    private void userEvent(String username, long eventId) {
        listener.userChanged(json.writeValueAsString(new UserSearchChangedEvent(9L, username, eventId)));
    }

    private void refresh(String kind) {
        rest.post().uri("/{index}/_refresh", prefix + "-" + kind).retrieve().toBodilessEntity();
    }

    private static List<Long> ids(List<ResponseSearchRecipeDto> recipes) {
        return recipes.stream().map(ResponseSearchRecipeDto::recipeId).toList();
    }

    private static RecipeIngredient ingredient(long id, String name, String quantity, RecipeUnitOfAccount unit) {
        return RecipeIngredient.newBuilder()
                .setIngredientId(id).setName(name).setQuantity(quantity).setUnitOfAccount(unit).build();
    }

    private static RecipeCard recipe(long id, String title, RecipeIngredient... ingredients) {
        return RecipeCard.newBuilder().setRecipeId(id).setTitle(title).addAllIngredients(List.of(ingredients)).build();
    }

    private static GetRecipesByIdsResponse cards(RecipeCard... recipes) {
        return GetRecipesByIdsResponse.newBuilder().addAllRecipes(List.of(recipes)).build();
    }

    private static RequestSearchRecipeIngredientDto stock(long id, String amount, UnitOfAccount unit) {
        return new RequestSearchRecipeIngredientDto(id, new BigDecimal(amount), unit);
    }
}
