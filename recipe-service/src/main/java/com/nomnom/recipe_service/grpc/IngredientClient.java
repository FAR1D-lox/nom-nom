package com.nomnom.recipe_service.grpc;

import com.nomnom.ingredient.grpc.IngredientsAllRequestTitle;
import com.nomnom.ingredient.grpc.IngredientsAllResponseTitle;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient.grpc.IngredientRequestCheckAllExist;
import com.nomnom.ingredient.grpc.IngredientServiceGrpc;
import io.grpc.StatusRuntimeException;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class IngredientClient {

    @GrpcClient("ingredient-service")
    private IngredientServiceGrpc.IngredientServiceBlockingStub ingredientStub;

    public IngredientsAllResponseTitle getIngredientById(List<Long> ids) {
        IngredientsAllRequestTitle request = IngredientsAllRequestTitle.newBuilder()
                .addAllIds(ids)
                .build();
        return ingredientStub
                .withDeadlineAfter(2, TimeUnit.SECONDS)
                .getIngredientsById(request);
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
