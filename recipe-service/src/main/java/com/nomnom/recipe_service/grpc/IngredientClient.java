package com.nomnom.recipe_service.grpc;

import com.nomnom.ingredient.grpc.IngredientsAllRequestTitle;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient.grpc.IngredientRequestCheckAllExist;
import com.nomnom.ingredient.grpc.IngredientServiceGrpc;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class IngredientClient {

    @GrpcClient("ingredient-service")
    private IngredientServiceGrpc.IngredientServiceBlockingStub ingredientStub;

    @Value("${app.ingredients.creation-lookup-timeout-ms}")
    private long creationLookupTimeoutMillis;

    public IngredientsAllResponseTitle getIngredientById(List<Long> ids) {
        return lookupIngredients(ids, ingredientStub.withDeadlineAfter(2, TimeUnit.SECONDS));
    }

    public IngredientsAllResponseTitle getIngredientsForCreation(List<Long> ids) {
        return lookupIngredients(ids, ingredientStub
                .withDeadlineAfter(creationLookupTimeoutMillis, TimeUnit.MILLISECONDS)
                .withWaitForReady());
    }

    private IngredientsAllResponseTitle lookupIngredients(
            List<Long> ids, IngredientServiceGrpc.IngredientServiceBlockingStub stub) {
        IngredientsAllRequestTitle request = IngredientsAllRequestTitle.newBuilder().addAllIds(ids).build();
        return stub.getIngredientsById(request);
    }

    public IngredientResponseAllExist getIsIngredientsAllExist(List<Long> ids) {
        IngredientRequestCheckAllExist request = IngredientRequestCheckAllExist.newBuilder()
                .addAllIds(ids)
                .build();
        return ingredientStub
                .withDeadlineAfter(2, TimeUnit.SECONDS)
                .getIsIngredientsAllExist(request);
    }
}
