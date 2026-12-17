package com.nomnom.recipe_service;

import com.nomnom.UnitOfAccount;
import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.recipe.grpc.GetRecipesByIdsRequest;
import com.nomnom.recipe.grpc.GetRecipesByIdsResponse;
import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.recipe.grpc.RecipeIngredient;
import com.nomnom.recipe.grpc.RecipeUnitOfAccount;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientId;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.grpc.IngredientClient;
import com.nomnom.recipe_service.grpc.RecipeGrpcService;
import com.nomnom.recipe_service.repository.RecipeIngredientRepository;
import com.nomnom.recipe_service.repository.RecipeRepository;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeSearchGrpcTest {

    @Mock
    private RecipeRepository recipes;

    @Mock
    private RecipeIngredientRepository ingredients;

    @Mock
    private IngredientClient ingredientClient;

    @Mock
    private StreamObserver<GetRecipesByIdsResponse> observer;

    @InjectMocks
    private RecipeGrpcService service;

    private final GetRecipesByIdsRequest request = GetRecipesByIdsRequest.newBuilder()
            .addAllRecipeIds(List.of(1L, 2L, 3L)).build();

    @BeforeEach
    void setUp() {
        lenient().when(recipes.findAllByIdInAndStatus(List.of(1L, 2L, 3L), RecipeStatus.ALLOWED))
                .thenReturn(List.of(
                        RecipeEntity.builder().id(1L).title("Soup").build(),
                        RecipeEntity.builder().id(2L).title("Bread").previewUrl("/bread.png").build()));
        when(ingredients.findAllByIdRecipeIdInOrderByIdRecipeIdAscIdIngredientIdAsc(List.of(1L, 2L)))
                .thenReturn(List.of(
                        new RecipeIngredientEntity(new RecipeIngredientId(1L, 9L), 0.25, UnitOfAccount.LITER),
                        new RecipeIngredientEntity(new RecipeIngredientId(2L, 9L), 0.25, UnitOfAccount.LITER)));
    }

    @Test
    void hydratesVisibleRecipesAndFetchesIngredientNamesOnce() {
        when(ingredientClient.getIngredientById(List.of(9L))).thenReturn(IngredientsAllResponseTitle.newBuilder()
                .addIngredientsIdTitle(IngredientInfo.newBuilder().setId(9L).setTitle("Water")).build());

        service.getRecipesByIds(request, observer);

        verify(observer).onNext(expected("Water"));
        verify(observer).onCompleted();
    }

    @Test
    void readsIndexingDataWithoutCallingTheIngredientService() {
        when(recipes.findAllByIdInAndStatusIn(List.of(1L, 2L, 3L), List.of(RecipeStatus.ALLOWED, RecipeStatus.BANNED)))
                .thenReturn(List.of(
                        RecipeEntity.builder().id(1L).title("Soup").build(),
                        RecipeEntity.builder().id(2L).title("Bread").previewUrl("/bread.png").build()));
        service.getRecipesForIndex(request, observer);

        verify(observer).onNext(expected(""));
        verify(observer).onCompleted();
        verifyNoInteractions(ingredientClient);
    }

    private GetRecipesByIdsResponse expected(String ingredientName) {
        RecipeIngredient ingredient = RecipeIngredient.newBuilder()
                .setIngredientId(9L).setName(ingredientName).setQuantity("0.25").setUnitOfAccount(RecipeUnitOfAccount.LITER)
                .build();
        return GetRecipesByIdsResponse.newBuilder()
                .addRecipes(RecipeCard.newBuilder().setRecipeId(1L).setTitle("Soup").addIngredients(ingredient))
                .addRecipes(RecipeCard.newBuilder().setRecipeId(2L).setTitle("Bread").setPreviewUrl("/bread.png")
                        .addIngredients(ingredient))
                .build();
    }
}
