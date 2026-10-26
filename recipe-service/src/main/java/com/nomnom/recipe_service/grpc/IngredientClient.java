package com.nomnom.recipe_service.grpc;

import com.nomnom.ingredient.grpc.IngredientRequestTitle;
import com.nomnom.ingredient.grpc.IngredientResponseTitle;
import com.nomnom.ingredient.grpc.IngredientResponseAllExist;
import com.nomnom.ingredient.grpc.IngredientRequestCheckAllExist;
import com.nomnom.ingredient.grpc.IngredientServiceGrpc;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class IngredientClient {

    @GrpcClient("ingredient-service")
    private IngredientServiceGrpc.IngredientServiceBlockingStub ingredientStub;

    public IngredientResponseTitle getIngredientById(Long id) {
        IngredientRequestTitle request = IngredientRequestTitle.newBuilder()
                .setId(id)
                .build();
        return ingredientStub.getIngredientById(request);
    }

    public IngredientResponseAllExist getIsIngredientsAllExist(List<Long> ids) {
        IngredientRequestCheckAllExist request = IngredientRequestCheckAllExist.newBuilder()
                .addAllIds(ids)
                .build();
        return ingredientStub.getIsIngredientsAllExist(request);
    }
}
