package com.nomnom.favorite_service.grpc;

import com.nomnom.recipe.grpc.RecipePreview;
import com.nomnom.recipe.grpc.RecipePreviewRequest;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class RecipeClient {

    @GrpcClient("recipe-service")
    private RecipeServiceGrpc.RecipeServiceBlockingStub recipeStub;

    public RecipePreview getRecipePreview(long recipeId) {
        return recipeStub.withDeadlineAfter(2, TimeUnit.SECONDS)
                .getRecipePreview(RecipePreviewRequest.newBuilder().setRecipeId(recipeId).build());
    }
}
