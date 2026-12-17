package com.nomnom.recipe_service.grpc;

import com.nomnom.ingredient.grpc.IngredientInfo;
import com.nomnom.recipe.grpc.GetRecipesByIdsRequest;
import com.nomnom.recipe.grpc.GetRecipesByIdsResponse;
import com.nomnom.recipe.grpc.GetRecipeSummariesResponse;
import com.nomnom.recipe.grpc.RecipeCard;
import com.nomnom.recipe.grpc.RecipeIngredient;
import com.nomnom.recipe.grpc.RecipePreview;
import com.nomnom.recipe.grpc.RecipePreviewRequest;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import com.nomnom.recipe.grpc.RecipeSummary;
import com.nomnom.recipe.grpc.RecipeUnitOfAccount;
import com.nomnom.recipe_service.entity.RecipeEntity;
import com.nomnom.recipe_service.entity.RecipeIngredientEntity;
import com.nomnom.recipe_service.enums.RecipeStatus;
import com.nomnom.recipe_service.repository.RecipeRepository;
import com.nomnom.recipe_service.repository.RecipeIngredientRepository;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@GrpcService
@RequiredArgsConstructor
public class RecipeGrpcService extends RecipeServiceGrpc.RecipeServiceImplBase {

    private final RecipeRepository repository;
    private final RecipeIngredientRepository ingredientRepository;
    private final IngredientClient ingredientClient;

    @Override
    public void getRecipePreview(RecipePreviewRequest request, StreamObserver<RecipePreview> observer) {
        repository.findByIdAndStatus(request.getRecipeId(), RecipeStatus.ALLOWED).ifPresentOrElse(recipe -> {
            RecipePreview.Builder preview = RecipePreview.newBuilder().setTitle(recipe.getTitle());
            if (recipe.getPreviewUrl() != null) {
                preview.setPreviewUrl(recipe.getPreviewUrl());
            }
            observer.onNext(preview.build());
            observer.onCompleted();
        }, () -> observer.onError(Status.NOT_FOUND.withDescription("Recipe is unavailable").asRuntimeException()));
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void getRecipesByIds(GetRecipesByIdsRequest request, StreamObserver<GetRecipesByIdsResponse> observer) {
        respond(request, observer, true, request.getIncludeBanned());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public void getRecipesForIndex(GetRecipesByIdsRequest request, StreamObserver<GetRecipesByIdsResponse> observer) {
        respond(request, observer, false, true);
    }

    @Override
    @Transactional(readOnly = true)
    public void getRecipeSummaries(GetRecipesByIdsRequest request, StreamObserver<GetRecipeSummariesResponse> observer) {
        if (request.getRecipeIdsCount() > 100) {
            observer.onError(Status.INVALID_ARGUMENT.withDescription("At most 100 recipe IDs are supported")
                    .asRuntimeException());
            return;
        }
        GetRecipeSummariesResponse.Builder response = GetRecipeSummariesResponse.newBuilder();
        if (request.getRecipeIdsCount() != 0) {
            repository.findAllByIdInAndStatus(request.getRecipeIdsList(), RecipeStatus.ALLOWED)
                    .stream().map(this::toSummary).forEach(response::addRecipes);
        }
        observer.onNext(response.build());
        observer.onCompleted();
    }

    private RecipeSummary toSummary(RecipeEntity recipe) {
        RecipeSummary.Builder summary = RecipeSummary.newBuilder()
                .setRecipeId(recipe.getId()).setCreatorId(recipe.getCreatorId())
                .setTitle(recipe.getTitle()).setCreatedAt(recipe.getCreatedAt().toString())
                .addAllDishTypes(enumNames(recipe.getDishTypes()))
                .addAllDietTypes(enumNames(recipe.getDietTypes()))
                .addAllDishTastes(enumNames(recipe.getDishTastes()));
        if (recipe.getPreviewUrl() != null) {
            summary.setPreviewUrl(recipe.getPreviewUrl());
        }
        return summary.build();
    }

    private List<String> enumNames(Set<? extends Enum<?>> values) {
        return values == null ? List.of() : values.stream().map(Enum::name).toList();
    }

    private void respond(GetRecipesByIdsRequest request, StreamObserver<GetRecipesByIdsResponse> observer,
                         boolean includeNames, boolean includeBanned) {
        if (request.getRecipeIdsCount() > 100) {
            observer.onError(Status.INVALID_ARGUMENT.withDescription("At most 100 recipe IDs are supported")
                    .asRuntimeException());
            return;
        }

        GetRecipesByIdsResponse.Builder response = GetRecipesByIdsResponse.newBuilder();
        if (request.getRecipeIdsCount() != 0) {
            List<RecipeEntity> recipes = includeBanned
                    ? repository.findAllByIdInAndStatusIn(request.getRecipeIdsList(),
                            List.of(RecipeStatus.ALLOWED, RecipeStatus.BANNED))
                    : repository.findAllByIdInAndStatus(request.getRecipeIdsList(), RecipeStatus.ALLOWED);
            List<Long> recipeIds = recipes.stream().map(RecipeEntity::getId).toList();
            if (!recipeIds.isEmpty()) {
                List<RecipeIngredientEntity> ingredients = ingredientRepository
                        .findAllByIdRecipeIdInOrderByIdRecipeIdAscIdIngredientIdAsc(recipeIds);
                Map<Long, List<RecipeIngredientEntity>> byRecipe = ingredients.stream()
                        .collect(Collectors.groupingBy(ingredient -> ingredient.getId().getRecipeId()));
                Map<Long, String> names;
                try {
                    names = includeNames ? getIngredientNames(ingredients) : Map.of();
                } catch (StatusRuntimeException exception) {
                    observer.onError(exception);
                    return;
                }
                for (RecipeEntity recipe : recipes) {
                    List<RecipeIngredientEntity> required = byRecipe.getOrDefault(recipe.getId(), List.of());
                    if (!includeNames || required.stream().allMatch(item -> names.containsKey(item.getId().getIngredientId()))) {
                        response.addRecipes(toCard(recipe, required, names));
                    }
                }
            }
        }
        observer.onNext(response.build());
        observer.onCompleted();
    }

    private Map<Long, String> getIngredientNames(List<RecipeIngredientEntity> ingredients) {
        List<Long> ids = ingredients.stream().map(ingredient -> ingredient.getId().getIngredientId()).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return ingredientClient.getIngredientById(ids).getIngredientsIdTitleList().stream()
                .collect(Collectors.toMap(IngredientInfo::getId, IngredientInfo::getTitle));
    }

    private RecipeCard toCard(RecipeEntity recipe, List<RecipeIngredientEntity> ingredients, Map<Long, String> names) {
        RecipeCard.Builder card = RecipeCard.newBuilder().setRecipeId(recipe.getId()).setTitle(recipe.getTitle())
                .setBanned(recipe.getStatus() == RecipeStatus.BANNED);
        if (recipe.getPreviewUrl() != null) {
            card.setPreviewUrl(recipe.getPreviewUrl());
        }
        for (RecipeIngredientEntity ingredient : ingredients) {
            long id = ingredient.getId().getIngredientId();
            card.addIngredients(RecipeIngredient.newBuilder()
                    .setIngredientId(id)
                    .setName(names.getOrDefault(id, ""))
                    .setQuantity(BigDecimal.valueOf(ingredient.getQuantity()).toPlainString())
                    .setUnitOfAccount(RecipeUnitOfAccount.valueOf(ingredient.getUnitOfAccount().name())));
        }
        return card.build();
    }
}
