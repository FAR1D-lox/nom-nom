package com.nomnom.recipe_service;

import com.nomnom.UnitOfAccount;
import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.exception.EntityEmptyException;
import com.nomnom.recipe_service.grpc.IngredientClient;
import com.nomnom.recipe_service.mapper.RecipeIngredientDto;
import com.nomnom.recipe_service.mapper.RecipeMapper;
import com.nomnom.recipe_service.mapper.RequestRecipeAddDto;
import com.nomnom.recipe_service.mapper.ResponseRecipeIngredientDto;
import com.nomnom.recipe_service.repository.OutboxEventRepository;
import com.nomnom.recipe_service.repository.RecipeIngredientRepository;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.repository.RemovedUserRepository;
import com.nomnom.recipe_service.service.impl.RecipeServiceImpl;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecipeCreationTest {

    @Mock
    private RecipeRepository recipes;
    @Mock
    private RecipeIngredientRepository recipeIngredients;
    @Mock
    private RecipeMapper mapper;
    @Mock
    private IngredientClient ingredientClient;
    @Mock
    private OutboxEventRepository outbox;
    @Mock
    private RemovedUserRepository removedUsers;
    @InjectMocks
    private RecipeServiceImpl service;

    private final RequestRecipeAddDto request = new RequestRecipeAddDto(
            "Soup", "Soup recipe", Set.of(), Set.of(), Set.of(), null, null,
            List.of(new RecipeIngredientDto(9L, 0.25, UnitOfAccount.LITER)));

    @Test
    void validatesAndBuildsTheResponseWithOneIngredientLookup() {
        RecipeEntity saved = RecipeEntity.builder().id(1L).title("Soup").build();
        when(recipes.save(any(RecipeEntity.class))).thenReturn(saved);
        when(ingredientClient.getIngredientsForCreation(List.of(9L))).thenReturn(IngredientsAllResponseTitle.newBuilder()
                .addIngredientsIdTitle(IngredientInfo.newBuilder().setId(9L).setTitle("Water"))
                .build());

        service.addRecipe(2L, request);

        verify(ingredientClient).getIngredientsForCreation(List.of(9L));
        verifyNoMoreInteractions(ingredientClient);
        verify(mapper).toResponseDto(saved,
                List.of(new ResponseRecipeIngredientDto(9L, "Water", 0.25, UnitOfAccount.LITER)), true);
    }

    @Test
    void rejectsMissingIngredientsBeforeSavingTheRecipe() {
        when(ingredientClient.getIngredientsForCreation(List.of(9L)))
                .thenReturn(IngredientsAllResponseTitle.getDefaultInstance());

        assertThrows(EntityEmptyException.class, () -> service.addRecipe(2L, request));

        verify(recipes, never()).save(any(RecipeEntity.class));
    }

    @Test
    void propagatesLookupTimeoutBeforeSavingTheRecipe() {
        when(ingredientClient.getIngredientsForCreation(List.of(9L)))
                .thenThrow(Status.DEADLINE_EXCEEDED.asRuntimeException());

        assertThrows(StatusRuntimeException.class, () -> service.addRecipe(2L, request));

        verify(recipes, never()).save(any(RecipeEntity.class));
    }
}
