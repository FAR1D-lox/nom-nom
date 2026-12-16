package com.nomnom.recommendation_service.grpc;

import com.nomnom.recipe.grpc.GetRecipesByIdsRequest;
import com.nomnom.recipe.grpc.RecipeServiceGrpc;
import com.nomnom.recipe.grpc.RecipeSummary;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class RecommendationRecipeClient {

    @GrpcClient("recipe-service")
    private RecipeServiceGrpc.RecipeServiceBlockingStub recipes;

    public List<RecipeSummary> getSummaries(List<Long> ids) {
        return recipes.withDeadlineAfter(5, TimeUnit.SECONDS)
                .getRecipeSummaries(GetRecipesByIdsRequest.newBuilder().addAllRecipeIds(ids).build())
                .getRecipesList();
    }
}
