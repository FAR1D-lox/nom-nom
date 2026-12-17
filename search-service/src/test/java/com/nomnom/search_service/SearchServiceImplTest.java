package com.nomnom.search_service;

import com.nomnom.UnitOfAccount;
import com.nomnom.ingredient.grpc.IngredientSearchResult;
import com.nomnom.recipe.grpc.GetRecipesByIdsResponse;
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
import com.nomnom.search_service.mapper.SearchRecipeMapperImpl;
import com.nomnom.search_service.repository.SearchIndex;
import com.nomnom.search_service.service.impl.QuantityNormalizerImpl;
import com.nomnom.search_service.service.impl.SearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceImplTest {

    @Mock
    private SearchIndex index;

    @Mock
    private RecipeClient recipeClient;

    @Mock
    private IngredientClient ingredientClient;

    private SearchServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SearchServiceImpl(index, new QuantityNormalizerImpl(), recipeClient, new SearchRecipeMapperImpl(), ingredientClient);
    }

    @Test
    void searchesIngredientsThroughTheIngredientClient() {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        when(ingredientClient.getIngredientsByTitle("milk", 1, 5)).thenReturn(List.of(
                IngredientSearchResult.newBuilder().setId(7L).setTitle("Oat milk")
                        .setCreatedAt(now.toString()).setUpdatedAt(now.toString()).build()));

        assertEquals(List.of(new ResponseSearchIngredientDto(7L, now, now, "Oat milk", null, null)),
                service.getIngredientsByTitle(" milk ", 1, 5));
    }

    @Test
    void keepsSearchOrderAndSkipsMissingRecipesWhenHydrating() {
        List<Long> ids = List.of(7L, 3L, 2L);
        when(index.recipesByTitle("Soup", 2, 10)).thenReturn(ids);
        when(recipeClient.getRecipesByIds(ids)).thenReturn(GetRecipesByIdsResponse.newBuilder()
                .addRecipes(RecipeCard.newBuilder().setRecipeId(2).setTitle("Bean soup"))
                .addRecipes(RecipeCard.newBuilder().setRecipeId(7).setTitle("Tomato soup").setPreviewUrl("/soup"))
                .build());

        assertEquals(List.of(
                new ResponseSearchRecipeDto(7L, "Tomato soup", "/soup", List.of()),
                new ResponseSearchRecipeDto(2L, "Bean soup", null, List.of())),
                service.getRecipesByTitle("  Soup ", 2, 10));
        verify(recipeClient).getRecipesByIds(ids);
    }

    @Test
    void searchesByOneIngredientAndSkipsGrpcWhenTheIndexIsEmpty() {
        assertEquals(List.of(), service.getRecipesByIngredient(9L, 0, 20));

        verify(index).recipesByIngredients(List.of(9L), 0, 20);
        verifyNoInteractions(recipeClient);
    }

    @Test
    void deduplicatesSelectedIngredients() {
        service.getRecipesByIngredients(List.of(9L, 2L, 9L), 100, 1);

        verify(index).recipesByIngredients(List.of(9L, 2L), 100, 1);
    }

    @Test
    void normalizesStockAndMergesOnlyCompatibleUnits() {
        service.getRecipesByAvailableIngredients(List.of(
                stock("1", UnitOfAccount.GLASSES),
                stock("0.25", UnitOfAccount.LITER),
                stock("100", UnitOfAccount.GRAM)), 0, 40);

        verify(index).recipesByStock(Map.of("9:volume", 500_000L, "9:mass", 100_000L), 0, 40);
    }

    @Test
    void searchesForUsersWithTrimmedNamesAndAcceptsTheLastResultWindow() {
        List<ResponseSearchUserDto> matches = List.of(new ResponseSearchUserDto(8L, "Alice"));
        when(index.usersByName("Ali", 9_900, 100)).thenReturn(matches);

        assertEquals(matches, service.getUsersByName(" Ali ", 9_900, 100));
        verifyNoInteractions(recipeClient);
    }

    @ParameterizedTest
    @CsvSource({"0,0", "0,101", "-1,1", "9901,100"})
    void rejectsPageSizesAndOffsetsOutsideTheirLimits(int offset, int size) {
        assertThrows(InvalidSearchPageException.class, () -> service.getRecipesByTitle("Soup", offset, size));
        verifyNoInteractions(index, recipeClient);
    }

    @ParameterizedTest
    @NullSource
    @MethodSource("invalidSearchText")
    void rejectsMissingBlankOrOverlongText(String text) {
        assertThrows(InvalidSearchRequestException.class, () -> service.getUsersByName(text, 0, 40));
        verifyNoInteractions(index, recipeClient);
    }

    @ParameterizedTest
    @NullSource
    @MethodSource("invalidSelectedIngredients")
    void rejectsInvalidSelectedIngredientLists(List<Long> ids) {
        assertThrows(InvalidSearchRequestException.class, () -> service.getRecipesByIngredients(ids, 0, 20));
        verifyNoInteractions(index, recipeClient);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0, -1})
    void rejectsInvalidSingleIngredientIds(Long id) {
        assertThrows(InvalidSearchRequestException.class, () -> service.getRecipesByIngredient(id, 0, 20));
        verifyNoInteractions(index, recipeClient);
    }

    @Test
    void rejectsNullStockEntries() {
        assertThrows(InvalidIngredientQuantityException.class,
                () -> service.getRecipesByAvailableIngredients(Collections.singletonList(null), 0, 20));
        verifyNoInteractions(index, recipeClient);
    }

    @Test
    void rejectsStockThatOverflowsWhenAddedTogether() {
        assertThrows(InvalidIngredientQuantityException.class, () -> service.getRecipesByAvailableIngredients(
                List.of(stock("9223372036854775.807", UnitOfAccount.GRAM), stock("0.001", UnitOfAccount.GRAM)), 0, 20));
        verifyNoInteractions(index, recipeClient);
    }

    private static Stream<String> invalidSearchText() {
        return Stream.of(" \t", "a".repeat(256));
    }

    private static Stream<List<Long>> invalidSelectedIngredients() {
        return Stream.of(List.of(), Collections.nCopies(101, 1L), Collections.singletonList(null), List.of(0L));
    }

    private static RequestSearchRecipeIngredientDto stock(String amount, UnitOfAccount unit) {
        return new RequestSearchRecipeIngredientDto(9L, new BigDecimal(amount), unit);
    }
}
