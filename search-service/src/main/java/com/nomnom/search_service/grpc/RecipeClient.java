package com.nomnom.search_service.grpc;

import com.nomnom.recipe.grpc.GetRecipesByIdsRequest;
import com.nomnom.recipe.grpc.GetRecipesByIdsResponse;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class RecipeClient {

    @GrpcClient("recipe-service")
    private RecipeServiceGrpc.RecipeServiceBlockingStub recipeStub;

    public GetRecipesByIdsResponse getRecipesByIds(List<Long> ids) {
        return recipeStub.withDeadlineAfter(5, TimeUnit.SECONDS).getRecipesByIds(request(ids));
    }

    public GetRecipesByIdsResponse getRecipesByIdsForModeration(List<Long> ids) {
        return recipeStub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getRecipesByIds(request(ids).toBuilder().setIncludeBanned(true).build());
    }

    public GetRecipesByIdsResponse getRecipesForIndex(List<Long> ids) {
        return recipeStub.withDeadlineAfter(5, TimeUnit.SECONDS).getRecipesForIndex(request(ids));
    }

    private GetRecipesByIdsRequest request(List<Long> ids) {
        return GetRecipesByIdsRequest.newBuilder().addAllRecipeIds(ids).build();
    }
}
